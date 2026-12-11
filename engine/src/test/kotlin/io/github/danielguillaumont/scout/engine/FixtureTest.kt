package io.github.danielguillaumont.scout.engine

import io.github.danielguillaumont.scout.engine.Verdict.BE_CAREFUL
import io.github.danielguillaumont.scout.engine.Verdict.LIKELY_SCAM
import io.github.danielguillaumont.scout.engine.Verdict.NO_RED_FLAGS
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import org.junit.jupiter.api.DynamicTest
import org.junit.jupiter.api.TestFactory

/**
 * End-to-end fixtures: real-world-style messages with the verdict and red flags we expect.
 * These are written by hand to cover every text rule and the common legit look-alikes
 * (2FA codes, real delivery notices) that must NOT be flagged.
 */
class FixtureTest {
    private val engine = ScoutEngine()

    private data class Case(val text: String, val verdict: Verdict, val flags: Set<String> = emptySet(), val notFlags: Set<String> = emptySet())

    private val scams = listOf(
        Case(
            "CRA FINAL NOTICE: you owe \$1,842 in back taxes. Pay within 24 hrs with Apple gift cards or a warrant will be issued for your arrest.",
            LIKELY_SCAM,
            setOf("PT02", "PY01", "PR01", "PR02")
        ),
        Case(
            "Hi Mum, my phone broke so this is my new number. Can you help me pay a bill today? I'll pay you back tomorrow x",
            LIKELY_SCAM,
            setOf("PR04", "PY08")
        ),
        Case(
            "Grandma its me, I lost my phone. This is my new number. I am in trouble and need \$900 in Apple gift cards today, please dont tell mom.",
            LIKELY_SCAM,
            setOf("PR04", "PR05", "PY01")
        ),
        // Found by the Daily Walk agreement test (M8).
        Case("Rogers: We are upgrading your SIM card. Reply with the 6-digit code we just sent you to keep your service.", LIKELY_SCAM, setOf("PT10", "PY12")),
        Case("Hi, I sent you a 6-digit code by mistake. Can you send it back to me please?", BE_CAREFUL, setOf("PY12")),
        Case("Invoice update: our bank details have changed. Please wire the payment to the new account today.", BE_CAREFUL, setOf("PY03")),
        Case("Lots of people want this PS5. Send a \$100 deposit by e-Transfer to hold it and it's yours.", LIKELY_SCAM, setOf("PY04", "PR09")),
        Case("Your Geek Squad plan renewed for \$399.99. To cancel and get a refund, call 1-888-555-0123 today.", LIKELY_SCAM, setOf("PT04", "PT09")),
        Case("Is this still available? I'm interested. Let's talk on WhatsApp, my number is 555-0177.", BE_CAREFUL, setOf("PR12", "PT12")),
        // The "Hi Mum" scam opens with just a new number; the ask comes in a later text. Checking on the old number is right.
        Case("Mom it's me, I got a new phone so save this number! See you Sunday for lunch.", BE_CAREFUL, setOf("PR04")),
        Case(
            "It's your grandson. I got a new phone, I'm in the hospital and need help with a bill. Please send money today.",
            LIKELY_SCAM,
            setOf("PR04")
        ),
        Case(
            "Canada Post: your package is on hold due to an unpaid customs fee of \$1.99. Pay now: canadapost-redeliver.top/pay",
            LIKELY_SCAM,
            setOf("PT03", "PY06", "PL01")
        ),
        Case(
            "RBC Alert: unusual sign-in detected. Your account will be locked. Verify now at rbc-secure-help.com",
            LIKELY_SCAM,
            setOf("PT01", "PL01")
        ),
        Case(
            "This is your bank's fraud team. To protect your savings we need you to move your money to a safe account today.",
            LIKELY_SCAM,
            setOf("PY13")
        ),
        Case("We sent you a code. Please send it to me so I can verify your account. - PayPal Support", LIKELY_SCAM, setOf("PY12")),
        Case(
            "Hey, I accidentally sent you \$500 instead of \$50 on e-Transfer. Can you send back the difference?",
            LIKELY_SCAM,
            setOf("PY05")
        ),
        Case(
            "I recorded you through your webcam. Pay \$900 in bitcoin or I will send the video to all your contacts.",
            LIKELY_SCAM,
            setOf("PR10", "PY02")
        ),
        Case(
            "Microsoft Security: your computer is infected with a virus. Call 1-888-555-0199 now and install AnyDesk so we can fix it.",
            LIKELY_SCAM,
            setOf("PT04", "PY07")
        ),
        Case(
            "Your Netflix payment failed. Update your billing details within 24 hours to avoid suspension: http://netflix-billing.xyz/update",
            LIKELY_SCAM,
            setOf("PT09", "PL01")
        ),
        Case(
            "407 ETR: You have an unpaid toll balance of \$7.45. Pay now to avoid a penalty: https://407etr-payment.icu",
            LIKELY_SCAM,
            setOf("PY11")
        ),
        Case(
            "Congratulations! You've won a \$1000 Walmart gift card. Claim your prize here: bit.ly/3xYzAbC",
            LIKELY_SCAM,
            setOf("PR03", "PY01", "PL02")
        ),
        Case(
            "Remote job offer: earn \$300 per day, no experience needed. Simple tasks rating products. Interview on Telegram. A small registration fee of \$50 is required.",
            LIKELY_SCAM,
            setOf("PT11", "PY10")
        ),
        Case(
            "Is this item still available? My courier will pick it up. I paid via Zelle, please click the link to claim the payment and verify your email.",
            LIKELY_SCAM,
            setOf("PT12")
        ),
        Case(
            "Binance support here. Your account is frozen. To withdraw your profit you must deposit 0.05 BTC to unlock it.",
            LIKELY_SCAM,
            setOf("PT13", "PY02")
        ),
        Case(
            "Guaranteed returns of 30% a month with our crypto trading platform. Zero risk. Send USDT to start.",
            LIKELY_SCAM,
            setOf("PY09", "PY02")
        ),
        Case(
            "Hydro One: your power will be disconnected today due to an overdue bill. Pay now at 1-855-555-0142 to avoid shut off.",
            LIKELY_SCAM,
            setOf("PT08")
        ),
        Case(
            "Are you at your desk? I need a quick favour. Please buy 5 Google Play gift cards for a client, I'm in a meeting. - John, CEO",
            LIKELY_SCAM,
            setOf("PT05", "PY01")
        ),
        Case(
            "Grandma it's me, your grandson. I had an accident and I'm in jail. Please don't tell mom. I need bail money, can you send it by wire transfer?",
            LIKELY_SCAM,
            setOf("PT06", "PR05", "PY03")
        ),
        Case(
            "RCMP Officer: there is a warrant in your name. Pay the fine in bitcoin today to avoid arrest. Case number 4471.",
            LIKELY_SCAM,
            setOf("PT07", "PY02", "PR02")
        ),
        Case(
            "Rogers: your SIM card will be deactivated today. Confirm your account at http://192.168.44.12/rogers/login",
            LIKELY_SCAM,
            setOf("PT10", "PL13")
        ),
        Case(
            "Your Apple ID has been locked due to unusual sign-in activity. Verify now: https://apple.com.id-verify.support/login",
            LIKELY_SCAM,
            setOf("PT09", "PL05")
        ),
        Case(
            "Your PayPal account is limited. Log in at https://www.xn--pypal-4ve.com to restore access.",
            LIKELY_SCAM,
            setOf("PT01", "PL04")
        ),
        Case("Amazon: your order is on hold. Verify your payment at arnazon-support.com/verify", LIKELY_SCAM, setOf("PT09", "PL01")),
        Case("Pay the CRA balance with g1ft c@rds today or face legal action.", LIKELY_SCAM, setOf("PY01", "PT02")),
        Case("CRA notice: buy G I F T  C A R D S to clear your tax debt now.", LIKELY_SCAM, setOf("PY01", "PT02")),
        Case("Your package could not be delivered. Download our tracking app to reschedule: dhl-track.apk", LIKELY_SCAM, setOf("PL10")),
        Case("Your USPS package is held. Update your address: hxxps://usps-redeliver[.]top/track", LIKELY_SCAM, setOf("PT03", "PL01")),
        Case(
            "CRA: you are eligible for a tax refund of \$612.45. Claim your refund within 48 hours: https://cra-refund-ca.top/claim",
            LIKELY_SCAM,
            setOf("PT02", "PR03")
        ),
        Case(
            "Interac e-Transfer: you received \$450.00. To deposit, verify your bank login at interac-deposit-secure.com",
            LIKELY_SCAM,
            setOf("PL01")
        ),
    )

