package io.github.danielguillaumont.scout.engine

import io.github.danielguillaumont.scout.engine.links.LinkAnalyzer

/**
 * Scout's brain. Pure Kotlin, no Android, no network: the same code runs in the app, in the
 * `kennel` server and in `engine-cli` (which the training pipeline uses for features).
 */
class ScoutEngine(
    private val scorer: Scorer = HeuristicScorer(),
) {
    fun analyze(input: String): Analysis {
        val text = if (input.length > MAX_CHARS) input.take(MAX_CHARS / 2) + "\n" + input.takeLast(MAX_CHARS / 2) else input
        val normalized = Normalizer.normalize(text)
        val links = Extractors.links(text).map(LinkAnalyzer::analyze)
        val ctx = RuleContext(
            original = text,
            normalized = normalized,
            links = links,
            phones = Extractors.phones(text),
            money = Extractors.money(text),
        )

        val hits = linkedMapOf<String, FlagHit>()

        for ((id, rule) in Rules.textRules) {
            val spans = rule.evaluate(ctx) ?: continue
            hits[id] = FlagHit(RedFlags[id], mergeSpans(spans))
        }

        for (link in links) {
            for (id in link.flagIds) {
                val existing = hits[id]
                val spans = (existing?.spans ?: emptyList()) + link.span
                val evidence = existing?.evidence ?: link.notes.firstOrNull()
                hits[id] = FlagHit(RedFlags[id], mergeSpans(spans), evidence)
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
        val overrideReason = Verdicts.override(hits.keys)

        val verdict = when {
            overrideReason != null -> Verdict.LIKELY_SCAM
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
            score = if (overrideReason != null) maxOf(score, Verdicts.SCAM_THRESHOLD) else score,
            hits = ranked,
            links = links,
            overrideReason = overrideReason,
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

    companion object {
        const val VERSION = "1.0.0"
        const val MAX_CHARS = 10_000
    }
}
