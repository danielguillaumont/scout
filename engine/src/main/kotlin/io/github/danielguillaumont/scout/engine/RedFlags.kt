package io.github.danielguillaumont.scout.engine

import io.github.danielguillaumont.scout.engine.Detector.IMAGE
import io.github.danielguillaumont.scout.engine.Detector.LINK
import io.github.danielguillaumont.scout.engine.Detector.MODEL
import io.github.danielguillaumont.scout.engine.Detector.SERVER
import io.github.danielguillaumont.scout.engine.Detector.TEXT
import io.github.danielguillaumont.scout.engine.Group.PAYMENT
import io.github.danielguillaumont.scout.engine.Group.PHONY_LINKS
import io.github.danielguillaumont.scout.engine.Group.PRESSURE
import io.github.danielguillaumont.scout.engine.Group.PRETENDING
import io.github.danielguillaumont.scout.engine.Strength.MEDIUM
import io.github.danielguillaumont.scout.engine.Strength.STRONG
import io.github.danielguillaumont.scout.engine.Strength.WEAK

/**
 * The Field Guide: all 52 red flags (13 for each of the 4 P's).
 *
 * IDs are stable and shared by the engine, the app, the Daily Walk content and the training
 * pipeline. Copy follows BRAND.md: short, plain, grade 6 or below.
 */
object RedFlags {
    private fun f(
        id: String,
        group: Group,
        title: String,
        why: String,
        weight: Double,
        strength: Strength,
        vararg detectors: Detector,
    ) = RedFlag(id, group, title, why, weight, strength, detectors.toSet())