    private val suspicious = listOf(
        Case(
            "Hi! Sorry, wrong number. Is this Emily? It's Anna from yoga. Anyway you seem nice, where are you from?",
            BE_CAREFUL,
            setOf("PR13")
        ),
        Case(
            "Exclusive offer, only 3 spots left! Guaranteed returns on our new investment program. Message me on WhatsApp.",
            LIKELY_SCAM,
            setOf("PY09")
        ),
        Case(
            "Your Spotify account: unusual sign-in activity. Verify your account here https://spotify.com-login.help/verify",
            LIKELY_SCAM,
            setOf("PT09", "PL05")
        ),
        Case("Earn money from home in your spare time, flexible hours! Text me for details.", NO_RED_FLAGS),
        Case("Is this you in this video? lol https://bit.ly/4kZ9xQ2", BE_CAREFUL, setOf("PR11", "PL02")),
        Case(
            "Let's continue on Telegram, I'll explain the opportunity there. You'll get your money back in a week, just send the deposit.",
            BE_CAREFUL,
            setOf("PR12", "PY08")
        ),
        Case("Please install AnyDesk so I can take a look at your phone.", BE_CAREFUL, setOf("PY07")),
        Case("Visit http://203.0.113.7/login to see the document.", BE_CAREFUL, setOf("PL13")),
    )

