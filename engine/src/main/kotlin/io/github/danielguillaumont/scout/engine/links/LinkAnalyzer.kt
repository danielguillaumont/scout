package io.github.danielguillaumont.scout.engine.links

import io.github.danielguillaumont.scout.engine.ExtractedLink
import io.github.danielguillaumont.scout.engine.LinkReport
import io.github.danielguillaumont.scout.engine.Span
import java.net.IDN
import java.net.URI

/**
 * On-device link checks (the "Phony links" P). Never fetches anything: everything here is worked
 * out from the link text alone.
 */
object LinkAnalyzer {
    val shorteners: Set<String> = setOf(
        "bit.ly", "bitly.com", "tinyurl.com", "t.co", "goo.gl", "ow.ly", "is.gd", "v.gd", "buff.ly", "rebrand.ly",
        "cutt.ly", "shorturl.at", "rb.gy", "t.ly", "tiny.cc", "s.id", "bit.do", "surl.li", "u.to", "clck.ru",
        "tr.im", "shorte.st", "adf.ly", "lnkd.in", "amzn.to", "a.co", "qrco.de", "short.gy", "tiny.one", "shrtco.de",
        "urlz.fr", "linktr.ee", "x.co", "dub.sh", "snip.ly", "y2u.be", "gg.gg", "1url.com",
    )

    /** Domain endings that are cheap and over-represented in phishing reports. */
    val unusualTlds: Set<String> = setOf(
        "top", "xyz", "icu", "click", "cyou", "buzz", "rest", "monster", "cfd", "sbs", "lol", "online", "site",
        "website", "fun", "quest", "bond", "vip", "win", "loan", "work", "gq", "ml", "cf", "tk", "ga", "zip",
        "mov", "country", "kim", "review", "party", "stream", "download", "racing", "date", "faith", "cricket",
        "science", "accountant", "support", "live", "shop", "store", "info", "pw", "su", "cam", "life", "today",
    )

    /** Free website hosts. Not a red flag on its own, but worth a note. */
    private val freeHosts: Set<String> = setOf(
        "github.io", "pages.dev", "web.app", "firebaseapp.com", "netlify.app", "vercel.app", "herokuapp.com",
        "azurewebsites.net", "appspot.com", "wixsite.com", "weebly.com", "square.site", "glitch.me", "ngrok.io",
        "ngrok-free.app", "r2.dev", "workers.dev", "duckdns.org", "000webhostapp.com", "blogspot.com",
        "sites.google.com", "forms.gle", "webflow.io", "framer.app", "godaddysites.com",
    )

    /** Words scammers add next to a brand name in fake domains. */
    private val lureWords = listOf(
        "secure", "security", "login", "logon", "signin", "verify", "verification", "account", "update", "support",
        "help", "service", "auth", "confirm", "billing", "pay", "payment", "refund", "alert", "online", "web", "recover",
        "unlock", "deliver", "redeliver", "track", "parcel", "package", "wallet", "id", "renew", "claim", "reward",
        "bonus", "gift", "free", "prize", "winner", "giveaway", "promo", "deposit", "funds", "money", "robux", "vbucks", "airdrop", "check", "notice", "case", "tax", "my", "portal", "access", "info", "center", "centre", "team",
        // A country tag glued to a brand (paybyphone-ca, cra-refunds-canada) is a common disguise.
        "ca", "us", "canada", "usa",
    )

    /** Judge a bare URL, e.g. where `kennel` says a link really ends up. */
    fun analyze(url: String): LinkReport = analyze(ExtractedLink(url, Span(0, url.length), defanged = false))

