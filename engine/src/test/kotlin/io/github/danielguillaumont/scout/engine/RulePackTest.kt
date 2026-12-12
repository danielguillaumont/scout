package io.github.danielguillaumont.scout.engine

import io.github.danielguillaumont.scout.engine.links.Brands
import io.github.danielguillaumont.scout.engine.links.LinkAnalyzer
import java.io.File
import java.security.GeneralSecurityException
import java.util.Base64
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Test

class RulePackTest {
    private val engine = ScoutEngine()

    @AfterEach
    fun uninstall() = RulePacks.install(null)

    private fun pack(sightings: String = SIGHTING, brands: String = BRAND, version: Long = 3) =
        """{"format":1,"version":$version,"sightings":[$sightings],"brands":[$brands]}""".toByteArray()

    @Test
    fun `the published pack is valid`() {
        val p = repoPack()
        assertTrue(p.version >= 1)
        assertTrue(p.sightings.isNotEmpty())
    }

    @Test
    fun `the published pack catches fund recovery scams`() {
        RulePacks.install(repoPack())
        val scam = engine.analyze(
            "We are a licensed fund recovery firm. We can recover the money you lost to scammers. Call 1-888-555-0199 today.",
        )
        assertTrue(scam.hasFlag("RS01"), "flags ${scam.flagIds}")
        assertTrue(scam.verdict != Verdict.NO_RED_FLAGS)
        // A store refund isn't a recovery scam.
        assertFalse(engine.analyze("Your return was received. You'll get your money back within 5 business days.").hasFlag("RS01"))
    }

    @Test
    fun `the published pack catches account checks by link`() {
        RulePacks.install(repoPack())
        val scam = engine.analyze("We detected unusual activity on your account. Verify your identity here: https://acct-check.com/v")
        assertTrue(scam.hasFlag("RS02"), "flags ${scam.flagIds}")
        assertEquals(Verdict.BE_CAREFUL, scam.verdict)
        val locked = engine.analyze("Your account has been locked due to suspicious activity. Restore access here: https://secure-restore.com/login")
        assertEquals(Verdict.LIKELY_SCAM, locked.verdict, "flags ${locked.flagIds}")
        // No link, or only the real website of the company it names: nothing to tap that could hurt.
        assertFalse(engine.analyze("We noticed suspicious activity, so we paused your card. Open the RBC app to review it.").hasFlag("RS02"))
        val real = engine.analyze("Netflix: We noticed unusual activity on your account. Review it at https://www.netflix.com/account")
        assertFalse(real.hasFlag("RS02"), "flags ${real.flagIds}")
        assertEquals(Verdict.NO_RED_FLAGS, real.verdict)
        val apple = engine.analyze("Your Apple ID was used to sign in on a new iPhone. If this wasn't you, change your password at https://appleid.apple.com")
        assertEquals(Verdict.NO_RED_FLAGS, apple.verdict, "flags ${apple.flagIds}")
    }

    @Test
    fun `a link to the named company's real site doesn't meet needs LINK`() {
        RulePacks.install(RulePacks.parse(pack())) // RS99 needs a link
        assertTrue(engine.analyze("Unpaid toll of \$4.15: https://pay-roads.top/x").hasFlag("RS99"))
        assertFalse(engine.analyze("407 ETR: unpaid toll of \$4.15. Pay at https://www.407etr.com/pay").hasFlag("RS99"))
        // A brand's domain where anyone can publish still counts as a link to somewhere else.
        assertTrue(engine.analyze("PayPal: unpaid toll of \$4.15. Pay at https://paypal.me/tollsnow").hasFlag("RS99"))
    }

    @Test
    fun `a sighting fires only once installed`() {
        val text = "Reminder: you have an unpaid toll of \$4.15. Pay today to avoid a fee: https://pay-roads.top/x"
        assertFalse(engine.analyze(text).hasFlag("RS99"))
        RulePacks.install(RulePacks.parse(pack()))
        val a = engine.analyze(text)
        assertTrue(a.hasFlag("RS99"), "flags ${a.flagIds}")
        assertEquals("Unpaid toll", RedFlags["RS99"].title)
        val span = a.hits.single { it.flag.id == "RS99" }.spans.single()
        assertEquals("unpaid toll", text.substring(span.start, span.end))
        RulePacks.install(null)
        assertFalse(engine.analyze(text).hasFlag("RS99"))
        assertFailsWith<IllegalStateException> { RedFlags["RS99"] }
    }

