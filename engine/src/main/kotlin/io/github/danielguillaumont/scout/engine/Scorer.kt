package io.github.danielguillaumont.scout.engine

import io.github.danielguillaumont.scout.engine.Group.PAYMENT
import io.github.danielguillaumont.scout.engine.Group.PHONY_LINKS
import io.github.danielguillaumont.scout.engine.Group.PRESSURE
import io.github.danielguillaumont.scout.engine.Group.PRETENDING
import io.github.danielguillaumont.scout.engine.links.Brand
import io.github.danielguillaumont.scout.engine.links.Brands
import kotlin.math.exp

/** Turns red flags into a score. Swappable so a trained model can replace the hand weights. */
interface Scorer {
    val name: String

    /** Returns the raw logit (before the sigmoid). */
    fun logit(hits: List<FlagHit>, ctx: RuleContext): Double
}

/**
 * Hand-tuned weights from the Field Guide plus a few combination bonuses. The trained model from
 * `training/` replaces this in M6; until then these weights are the baseline it has to beat.
 */
class HeuristicScorer : Scorer {
    override val name = "heuristic-v1"

    override fun logit(hits: List<FlagHit>, ctx: RuleContext): Double {
        val groups = hits.map { it.flag.group }.toSet()
        var z = BIAS + hits.sumOf { it.flag.weight }
        // A link to the real website of the company the message names adds no suspicion of its own.
        val suspectLink = ctx.hasLink && !OfficialLinks.only(ctx)
        if (PRETENDING in groups && PAYMENT in groups) z += 1.5
        if (PRESSURE in groups && (PAYMENT in groups || suspectLink)) z += 0.8
        if (PRETENDING in groups && (suspectLink || PHONY_LINKS in groups)) z += 0.8
        // "Your account will be suspended. Verify here: <link>". A threat plus a link to tap is the
        // classic shape, even when the text doesn't say who it's from.
        if (hits.any { it.flag.id == "PR02" } && suspectLink) z += 0.4
        if (PRETENDING in groups && PRESSURE in groups) z += 1.0
        if (groups.size >= 3) z += 0.7
        // Paying a "new account" is worth checking by phone first, even with nothing else wrong.
        if (hits.any { it.flag.id == "PY03" } && ctx.has(Rules.accountChange)) z += 1.6
        // "Didn't order this? Call us": shops, couriers and tech companies point you to their app.
        // Banks are left out: real fraud alerts do give a number to call.
        if (hits.any { it.flag.id in CALL_BACK_FAKES } && ctx.hasPhone && ctx.has(Rules.callBack)) z += 3.2
        // "You've won! To claim, call ...": nobody wins a prize they never entered.
        if (hits.any { it.flag.id == "PR03" } && ctx.has(Rules.prizeWon) && ctx.has(Rules.claimAsk) &&
            (ctx.hasContactRoute || ctx.has(Rules.contactVerb))
        ) {
            z += 2.0
        }
        return z
    }

    companion object {
        const val BIAS = -3.0
        private val CALL_BACK_FAKES = setOf("PT03", "PT04", "PT09", "PT10")
    }
}

/**
 * True when every link in the message goes to the real website of a company the message names:
 * "Canada Post: ... https://www.canadapost-postescanada.ca/track", "Apple ID: ... appleid.apple.com".
 * A scammer can't put their page there, so the link isn't extra evidence. Domains where anyone can
 * publish a page or a payment request (paypal.me, amazonaws.com, social sites) don't count.
 */
internal object OfficialLinks {
    private val openToAnyone = setOf(
        "paypal.me", "cash.app", "squareup.com", "block.xyz", "amazonaws.com", "dropbox.com", "docusign.net",
        "t.me", "telegram.me", "discord.gg", "facebook.com", "fb.com", "instagram.com", "whatsapp.com",
        "x.com", "twitter.com", "linkedin.com", "tiktok.com", "kijiji.ca", "craigslist.org", "etsy.com",
    )