    fun analyze(link: ExtractedLink): LinkReport {
        val uri = runCatching { URI(link.url) }.getOrNull()
        val rawHost = (uri?.host ?: link.url.substringAfter("://").substringBefore('/').substringBefore(':'))
            .lowercase().trimEnd('.')
        val asciiHost = runCatching { IDN.toASCII(rawHost, IDN.ALLOW_UNASSIGNED) }.getOrDefault(rawHost).lowercase()
        val displayHost = runCatching { IDN.toUnicode(asciiHost, IDN.ALLOW_UNASSIGNED) }.getOrDefault(rawHost)
        val isIp = Regex("""^\d{1,3}(\.\d{1,3}){3}$""").matches(asciiHost) || asciiHost.startsWith("[")

        val flags = mutableListOf<String>()
        val notes = mutableListOf<String>()
        val evidence = linkedMapOf<String, String>()
        var imitated: String? = null

        fun flag(id: String, note: String) {
            flags += id
            notes += note
            evidence.putIfAbsent(id, note)
        }

        if (isIp) {
            flag("PL13", "This link uses a number ($asciiHost) instead of a website name.")
            return LinkReport(link.url, link.span, asciiHost, asciiHost, displayHost, true, false, link.defanged, null, flags, notes, evidence)
        }

        val registrable = PublicSuffixes.registrableDomain(asciiHost)
        val suffix = PublicSuffixes.suffixOf(asciiHost)
        val tld = asciiHost.substringAfterLast('.')
        val label = registrable.removeSuffix(".$suffix")
        val subdomain = asciiHost.removeSuffix(registrable).trimEnd('.')
        val path = (uri?.rawPath ?: "") + "?" + (uri?.rawQuery ?: "")
        val owner = Brands.ownerOf(registrable)

        val isShort = asciiHost in shorteners || registrable in shorteners
        if (isShort) {
            flag("PL02", "$registrable is a link shortener. It hides where the link really goes.")
        }

        // Disguised letters: punycode or non-ASCII characters in the host.
        val hasPunycode = asciiHost.split('.').any { it.startsWith("xn--") }
        if (hasPunycode || rawHost.any { it.code > 127 }) {
            val skeleton = skeleton(displayHost)
            val looksLike = Brands.all.firstOrNull { brand -> brand.domains.any { skeleton.endsWith(skeleton(it)) } }
            if (looksLike != null) imitated = looksLike.name
            flag(
                "PL04",
                if (looksLike != null) {
                    "This name uses letters from another alphabet to look like ${looksLike.domains.first()}."
                } else {
                    "This name uses letters from another alphabet ($displayHost)."
                },
            )
        }

        if (owner == null) {
            // Brand name sitting in the subdomain or path of someone else's domain.
            val subLabels = subdomain.split('.', '-').filter { it.isNotBlank() }
            val lowerPath = path.lowercase()
            val wrongPlace = Brands.all.firstOrNull { brand ->
                val inSubdomain = brand.domains.any { d -> subdomain.contains(d) } ||
                    brand.keywords.any { k -> k.length >= 4 && k in subLabels }
                val inPath = brand.domains.any { d -> lowerPath.contains(d) }
                inSubdomain || inPath
            }
            if (wrongPlace != null) {
                imitated = imitated ?: wrongPlace.name
                flag("PL05", "It mentions ${wrongPlace.name}, but the real website is $registrable.")
            }

            // Look-alike domain: brand name plus lure words, or a typo of the brand.
            val lookalike = findLookalike(label)
            if (lookalike != null && "PL04" !in flags) {
                imitated = imitated ?: lookalike.name
                flag("PL01", "$registrable is not ${lookalike.name}. Their real website is ${lookalike.domains.first()}.")
            }
        } else {
            notes += "$registrable belongs to ${owner.name}."
        }

        if (tld in unusualTlds && owner == null) {
            flag("PL06", "This one ends in .$tld.")
        }

        if (freeHosts.any { asciiHost == it || asciiHost.endsWith(".$it") }) {
            notes += "It's on a free website service, so anyone could have made it."
        }

        if (link.defanged) {
            notes += "The link was written in a way that dodges filters."
        }

        if (path.contains(".apk", ignoreCase = true)) {
            flag("PL10", "This link downloads an app file (.apk).")
        }

        return LinkReport(
            url = link.url,
            span = link.span,
            host = asciiHost,
            registrableDomain = registrable,
            displayHost = displayHost,
            isIpAddress = false,
            isShortener = isShort,
            defanged = link.defanged,
            imitatedBrand = imitated,
            flagIds = flags.distinct(),
            notes = notes,
            evidence = evidence,
        )
    }

    internal fun findLookalike(label: String): Brand? {
        if (label.isBlank()) return null
        val tokens = label.split('-', '_', '.').filter { it.isNotBlank() } +
            Regex("[a-z]+").findAll(label).map { it.value }.toList()
        val skeletonLabel = skeleton(label)
        val hasLure = lureWords.any { lure -> tokens.any { it == lure } || (lure.length >= 5 && label.contains(lure)) }

        for (brand in Brands.all) {
            for (kw in brand.keywords) {
                val k = skeleton(kw.replace("-", ""))
                // Typo or disguised spelling of the whole label: paypa1, arnazon, g00gle.
                if (k.length >= 5 && label != k) {
                    val labelNoDash = skeletonLabel.replace("-", "")
                    // One letter added or dropped at the very start is usually a different word, not a typo:
                    // hicloud (Huawei) vs icloud, mobile vs tmobile. Typosquats change the middle or swap letters.
                    val startEdit = labelNoDash.length != k.length && (labelNoDash.endsWith(k) || k.endsWith(labelNoDash))
                    val typoOk = kw !in Brands.everydayWords && !startEdit
                    if (labelNoDash == k || (typoOk && levenshtein(labelNoDash, k) == 1 && labelNoDash.length >= 5)) {
                        return brand
                    }
                }
                // Brand name plus lure words: rbc-secure-help, canadapost-redeliver, netflix-billing.
                val contains = if (k.length >= 6) {
                    skeletonLabel.contains(k)
                } else {
                    tokens.any { it == k }
                }
                if (contains && hasLure && label != k) return brand
            }
        }
        return null
    }

    /** Collapses common look-alike spellings so "paypa1", "rnicrosoft" and "g00gle" match. */
    internal fun skeleton(s: String): String {
        val folded = io.github.danielguillaumont.scout.engine.Normalizer.normalize(s).text
        return folded
            .replace("rn", "m")
            .replace("vv", "w")
            .replace("cl", "d")
            .map {
                when (it) {
                    '0' -> 'o'
                    '1', '!', '|' -> 'l'
                    '3' -> 'e'
                    '4', '@' -> 'a'
                    '5', '$' -> 's'
                    '7' -> 't'
                    '8' -> 'b'
                    else -> it
                }
            }.joinToString("")
    }

    internal fun levenshtein(a: String, b: String): Int {
        if (a == b) return 0
        if (a.isEmpty()) return b.length
        if (b.isEmpty()) return a.length
        var prev = IntArray(b.length + 1) { it }
        var cur = IntArray(b.length + 1)
        for (i in 1..a.length) {
            cur[0] = i
            for (j in 1..b.length) {
                val cost = if (a[i - 1] == b[j - 1]) 0 else 1
                cur[j] = minOf(cur[j - 1] + 1, prev[j] + 1, prev[j - 1] + cost)
            }
            val t = prev
            prev = cur
            cur = t
        }
        return prev[b.length]
    }
}
