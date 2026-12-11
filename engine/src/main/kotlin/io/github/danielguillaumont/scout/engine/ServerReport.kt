package io.github.danielguillaumont.scout.engine

import io.github.danielguillaumont.scout.engine.links.LinkAnalyzer
import io.github.danielguillaumont.scout.engine.links.PublicSuffixes
import kotlinx.serialization.Serializable

/**
 * What `kennel` found when it followed one link for the user (F7). The phone never opens the link:
 * the server does, from a datacenter, without running JavaScript.
 */
@Serializable
data class ServerReport(
    /** The link as it appeared in the message. */
    val url: String,
    /** Where it ended up, if the server got there. */
    val finalUrl: String? = null,
    /** Every stop on the way, the first one included. */
    val hops: List<Hop> = emptyList(),
    /** Age in days of the final site's registered domain, from RDAP. */
    val domainAgeDays: Int? = null,
    val page: PageSignals? = null,
    /** Why the server refused to go on, e.g. the link pointed into a private network. */
    val blocked: String? = null,
    /** A plain reason the check could not finish (timeout, site down, bad certificate). */
    val error: String? = null,
)

@Serializable
data class Hop(
    val url: String,
    val status: Int,
    /** How the server moved on: "http" (a 3xx), "meta" (meta refresh) or null for the last stop. */
    val via: String? = null,
    val tlsIssuer: String? = null,
    val certAgeDays: Int? = null,
)

@Serializable
data class PageSignals(
    val title: String? = null,
    val asksPassword: Boolean = false,
    val asksCard: Boolean = false,
    /** The page tries to send you on with JavaScript, which the server does not follow. */
    val scriptRedirect: Boolean = false,
)

/** Turns server findings into red flags with plain-language evidence. */
object ServerFlags {
    const val NEW_SITE_DAYS = 30
    const val YOUNG_SITE_DAYS = 180
    const val MAZE_SITES = 3

    /** Flags that the final destination raises on its own, judged like any other link. */
    private val destinationFlags = setOf("PL01", "PL04", "PL05", "PL06", "PL11")

    fun of(report: ServerReport): Map<String, String> {
        val out = linkedMapOf<String, String>()
        val final = report.finalUrl
        val start = runCatching { LinkAnalyzer.analyze(report.url) }.getOrNull()
        val end = final?.let { runCatching { LinkAnalyzer.analyze(it) }.getOrNull() }
        val moved = end != null && start != null && end.registrableDomain != start.registrableDomain

        if (moved) {
            if (start!!.isShortener) out["PL02"] = "This short link really goes to ${end!!.displayHost}."
            for (id in end!!.flagIds) {
                if (id in destinationFlags) out.putIfAbsent(id, "It ends up at ${end.displayHost}. ${end.evidence[id] ?: ""}".trim())
            }
        }

        val sites = report.hops.mapNotNull { h -> hostOf(h.url)?.let { PublicSuffixes.registrableDomain(it) } }.distinct()
        if (sites.size >= MAZE_SITES) {
            out["PL08"] = "It bounces through ${sites.size} websites: ${sites.joinToString(" → ")}."
        }

        val age = report.domainAgeDays
        if (age != null && age < NEW_SITE_DAYS) {
            out["PL03"] = if (age <= 1) "This website was made in the last day." else "This website was made $age days ago."
        }

        val page = report.page
        if (page != null && (page.asksPassword || page.asksCard)) {
            val young = age != null && age < YOUNG_SITE_DAYS
            val pretending = end?.flagIds?.any { it == "PL01" || it == "PL05" } == true ||
                start?.flagIds?.any { it == "PL01" || it == "PL05" } == true
            if (young || pretending) {
                val what = when {
                    page.asksPassword && page.asksCard -> "your password and card number"
                    page.asksCard -> "your card number"
                    else -> "your password"
                }
                out["PL09"] = if (young) "The page asks for $what, and the site is only $age days old." else "The page asks for $what on a copycat site."
            }
        }
        return out
    }

    private fun hostOf(url: String): String? = runCatching { java.net.URI(url).host?.lowercase()?.trimEnd('.') }.getOrNull()
}