    val all: List<RedFlag> = listOf(
        // Pressure: rushing or scaring you
        f("PR01", PRESSURE, "Ticking clock", "They want you to act fast so you don't stop to think.", 0.9, WEAK, TEXT),
        f("PR02", PRESSURE, "Scary threats", "Threats like arrest or a locked account are meant to make you panic.", 1.4, MEDIUM, TEXT),
        f(
            "PR03",
            PRESSURE,
            "Too good to be true",
            "Surprise prizes and refunds you didn't expect are a classic lure.",
            1.6,
            MEDIUM,
            TEXT,
            MODEL
        ),
        f(
            "PR04",
            PRESSURE,
            "\"Hi Mum, new number\"",
            "A family member on a new number asking for help is a very common scam.",
            2.2,
            STRONG,
            TEXT
        ),
        f(
            "PR05",
            PRESSURE,
            "Keep it secret",
            "Asking you to keep it secret cuts you off from people who could warn you.",
            1.8,
            STRONG,
            TEXT
        ),
        f(
            "PR06",
            PRESSURE,
            "Love bombing",
            "Fast, strong feelings from someone you haven't met in person are a warning sign.",
            1.3,
            MEDIUM,
            MODEL
        ),
        f(
            "PR07",
            PRESSURE,
            "Sad emergency story",
            "A sad emergency story is used to make you send money without thinking.",
            1.0,
            WEAK,
            MODEL
        ),
        f(
            "PR08",
            PRESSURE,
            "\"Specially chosen\"",
            "Being told you were picked just for this is flattery to lower your guard.",
            0.9,
            WEAK,
            TEXT,
            MODEL
        ),
        f("PR09", PRESSURE, "Fake rush to buy", "\"Only a few left\" pushes you to decide before you check.", 0.7, WEAK, TEXT),
        f(
            "PR10",
            PRESSURE,
            "Embarrassment threat",
            "Threats to share private photos or videos are a scam to scare you into paying.",
            2.5,
            STRONG,
            TEXT
        ),
        f("PR11", PRESSURE, "\"Is this you?\" bait", "A teaser like \"is this you?\" is bait to get you to tap a link.", 1.4, MEDIUM, TEXT),
        f(
            "PR12",
            PRESSURE,
            "Move to another app",
            "Moving you to WhatsApp or Telegram gets you away from safety checks.",
            1.0,
            MEDIUM,
            TEXT
        ),
        f(
            "PR13",
            PRESSURE,
            "Friendly wrong number",
            "A chatty \"wrong number\" text is often the start of a long money scam.",
            1.4,
            STRONG,
            MODEL
        ),

        // Pretending: claiming to be someone you trust
        f(
            "PT01",
            PRETENDING,
            "Pretends to be a bank",
            "Banks don't text you links asking you to log in or confirm details.",
            1.6,
            MEDIUM,
            TEXT,
            LINK
        ),
        f(
            "PT02",
            PRETENDING,
            "Pretends to be the tax office",
            "The CRA and IRS don't ask for payment by text, gift card or crypto.",
            1.8,
            MEDIUM,
            TEXT
        ),
        f(
            "PT03",
            PRETENDING,
            "Pretends to be a courier",
            "Delivery texts with a link and a small fee are one of the most common scams.",
            1.6,
            MEDIUM,
            TEXT,
            LINK
        ),
        f(
            "PT04",
            PRETENDING,
            "Pretends to be tech support",
            "Real tech companies don't contact you about viruses on your device.",
            1.8,
            MEDIUM,
            TEXT
        ),
        f(
            "PT05",
            PRETENDING,
            "Pretends to be your boss",
            "A boss asking for a quick, quiet favour by text is a known scam.",
            1.6,
            MEDIUM,
            TEXT,
            MODEL
        ),
        f("PT06", PRETENDING, "Pretends to be family", "Someone says they're family but has no way to prove it.", 1.2, MEDIUM, TEXT),
        f(
            "PT07",
            PRETENDING,
            "Pretends to be police or a court",
            "Police and courts don't ask for payment by text or phone.",
            1.8,
            MEDIUM,
            TEXT
        ),
        f(
            "PT08",
            PRETENDING,
            "Pretends to be a utility",
            "Utilities don't cut off your power today unless you pay right now.",
            1.5,
            MEDIUM,
            TEXT
        ),
        f(
            "PT09",
            PRETENDING,
            "Pretends to be a subscription",
            "\"Payment failed\" texts from streaming or shopping sites are often fake.",
            1.3,
            MEDIUM,
            TEXT,
            LINK
        ),
        f(
            "PT10",
            PRETENDING,
            "Pretends to be your phone company",
            "Your phone company won't text you a link to stop your service being cut off.",
            1.4,
            MEDIUM,
            TEXT
        ),
        f(
            "PT11",
            PRETENDING,
            "Fake job offer",
            "High pay for easy work, with a chat-only interview, is a classic scam.",
            1.6,
            MEDIUM,
            TEXT,
            MODEL
        ),
        f(
            "PT12",
            PRETENDING,
            "Fake buyer",
            "Buyers who send their own payment or courier links want your details.",
            1.6,
            MEDIUM,
            TEXT,
            MODEL
        ),
        f(
            "PT13",
            PRETENDING,
            "Fake crypto helper",
            "Crypto \"support\" or \"advisors\" who contact you first are almost always scams.",
            1.8,
            MEDIUM,
            TEXT
        ),

        // Payment: money that's hard to get back
        f("PY01", PAYMENT, "Gift cards", "No real company or government asks to be paid in gift cards.", 3.2, STRONG, TEXT),
        f("PY02", PAYMENT, "Crypto payment", "Crypto payments are almost impossible to get back.", 2.2, STRONG, TEXT),
        f("PY03", PAYMENT, "Wire transfer", "Wire transfers are hard to undo once they're sent.", 1.4, MEDIUM, TEXT),
        f("PY04", PAYMENT, "Instant transfer", "e-Transfers and Zelle work like cash. You usually can't get them back.", 1.3, MEDIUM, TEXT),
        f(
            "PY05",
            PAYMENT,
            "\"I paid too much\"",
            "\"I paid too much, send back the difference\" is a well-known trick.",
            2.4,
            STRONG,
            TEXT,
            MODEL
        ),
        f(
            "PY06",
            PAYMENT,
            "Small fee to release",
            "A small fee to release a prize, package or loan is how they hook you.",
            2.0,
            STRONG,
            TEXT
        ),
        f("PY07", PAYMENT, "Remote control of your device", "Never let a stranger control your phone or computer.", 2.6, STRONG, TEXT),
        f(
            "PY08",
            PAYMENT,
            "Pay now, paid back later",
            "Paying first and being paid back later almost never ends well.",
            1.3,
            MEDIUM,
            MODEL
        ),
        f("PY09", PAYMENT, "Promised profits", "Real investments never promise big returns with no risk.", 2.2, STRONG, TEXT),
        f("PY10", PAYMENT, "Pay to start a job", "Real jobs don't make you pay for training or equipment first.", 2.0, STRONG, TEXT, MODEL),
        f("PY11", PAYMENT, "Unpaid toll or fine", "Toll and fine texts with a payment link are a common scam.", 1.6, MEDIUM, TEXT, LINK),
        f(
            "PY12",
            PAYMENT,
            "Asks for your code",
            "Anyone asking for a code sent to you is trying to get into your account.",
            3.0,
            STRONG,
            TEXT
        ),
        f("PY13", PAYMENT, "\"Safe account\"", "No bank will ever ask you to move money to a \"safe account\".", 3.2, STRONG, TEXT),

        // Phony links: links and tech tricks
        f("PL01", PHONY_LINKS, "Look-alike website", "The link looks like a real company's site, but it isn't.", 2.4, STRONG, LINK),
        f("PL02", PHONY_LINKS, "Hidden link", "Short links hide where they really go.", 0.9, WEAK, LINK, SERVER),
        f(
            "PL03",
            PHONY_LINKS,
            "Brand-new website",
            "Websites made in the last few weeks are often built just for scams.",
            1.8,
            MEDIUM,
            SERVER
        ),
        f("PL04", PHONY_LINKS, "Disguised letters", "Letters from other alphabets are used to fake a real name.", 2.2, STRONG, LINK, TEXT),
        f(
            "PL05",
            PHONY_LINKS,
            "Brand name in the wrong place",
            "The real website is the part right before the first slash, not the start.",
            2.4,
            STRONG,
            LINK
        ),
        f("PL06", PHONY_LINKS, "Unusual web ending", "Endings like .top or .xyz are cheap and popular with scammers.", 1.2, MEDIUM, LINK),
        f("PL07", PHONY_LINKS, "Link text doesn't match", "The link says one website but goes to another.", 2.0, STRONG, LINK),
        f("PL08", PHONY_LINKS, "Redirect maze", "The link bounces through several sites to hide where it ends up.", 1.4, MEDIUM, SERVER),
        f(
            "PL09",
            PHONY_LINKS,
            "Asks for a password on a new site",
            "A new site asking for a password or card number is a trap.",
            2.6,
            STRONG,
            SERVER
        ),
        f(
            "PL10",
            PHONY_LINKS,
            "\"Install this app\"",
            "Installing an app from a link can give scammers control of your phone.",
            2.4,
            STRONG,
            TEXT,
            LINK
        ),
        f(
            "PL11",
            PHONY_LINKS,
            "QR code to a login",
            "A QR code that opens a login or payment page can steal your details.",
            1.6,
            MEDIUM,
            IMAGE,
            LINK
        ),
        f("PL12", PHONY_LINKS, "Hidden characters", "Invisible characters are used to sneak past spam filters.", 1.4, MEDIUM, TEXT),
        f(
            "PL13",
            PHONY_LINKS,
            "Numbers instead of a name",
            "Real companies use names in their links, not strings of numbers.",
            2.0,
            STRONG,
            LINK
        ),
    )

    private val byId: Map<String, RedFlag> = all.associateBy { it.id }

    /** A built-in flag, or a rare sighting from the installed rule pack. */
    operator fun get(id: String): RedFlag = byId[id] ?: RulePacks.active.flags[id] ?: error("Unknown red flag $id")

    fun inGroup(group: Group): List<RedFlag> = all.filter { it.group == group }
}
