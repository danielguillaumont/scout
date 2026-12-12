package io.github.danielguillaumont.scout.engine

import io.github.danielguillaumont.scout.engine.links.Brands
import io.github.danielguillaumont.scout.engine.links.LinkAnalyzer

/**
 * Scout's brain. Pure Kotlin, no Android, no network: the same code runs in the app, in the
 * `kennel` server and in `engine-cli` (which the training pipeline uses for features).
 */
class ScoutEngine(
    private val scorer: Scorer = HeuristicScorer(),
) {
    /**
     * @param server reports from `kennel` for links in this text (F7). Their findings are added
     *   as red flags on the link they belong to, before scoring.
     */
    fun analyze(input: String, server: List<ServerReport> = emptyList()): Analysis {
        val text = if (input.length > MAX_CHARS) input.take(MAX_CHARS / 2) + "\n" + input.takeLast(MAX_CHARS / 2) else input
        val normalized = Normalizer.normalize(text)
        val links = Extractors.links(text).map(LinkAnalyzer::analyze)
        // Text rules read the words around links, not the links themselves: "ssa.gov" or "anydesk.com"
        // in a real link is not pretending. Links are judged by LinkAnalyzer. Blanking keeps offsets.
        val ruleText = Normalizer.normalize(blankLinks(text, links))
        val ctx = RuleContext(
            original = text,
            normalized = ruleText,
            links = links,
            phones = Extractors.phones(text),
            money = Extractors.money(text),
        )

        val hits = linkedMapOf<String, FlagHit>()

        for ((id, rule) in Rules.textRules) {
            val spans = rule.evaluate(ctx) ?: continue
            hits[id] = FlagHit(RedFlags[id], mergeSpans(spans))
        }

        // Rare sightings: new scam types from the signed rule pack, if one is installed.
        for ((flag, rule) in RulePacks.active.rules) {
            val spans = rule.evaluate(ctx) ?: continue
            hits[flag.id] = FlagHit(flag, mergeSpans(spans))
        }

        for (link in links) {
            for (id in link.flagIds) {
                val existing = hits[id]
                val spans = (existing?.spans ?: emptyList()) + link.span
                val evidence = existing?.evidence ?: link.evidence[id]
                hits[id] = FlagHit(RedFlags[id], mergeSpans(spans), evidence)
            }
        }

        for (report in server) {
            val link = links.firstOrNull { it.url == report.url } ?: continue
            for ((id, evidence) in ServerFlags.of(report)) {
                val existing = hits[id]
                hits[id] = FlagHit(RedFlags[id], mergeSpans((existing?.spans ?: emptyList()) + link.span), evidence)
            }
        }

        if (normalized.hiddenChars > 0) {
            hits["PL12"] = FlagHit(RedFlags["PL12"], evidence = "${normalized.hiddenChars} invisible character(s) found.")
        }
        if (normalized.mixedScriptChars > 0 && "PL04" !in hits) {
            hits["PL04"] = FlagHit(RedFlags["PL04"], evidence = "Some words mix letters from different alphabets.")
        }

        val hitList = hits.values.toList()
        val z = scorer.logit(hitList, ctx)
        val score = Verdicts.sigmoid(z)
        val overrideReason = Verdicts.override(hits.keys) ?: brandMismatch(ruleText.text, links)
        val capReason = if (overrideReason == null && score >= Verdicts.SCAM_THRESHOLD) Verdicts.cap(hitList, ctx) else null

        val verdict = when {
            overrideReason != null -> Verdict.LIKELY_SCAM
            capReason != null -> Verdict.BE_CAREFUL
            score >= Verdicts.SCAM_THRESHOLD -> Verdict.LIKELY_SCAM
            score >= Verdicts.CAREFUL_THRESHOLD -> Verdict.BE_CAREFUL
            hitList.any { it.flag.strength == Strength.STRONG } -> Verdict.BE_CAREFUL
            else -> Verdict.NO_RED_FLAGS
        }

        val ranked = hitList.sortedWith(
            compareByDescending<FlagHit> { it.flag.strength.ordinal }.thenByDescending { it.flag.weight },
        )

        return Analysis(
            input = text,
            verdict = verdict,
            score = when {
                overrideReason != null -> maxOf(score, Verdicts.SCAM_THRESHOLD)
                capReason != null -> Verdicts.CAPPED_SCORE
                else -> score
            },
            hits = ranked,
            links = links,
            overrideReason = overrideReason,
            capReason = capReason,
            engineVersion = "$VERSION+${scorer.name}",
        )
    }

    private fun mergeSpans(spans: List<Span>): List<Span> {
        if (spans.size < 2) return spans.filter { it.length > 0 }
        val sorted = spans.filter { it.length > 0 }.sortedBy { it.start }
        val out = mutableListOf<Span>()
        for (s in sorted) {
            val last = out.lastOrNull()
            if (last != null && s.start <= last.end) {
                out[out.size - 1] = Span(last.start, maxOf(last.end, s.end))
            } else {
                out += s
            }
        }
        return out
    }

    /**
     * The words say "this is Wealthsimple" and the link pretends to be Wealthsimple but isn't on
     * its website. That is the core of almost every phishing text, so it is always a likely scam.
     */
    private fun brandMismatch(words: String, links: List<LinkReport>): String? {
        val lower = words.lowercase()
        for (link in links) {
            val brand = Brands.all.firstOrNull { it.name == link.imitatedBrand } ?: continue
            val names = (brand.keywords + brand.name.lowercase()).filter { it.length >= 3 }
            if (names.any { Regex("""\b${Regex.escape(it)}\b""").containsMatchIn(lower) }) {
                return "The message says it's from ${brand.name}, but the link isn't ${brand.name}'s website."
            }
        }
        return null
    }

    private fun blankLinks(text: String, links: List<LinkReport>): String {
        if (links.isEmpty()) return text
        val chars = text.toCharArray()
        for (l in links) {
            for (i in l.span.start until minOf(l.span.end, chars.size)) chars[i] = ' '
        }
        return String(chars)
    }

    companion object {
        const val VERSION = "1.0.0"
        const val MAX_CHARS = 10_000
    }
}
