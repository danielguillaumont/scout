package io.github.danielguillaumont.scout.engine.links

/**
 * Finds the registrable domain ("eTLD+1") of a host using the Public Suffix List.
 *
 * The full list ships as a resource (`public_suffix_list.dat`, from publicsuffix.org, MPL-2.0).
 * If the resource is missing, a small built-in list of common suffixes is used instead.
 */
object PublicSuffixes {
    private class Rules(val exact: Set<String>, val wildcard: Set<String>, val exceptions: Set<String>)

    private val rules: Rules by lazy { load() }

    private val fallback = """
        com net org edu gov mil int info biz io co me app dev ca us uk au nz in jp cn de fr ru br mx
        co.uk org.uk ac.uk gov.uk com.au net.au org.au co.nz co.jp co.in com.br com.mx com.cn co.za
        gc.ca qc.ca on.ca bc.ca ab.ca mb.ca ns.ca nb.ca nl.ca pe.ca sk.ca
        github.io blogspot.com pages.dev web.app firebaseapp.com netlify.app vercel.app herokuapp.com
        azurewebsites.net appspot.com wixsite.com weebly.com square.site glitch.me ngrok.io ngrok-free.app
        r2.dev workers.dev duckdns.org 000webhostapp.com
    """.trimIndent().split(Regex("""\s+""")).filter {
        it.isNotBlank()
    }.toSet()

    private fun load(): Rules {
        val stream = PublicSuffixes::class.java.getResourceAsStream("/public_suffix_list.dat")
            ?: return Rules(fallback, emptySet(), emptySet())
        val exact = HashSet<String>(16_000)
        val wildcard = HashSet<String>()
        val exceptions = HashSet<String>()
        stream.bufferedReader().useLines { lines ->
            for (raw in lines) {
                val line = raw.trim()
                if (line.isEmpty() || line.startsWith("//")) continue
                val rule = java.net.IDN.toASCII(line.removePrefix("!").removePrefix("*."), java.net.IDN.ALLOW_UNASSIGNED).lowercase()
                when {
                    line.startsWith("!") -> exceptions += rule
                    line.startsWith("*.") -> wildcard += rule
                    else -> exact += rule
                }
            }
        }
        return Rules(exact, wildcard, exceptions)
    }

    /** The public suffix of [host], e.g. "co.uk" for "a.b.co.uk". */
    fun suffixOf(host: String): String {
        val labels = host.lowercase().trimEnd('.').split('.')
        val r = rules
        for (i in labels.indices) {
            val candidate = labels.subList(i, labels.size).joinToString(".")
            if (candidate in r.exceptions) {
                return labels.subList(i + 1, labels.size).joinToString(".")
            }
            if (candidate in r.exact) return candidate
            if (i + 1 < labels.size) {
                val parent = labels.subList(i + 1, labels.size).joinToString(".")
                if (parent in r.wildcard) return candidate
            }
        }
        // Unknown TLD: treat the last label as the suffix.
        return labels.last()
    }

    /** The registrable domain, e.g. "account-verify.ru" for "paypal.com.account-verify.ru". */
    fun registrableDomain(host: String): String {
        val h = host.lowercase().trimEnd('.')
        val suffix = suffixOf(h)
        if (h == suffix) return h
        val rest = h.removeSuffix(".$suffix")
        val label = rest.substringAfterLast('.')
        return "$label.$suffix"
    }
}
