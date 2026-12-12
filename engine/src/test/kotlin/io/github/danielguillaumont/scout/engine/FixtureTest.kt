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
        // Prize you never entered for, claimed by calling or texting.
        Case(
            "URGENT! Your mobile number was awarded a \$2,000 bonus prize. This is our 2nd attempt to contact you. Call 1-888-555-0142 to claim.",
            LIKELY_SCAM,
            setOf("PR01", "PR03")
        ),
        Case("WINNER! You have been selected for a guaranteed cash prize of \$1,500. Call 1-866-555-0110 within 24 hours to claim your prize.", LIKELY_SCAM),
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
        // Coverage batch, December 2026: tolls, job tasks, crypto doubling, call-back refunds, Interac, tech support, government threats, advance fees.
        Case("E-ZPass: You have an unpaid toll balance of \$6.99. Pay now to avoid a \$50 late fee and suspension of your license: https://ezpass-tolls-pay.com/inv", LIKELY_SCAM),
        Case("407 ETR: Your account has an outstanding balance of \$12.51. Settle today to avoid collections. https://407etr-billing.top", LIKELY_SCAM),
        Case("Hi! I'm Jessica, a recruiter from Amazon. We have a part-time remote job: like videos and earn \$300-\$800 a day. Add me on WhatsApp to start.", LIKELY_SCAM),
        Case("Congratulations, you passed the interview! We will mail you a check for \$2,900 to buy your home office equipment from our approved vendor. Send back the extra by Zelle.", LIKELY_SCAM),
        Case("My uncle is a financial analyst and he shows me how to trade crypto. I made 30% profit this week, guaranteed returns. I can teach you, just download this app.", LIKELY_SCAM),
        Case("Elon Musk giveaway! Send 0.1 BTC to this wallet and get 0.2 BTC back instantly. Limited time only.", LIKELY_SCAM),
        Case("This is the RBC fraud department. Your account is compromised. To protect your money, move it to a safe account we set up for you today.", LIKELY_SCAM),
        Case("Amazon: Your order of iPhone 15 Pro (\$1,249.99) has been placed. If you did not make this purchase, call 1-888-555-0177 to cancel and get a refund.", LIKELY_SCAM),
        Case("CRA: You are eligible to receive a tax refund of \$384.20. Claim your deposit here before it expires: https://cra-refund-claim.com", LIKELY_SCAM),
        Case("Hydro One: Your power will be disconnected in 30 minutes due to an overdue bill. Pay now with Bitcoin at the nearest ATM to avoid disconnection.", LIKELY_SCAM),
        Case("My love, I am a US Army doctor in Syria. I need \$2,000 in iTunes gift cards to pay for my leave papers so I can finally come see you. Please don't tell anyone.", LIKELY_SCAM),
        Case("INTERAC e-Transfer: You have received \$500.00 CAD. Click to deposit your funds: https://interac-etransfer-deposit.net/claim", LIKELY_SCAM),
        Case("Netflix: Your payment was declined and your account is on hold. Update your billing details within 24 hours: https://netflix-billing-update.com", LIKELY_SCAM),
        Case("WARNING! Your computer has been infected with a virus. Call Microsoft Support at 1-866-555-0199 immediately. Do not turn off your computer.", LIKELY_SCAM),
        Case("Service Canada: Your Social Insurance Number has been suspended due to suspicious activity. Press 1 to speak with an officer or a warrant will be issued.", LIKELY_SCAM),
        Case("Canada Post: Your package is held at customs. A duty fee of \$2.99 is required for delivery. Pay here: https://canadapost-customs.top/pay", LIKELY_SCAM),
        Case("Instagram: Your account will be deleted within 24 hours for copyright violation. Appeal here to keep your account: https://instagram-appeal-center.com", LIKELY_SCAM),
        Case("I recorded you through your webcam. Pay \$1,500 in Bitcoin to the address below within 48 hours or I will send the video to all your contacts.", LIKELY_SCAM),
        Case("Your student loans are eligible for forgiveness under the new program! Act now, only a few spots left. Pay a one-time \$99 processing fee to apply.", LIKELY_SCAM),
        Case("Congratulations! You won a \$1,000 Walmart gift card. Claim your prize now, just pay \$4.95 shipping: https://walmart-winner.club", LIKELY_SCAM),
        Case("USPS: Your package could not be delivered due to an incomplete address. Update it within 12 hours: https://usps-addressfix.com", LIKELY_SCAM),
        Case("PayPal: We noticed unusual activity. Your account has been limited. Log in to restore access: https://paypal.com.secure-login.verify-id.ru", LIKELY_SCAM),
        Case("Apple ID: Your Apple ID was used to sign in on a new device in Russia. If this wasn't you, verify your identity now: https://appleid-verify-support.com", LIKELY_SCAM),
        // A real website plus a number to call: the number is the trap, so no "official link" cap.
        Case("RBC: Your account is locked due to suspicious activity. Call 416-555-0142 immediately or visit rbc.com to restore access.", LIKELY_SCAM),
        // Recent smishing, in the style of public reports from 2019-2023 (training/sources.json, imc25-smishing).
        Case("Dear customer, your SBI account will be blocked today. Please update your PAN card here: https://sbi-kyc-update.com/x", LIKELY_SCAM, setOf("PT01", "PR02")),
        Case("ATO: You are eligible for a tax refund of \$412.50. Update your details to receive it at https://refund-portal.com/claim", LIKELY_SCAM, setOf("PT02")),
        Case("Your SIM KYC has expired. Your number will be blocked in 24 hours. Call 416-555-0199 now to update.", LIKELY_SCAM, setOf("PT10", "PR02")),
        Case("Your HDFC credit card reward points worth Rs 4,850 expire today. Redeem your points in cash here: https://rewards-now.com/r", LIKELY_SCAM, setOf("PR03")),
        Case("Dear Jio user, your SIM will be deactivated today due to incomplete KYC. Call customer care 416-555-0177 immediately.", LIKELY_SCAM, setOf("PT10")),
        Case("We have locked your Apple ID for security reasons. Verify your identity here: https://id-verify-now.com", LIKELY_SCAM, setOf("PT09", "PR02")),
    )

    private val suspicious = listOf(
        Case("You have won \$5,000 cash! To claim, call 1-877-555-0123.", BE_CAREFUL, setOf("PR03")),
        Case("Your number was picked in our monthly draw and you've won an iPhone 16. To collect it, reply with your name and address.", BE_CAREFUL),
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
        // Coverage batch, December 2026. A bank alert with a number to call is "Be careful", not "Likely scam": real banks send these too.
        Case("Hi, is this Linda? We were supposed to meet for golf tomorrow. Oh sorry, wrong number! You seem nice though, where are you from?", BE_CAREFUL),
        Case("TD Fraud Alert: Did you attempt a purchase of \$899.00 at Best Buy? Reply YES or NO. If NO, call our fraud team at 1-833-555-0142 immediately.", BE_CAREFUL),
        // Recent delivery and utility smishing. The text alone can't prove these are fake, so "check first".
        Case("Canada Post: Your parcel cannot be delivered due to an incomplete address. Please confirm your address: https://cp-parcel-info.com/a1", BE_CAREFUL, setOf("PT03")),
        Case("Auspost: Your parcel was returned to the warehouse. Please confirm your delivery address: https://parcel-help.com/a", BE_CAREFUL, setOf("PT03")),
        // Every link goes to the company's real site and there's no number or reply: worth checking, not a likely scam.
        Case("Bell: Your account is suspended for non-payment. Pay now at bell.ca/pay to restore service.", BE_CAREFUL, setOf("PT10")),
        // A threat plus a link to tap, even when the text doesn't say who it's from.
        Case("Your account may be suspended. Please complete verification: https://acct-verify-now.com/x", BE_CAREFUL, setOf("PR02")),
        Case("From Three: We failed to take your bill. Pay via https://three-billing.com/p or services will be suspended.", BE_CAREFUL, setOf("PR02")),
        Case("Dear consumer, your electricity will be cut tonight at 9:30 pm because your last bill was not updated. Contact the electricity officer at 416-555-0142.", BE_CAREFUL, setOf("PT08", "PR02")),
    )

    private val legit = listOf(
        Case("Congrats, you won the office pool! Come grab your \$40 from my desk.", NO_RED_FLAGS),
        Case("Hi Sam, you won the raffle at the school fair! Reply with a good time to pick up your basket.", NO_RED_FLAGS),
        Case("Congratulations Jordan, you've been awarded the 2027 Merit Scholarship. Your advisor will email the details.", NO_RED_FLAGS),
        Case("We won! 3-1 in overtime. Call me after, I'm buying wings to celebrate.", NO_RED_FLAGS),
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
        // Coverage batch, December 2026: real-looking alerts that must stay quiet.
        Case("Your Uber code is 4821. Never share this code.", NO_RED_FLAGS),
        Case("Your package was delivered to your front door. Track it at https://www.canadapost-postescanada.ca/track-reperage/en", NO_RED_FLAGS),
        Case("Hey it's Sam, running about 10 min late. Grab me a coffee?", NO_RED_FLAGS),
        Case("Reminder: dentist appointment tomorrow at 3:00 pm. Reply C to confirm or call us to reschedule.", NO_RED_FLAGS),
        Case("INTERAC e-Transfer: JOHN SMITH sent you \$40.00 (CAD). Deposit at https://etransfer.interac.ca", NO_RED_FLAGS),
        Case("TD Alert: A purchase of \$54.20 at LOBLAWS was made on your credit card ending 1234. If you don't recognize it, call the number on the back of your card.", NO_RED_FLAGS),
        Case("Thanks for applying to Shopify! Your interview is booked for Tuesday at 2 pm on Google Meet. We look forward to talking with you.", NO_RED_FLAGS),
        Case("Your Rogers bill for \$85.12 is ready. It will be paid automatically on Dec 20. View it in the MyRogers app.", NO_RED_FLAGS),
        Case("Your Amazon order #112-5534 has shipped and will arrive Thursday. Track it in the Amazon app.", NO_RED_FLAGS),
        Case("Mom: dinner at 6 on Sunday, can you bring the salad? Love you", NO_RED_FLAGS),
        Case("G-482913 is your Google verification code.", NO_RED_FLAGS),
        Case("Reminder from Maple Grove School: picture day is Friday. Order forms are in your child's backpack.", NO_RED_FLAGS),
        Case("RBC: We noticed an unusual purchase of \$612.00 on your card ending 4410. If this wasn't you, call us at 1-800-769-2511.", NO_RED_FLAGS),
        Case("TD Fraud Alert: Did you attempt a \$250.00 purchase at WALMART on card ending 9921? Reply YES or NO. Msg&data rates may apply.", NO_RED_FLAGS),
        // Real notices that use the same words as recent smishing: a locked card with no link, or a link to the company's own site.
        Case("TD: Your Access Card has been locked after 3 incorrect PIN attempts. Visit any branch or call 1-866-222-3456 to unlock it.", NO_RED_FLAGS, notFlags = setOf("PR02")),
        Case("Your account has been locked. Please contact your branch.", NO_RED_FLAGS),
        Case("Purolator: Delivery attempted today at 2:10 PM. No one was home to sign. We'll try again tomorrow. Track: https://www.purolator.com/en/shipping/tracker?pin=335512", NO_RED_FLAGS),
        Case("FedEx: We couldn't deliver your package today because no one was available to sign. Manage your delivery at https://www.fedex.com/en-ca/tracking.html", NO_RED_FLAGS),
        Case("Amazon: Your package couldn't be delivered due to an incomplete address. Update it in Your Orders: https://www.amazon.ca/your-orders", NO_RED_FLAGS),
        Case("CRA: Your notice of assessment is ready. Sign in to My Account at canada.ca/my-cra-account to view it.", NO_RED_FLAGS),
        Case("Your PayPal account has been limited. Log in at paypal.com to see what's needed.", NO_RED_FLAGS),
        Case("Hey my card got blocked at the store lol, can you spot me for lunch?", NO_RED_FLAGS),
        Case("I redeemed my points for cash at Shoppers, got \$20 off!", NO_RED_FLAGS),
        Case("Your Apple ID was used to sign in on a new iPhone. If this wasn't you, change your password at https://appleid.apple.com", NO_RED_FLAGS),
        Case("Netflix: We noticed unusual activity on your account. Review it at https://www.netflix.com/account", NO_RED_FLAGS),
        Case("TD: We noticed unusual activity on your account. Review it at https://www.td.com/ca/en/personal-banking", NO_RED_FLAGS),
        Case("We noticed suspicious activity, so we paused your card. Open the RBC app to review it.", NO_RED_FLAGS),
        Case("Hi! Can you confirm your details for the party? RSVP here: https://www.evite.com/event/abc", NO_RED_FLAGS),
        Case("Please update your information before the school trip: https://forms.office.com/r/abc123", NO_RED_FLAGS),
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

    /** The published rule pack (rules/rules.json) must not change any of these answers. */
    @TestFactory
    fun withRulePack() = (run(scams, "scam") + run(suspicious, "careful") + run(legit, "legit")).map { t ->
        DynamicTest.dynamicTest("with rule pack: ${t.displayName}") {
            RulePacks.install(RulePackTest.repoPack())
            try {
                t.executable.execute()
            } finally {
                RulePacks.install(null)
            }
        }
    }
}
