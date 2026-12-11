package io.github.danielguillaumont.scout.engine

import io.github.danielguillaumont.scout.engine.links.LinkAnalyzer
import io.github.danielguillaumont.scout.engine.links.PublicSuffixes
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.CsvSource
import org.junit.jupiter.params.provider.ValueSource

class LinkAnalyzerTest {
    private fun report(url: String) = LinkAnalyzer.analyze(Extractors.links(url).single())

    @ParameterizedTest(name = "{0} -> {1}")
    @CsvSource(
        "paypal.com.account-verify.ru, account-verify.ru",
        "www.rbc.com, rbc.com",
        "a.b.example.co.uk, example.co.uk",
        "cra-arc.gc.ca, cra-arc.gc.ca",
        "my-site.github.io, my-site.github.io",
        "canada.ca, canada.ca",
    )
    fun `finds the registrable domain`(host: String, expected: String) {
        assertEquals(expected, PublicSuffixes.registrableDomain(host))
    }

    @ParameterizedTest
    @ValueSource(
        strings = [
            "https://www.rbc.com/online-banking", "https://www.amazon.ca/orders", "https://canada.ca/en/revenue-agency",
            "https://www.paypal.com/signin", "https://www.netflix.com/account", "https://docs.google.com/document/d/1",
            "https://www.canadapost-postescanada.ca/track", "https://www.apple.com/support", "https://www.wikipedia.org",
            "https://github.com/danielguillaumont", "https://www.cbc.ca/news", "https://www.costco.ca",
        ],
    )
    fun `real sites raise no red flags`(url: String) {
        val r = report(url)
        assertTrue(r.flagIds.isEmpty(), "unexpected ${r.flagIds} for $url: ${r.notes}")
    }

    @ParameterizedTest(name = "{0} -> {1}")
    @CsvSource(
        "rbc-secure-help.com, PL01",
        "paypa1.com, PL01",
        "arnazon-support.com, PL01",
        "g00gle-login.com, PL01",
        "netflix-billing.xyz, PL01",
        "canadapost-redeliver.top, PL01",
        "cra-refund-ca.top, PL01",
        "https://paypal.com.account-verify.ru/login, PL05",
        "https://login.example.net/www.paypal.com/signin, PL05",
        "https://www.xn--pypal-4ve.com, PL04",
        "https://bit.ly/3abcDEF, PL02",
        "http://45.12.33.9/login, PL13",
        "http://free-prize.top, PL06",
        "https://files.example.com/update.apk, PL10",
    )
    fun `catches phony links`(url: String, flag: String) {
        val r = report(url)
        assertTrue(flag in r.flagIds, "expected $flag for $url, got ${r.flagIds} ${r.notes}")
    }

    @Test
    fun `explains look-alikes in plain words`() {
        val r = report("rbc-secure-help.com")
        assertEquals("RBC", r.imitatedBrand)
        assertTrue(r.notes.any { "rbc.com" in it })
    }

    @Test
    fun `small businesses that share a word with a brand are not flagged`() {
        assertFalse("PL01" in report("rogersfamilydental.com").flagIds)
        assertFalse("PL01" in report("pineapple-recipes.com").flagIds)
        assertFalse("PL01" in report("craigslist.org").flagIds)
    }

    @Test
    fun `extracts defanged links`() {
        val links = Extractors.links("go to hxxps://evil[.]top/x now")
        assertEquals(1, links.size)
        assertEquals("https://evil.top/x", links[0].url)
        assertTrue(links[0].defanged)
    }

    @Test
    fun `does not treat abbreviations or emails as links`() {
        assertTrue(Extractors.links("e.g. see you at 5 p.m. or email me at jo@example.com").isEmpty())
    }

    @Test
    fun `each link flag gets its own explanation`() {
        val a = ScoutEngine().analyze("USPS: pay the fee at https://usps-redelivery.top/pay")
        val lookalike = a.hits.first { it.flag.id == "PL01" }.evidence
        val tld = a.hits.first { it.flag.id == "PL06" }.evidence
        assertTrue(lookalike != null && "usps.com" in lookalike, "PL01 evidence: $lookalike")
        assertTrue(tld != null && ".top" in tld, "PL06 evidence: $tld")
    }

    @Test
    fun `new brands are caught and their real sites are not`() {
        assertTrue("PL01" in report("wealthsimple-verify.com").flagIds)
        assertTrue("PL01" in report("roblox-free-robux.xyz").flagIds)
        assertTrue("PL01" in report("netfllx.com").flagIds)
        assertTrue("PL01" in report("aircanada-refund.top").flagIds)
        assertFalse("PL01" in report("wealthsimple.com").flagIds)
        assertFalse("PL01" in report("brave.com").flagIds)
        assertFalse("PL01" in report("hicloud.com").flagIds)
        assertFalse("PL01" in report("mobile.de").flagIds)
    }

    @Test
    fun `naming a brand and linking to its look-alike is a likely scam`() {
        val a = ScoutEngine().analyze("Wealthsimple: unusual sign-in detected. Verify your account now: https://login.wealthsimple-verify.com/secure")
        assertEquals(Verdict.LIKELY_SCAM, a.verdict, "flags=${a.flagIds}")
        assertTrue(a.overrideReason!!.contains("Wealthsimple"))
    }

    @Test
    fun `naming a brand and linking to its real site is fine`() {
        val a = ScoutEngine().analyze("Your Wealthsimple statement is ready at https://wealthsimple.com")
        assertEquals(null, a.overrideReason)
    }
}