    fun only(ctx: RuleContext): Boolean = brandOf(ctx) != null

    /** The company the links belong to, when every link is official; otherwise null. */
    fun brandOf(ctx: RuleContext): String? {
        if (ctx.links.isEmpty()) return null
        var named: String? = null
        for (link in ctx.links) {
            val domain = link.registrableDomain
            if (link.flagIds.isNotEmpty() || domain in openToAnyone) return null
            val brand = Brands.all.firstOrNull { b -> domain in b.domains && names(b).any { n -> ctx.has(n) } } ?: return null
            named = named ?: brand.name
        }
        return named
    }

    private fun names(brand: Brand): List<Regex> =
        // Two letters is enough here ("TD"): the link must also be on that brand's own domain.
        (brand.keywords + brand.name.lowercase()).filter { it.length >= 2 }
            .map { Regex("""\b${Regex.escape(it)}\b""") }
}

object Verdicts {
    const val SCAM_THRESHOLD = 0.80
    const val CAREFUL_THRESHOLD = 0.35

    /** The score shown when [cap] turns "Likely scam" into "Be careful": just under the line. */
    const val CAPPED_SCORE = 0.79

    private val replyAsk = Regex("""\b(reply|text back|respond)\b""")

    /**
     * A message whose every link goes to the real website of the company it names, with no number
     * to call, nothing to reply to and no risky way to pay, can't lead you to a scammer. "Your Bell
     * account is suspended, pay at bell.ca" is worth checking, not a likely scam. Returns the reason
     * to show, or null when the score should stand.
     */
    internal fun cap(hits: List<FlagHit>, ctx: RuleContext): String? {
        if (ctx.hasPhone || ctx.has(replyAsk)) return null
        if (hits.any { it.flag.group == PAYMENT && it.flag.id != "PY11" }) return null
        val brand = OfficialLinks.brandOf(ctx) ?: return null
        return "The link goes to $brand's real website, so this isn't a likely scam. Still, check in the $brand app or on the website you normally use."
    }

    fun sigmoid(z: Double): Double = 1.0 / (1.0 + exp(-z))

    /**
     * Combinations that always mean "Likely scam", no matter the score. Each has a plain reason
     * shown in "How Scout knows".
     */
    fun override(ids: Set<String>): String? {
        val pretending = ids.any { it.startsWith("PT") }
        val pressure = ids.any { it.startsWith("PR") }
        val fakeLink = ids.any { it in setOf("PL01", "PL04", "PL05", "PL13") }
        return when {
            "PY13" in ids -> "Asked to move money to a \"safe account\"."
            "PR10" in ids -> "Threatened to share private photos or videos."
            "PY05" in ids -> "Uses the \"I paid too much\" trick."
            "PY01" in ids && (pretending || "PR02" in ids || "PR01" in ids) -> "Wants gift cards and pretends to be someone official."
            "PY12" in ids && (pretending || pressure) -> "Asks for a code sent to you."
            "PT09" in ids && "PT04" in ids -> "A surprise charge that wants you to call for a refund."
            "PY04" in ids && "PR09" in ids -> "Wants a deposit before you've seen the item."
            "PY07" in ids && pretending -> "Wants control of your device while pretending to help."
            "PY06" in ids && pretending -> "Asks for a fee while pretending to be a company."
            "PY06" in ids && "PR03" in ids -> "Asks for a fee before you get a prize or money."
            "PT11" in ids && "PR12" in ids -> "A job offer that moves you to a chat app."
            "PT04" in ids && pressure -> "Fake tech support that rushes you."
            ("PT02" in ids || "PT07" in ids) && "PR02" in ids -> "Pretends to be the government and threatens you."
            "PY02" in ids && (pretending || "PY09" in ids || "PR02" in ids) -> "Wants crypto with a fake story."
            fakeLink && pretending -> "The link pretends to be a company you trust."
            "PR04" in ids && ids.any { it.startsWith("PY") } -> "A \"new number\" family message asking for money."
            else -> null
        }
    }
}