    private val legit = listOf(
        Case(
            "Your verification code is 482913. It expires in 10 minutes. Don't share this code with anyone.",
            NO_RED_FLAGS,
            notFlags = setOf("PY12", "PR05")
        ),
        Case("Your Amazon order #112-4432 has shipped and will arrive Tuesday. Track it at https://www.amazon.ca/orders", NO_RED_FLAGS),
        Case("Hey are we still on for dinner at 7? I'll bring dessert.", NO_RED_FLAGS),
        Case("Grandma it's me! Thanks for the birthday card, love you.", NO_RED_FLAGS),
        Case("Reminder: rent is due on the 1st. Same account as always, thanks!", NO_RED_FLAGS),
        Case("Is the bike still available? I can pick it up Saturday and pay cash.", NO_RED_FLAGS),
        Case("Reminder: your dentist appointment is tomorrow at 2:30 pm. Reply C to confirm.", NO_RED_FLAGS),
        Case(
            "RBC: You've received an Interac e-Transfer from JANE DOE for \$40.00 and it has been deposited into your account.",
            NO_RED_FLAGS
        ),
        Case("Mom, can you pick me up from practice at 5?", NO_RED_FLAGS),
        Case("Your Rogers bill for December is ready. View it in the MyRogers app.", NO_RED_FLAGS),
        Case("Happy birthday! Hope you have a great day. Love you!", NO_RED_FLAGS),
        Case("Meeting moved to 3pm, same room. Agenda: https://docs.google.com/document/d/abc123", NO_RED_FLAGS),
        Case("Canada Post: your parcel was delivered to your mailbox at 2:14 PM.", NO_RED_FLAGS),
        Case("Thanks for your order! Your receipt total is \$23.50. Questions? Visit costco.ca/help", NO_RED_FLAGS),
        Case("Can you send me that recipe you mentioned? The one with the lemon.", NO_RED_FLAGS),
        Case("Your Netflix membership will renew on Jan 4. No action needed.", NO_RED_FLAGS),
        Case("Hi dad, I got the job!! Starting Monday. Thanks for all the help with my resume.", NO_RED_FLAGS),
        Case("The game starts at 8. Did you see the score last night?", NO_RED_FLAGS),
        Case("Pharmacy: your prescription is ready for pick-up at Main St.", NO_RED_FLAGS),
        Case("Bitcoin hit a new high today, did you see the news?", NO_RED_FLAGS, notFlags = setOf("PY02")),
        Case("I'll pay you back for lunch tomorrow, thanks!", NO_RED_FLAGS),
        Case("Your Uber Eats order is on the way. Delivery fee: \$2.99.", NO_RED_FLAGS, notFlags = setOf("PY06")),
        Case("Can you call me when you get a chance? Nothing urgent.", NO_RED_FLAGS),
    )

    private fun run(cases: List<Case>, label: String) = cases.mapIndexed { i, c ->
        DynamicTest.dynamicTest("$label #${i + 1}: ${c.text.take(60)}") {
            val a = engine.analyze(c.text)
            val got = a.flagIds.toSet()
            assertEquals(c.verdict, a.verdict, "verdict for \"${c.text}\" (flags=$got, score=${"%.2f".format(a.score)})")
            for (f in c.flags) assertTrue(f in got, "expected $f in $got for \"${c.text}\"")
            for (f in c.notFlags) assertTrue(f !in got, "did not expect $f in $got for \"${c.text}\"")
        }
    }

    @TestFactory
    fun scams() = run(scams, "scam")

    @TestFactory
    fun suspicious() = run(suspicious, "careful")

    @TestFactory
    fun legit() = run(legit, "legit")
}