    @Test
    fun `phrases match whole words after normalising`() {
        RulePacks.install(RulePacks.parse(pack()))
        assertTrue(engine.analyze("UNPAID T0LL notice https://x.top/a").hasFlag("RS99"))
        assertFalse(engine.analyze("the unpaid tollbooth job https://x.top/a").hasFlag("RS99"))
    }

    @Test
    fun `needs is respected`() {
        RulePacks.install(RulePacks.parse(pack()))
        assertFalse(engine.analyze("You have an unpaid toll. Please check your account.").hasFlag("RS99"))
    }

    @Test
    fun `alsoAny must match too`() {
        val s = SIGHTING.replace("\"needs\":\"LINK\"", "\"alsoAny\":[\"pay now\"]")
        RulePacks.install(RulePacks.parse(pack(sightings = s)))
        assertFalse(engine.analyze("Unpaid toll reminder").hasFlag("RS99"))
        assertTrue(engine.analyze("Unpaid toll reminder. Pay now.").hasFlag("RS99"))
    }

    @Test
    fun `pack brands catch look-alikes but not the real site`() {
        RulePacks.install(RulePacks.parse(pack()))
        assertEquals("Fake Toll Co", LinkAnalyzer.analyze("https://faketollco-billing.com/pay").imitatedBrand)
        assertNull(LinkAnalyzer.analyze("https://faketollco.ca/account").imitatedBrand)
        assertTrue(Brands.all.any { it.name == "Fake Toll Co" })
        RulePacks.install(null)
        assertFalse(Brands.all.any { it.name == "Fake Toll Co" })
    }

    @Test
    fun `bad packs are refused`() {
        val bad = listOf(
            """{"format":2,"version":1}""",
            """{"format":1,"version":0}""",
            "not json",
            String(pack(sightings = SIGHTING.replace("RS99", "PR01"))),
            String(pack(sightings = SIGHTING.replace("\"weight\":1.3", "\"weight\":9"))),
            String(pack(sightings = SIGHTING.replace("\"unpaid toll\"", "\"ab\""))),
            String(pack(sightings = "$SIGHTING,$SIGHTING")),
            String(pack(brands = BRAND.replace("Fake Toll Co", "RBC"))),
            String(pack(brands = BRAND.replace("faketollco.ca", "not a domain"))),
            String(pack(brands = BRAND.replace("\"faketollco\"", "\"ft\""))),
        )
        for (b in bad) assertFailsWith<IllegalArgumentException>(b) { RulePacks.parse(b.toByteArray()) }
    }

    @Test
    fun `signed packs open only with the right key and untouched`() {
        val keys = RuleSigning.newKeyPair()
        val signed = RuleSigning.sign(pack(), keys.privateKey).toByteArray()
        assertEquals(3, RuleSigning.open(signed, keys.publicKey).version)

        val other = RuleSigning.newKeyPair()
        assertFailsWith<GeneralSecurityException> { RuleSigning.open(signed, other.publicKey) }

        val tampered = String(signed).replace(
            Base64.getEncoder().encodeToString(pack()),
            Base64.getEncoder().encodeToString(pack(version = 99)),
        )
        assertFailsWith<GeneralSecurityException> { RuleSigning.open(tampered.toByteArray(), keys.publicKey) }
    }

    @Test
    fun `no rollback`() {
        val keys = RuleSigning.newKeyPair()
        val signed = RuleSigning.sign(pack(version = 3), keys.privateKey).toByteArray()
        assertEquals(3, RuleSigning.openNewer(signed, keys.publicKey, current = 2).version)
        assertFailsWith<IllegalArgumentException> { RuleSigning.openNewer(signed, keys.publicKey, current = 3) }
        assertFailsWith<IllegalArgumentException> { RuleSigning.openNewer(signed, keys.publicKey, current = 7) }
    }

    @Test
    fun `signing refuses a bad pack`() {
        val keys = RuleSigning.newKeyPair()
        assertFailsWith<IllegalArgumentException> { RuleSigning.sign("""{"format":1,"version":0}""".toByteArray(), keys.privateKey) }
    }

    companion object {
        private const val SIGHTING =
            """{"id":"RS99","group":"PAYMENT","title":"Unpaid toll","why":"Toll roads don't text you links.","weight":1.3,"strength":"MEDIUM","phrases":["unpaid toll"],"needs":"LINK"}"""
        private const val BRAND = """{"name":"Fake Toll Co","keywords":["faketollco"],"domains":["faketollco.ca"]}"""

        /** rules/rules.json from the repository (tests run in the engine folder). */
        fun repoPack(): RulePack = RulePacks.parse(File("../rules/rules.json").readBytes())
    }
}
