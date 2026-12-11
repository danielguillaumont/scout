package io.github.danielguillaumont.scout.engine

import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import org.junit.jupiter.api.Test

class ServerFlagsTest {
    private val engine = ScoutEngine()

    @Test
    fun `a short link that lands on a copycat bank is a likely scam`() {
        val text = "Your order is delayed. Track it here: https://tinyurl.com/2p8kz4x"
        val offline = engine.analyze(text)
        val report = ServerReport(
            url = "https://tinyurl.com/2p8kz4x",
            finalUrl = "https://canadapost-redeliver.top/pay",
            hops = listOf(
                Hop("https://tinyurl.com/2p8kz4x", 301, via = "http"),
                Hop("https://canadapost-redeliver.top/pay", 200),
            ),
            domainAgeDays = 4,
            page = PageSignals(title = "Canada Post", asksCard = true),
        )
        val online = engine.analyze(text, listOf(report))

        assertTrue(online.verdict.ordinal < offline.verdict.ordinal || online.verdict == Verdict.LIKELY_SCAM)
        assertEquals(Verdict.LIKELY_SCAM, online.verdict)
        val ids = online.flagIds.toSet()
        assertTrue("PL02" in ids)
        assertTrue("PL03" in ids)
        assertTrue("PL09" in ids)
        val hidden = online.hits.first { it.flag.id == "PL02" }
        assertEquals("This short link really goes to canadapost-redeliver.top.", hidden.evidence)
        // The flags sit on the link, so the verdict screen can highlight it.
        assertTrue(hidden.spans.isNotEmpty())
    }

    @Test
    fun `a password page on a new look-alike site raises PL09`() {
        val text = "Your Microsoft 365 password expires today. Keep your current password here: https://office365-keep-password.com"
        val report = ServerReport(
            url = "https://office365-keep-password.com",
            finalUrl = "https://office365-keep-password.com/",
            hops = listOf(Hop("https://office365-keep-password.com/", 200)),
            domainAgeDays = 12,
            page = PageSignals(title = "Sign in to your account", asksPassword = true),
        )
        val a = engine.analyze(text, listOf(report))
        assertEquals(Verdict.LIKELY_SCAM, a.verdict)
        assertEquals("The page asks for your password, and the site is only 12 days old.", a.hits.first { it.flag.id == "PL09" }.evidence)
        assertEquals("This website was made 12 days ago.", a.hits.first { it.flag.id == "PL03" }.evidence)
    }

    @Test
    fun `a redirect maze through three sites is flagged`() {
        val flags = ServerFlags.of(
            ServerReport(
                url = "https://bit.ly/x",
                finalUrl = "https://win-prize.xyz/",
                hops = listOf(
                    Hop("https://bit.ly/x", 301, via = "http"),
                    Hop("https://track.adclick-go.com/r?id=1", 302, via = "http"),
                    Hop("https://win-prize.xyz/", 200),
                ),
            ),
        )
        assertEquals("It bounces through 3 websites: bit.ly → adclick-go.com → win-prize.xyz.", flags["PL08"])
        assertTrue("PL06" in flags, "the destination's own flags count too")
    }

    @Test
    fun `an old real site with a login page raises nothing`() {
        val text = "Your statement is ready. Sign in at https://www.rbcroyalbank.com"
        val report = ServerReport(
            url = "https://www.rbcroyalbank.com",
            finalUrl = "https://www.rbcroyalbank.com/personal.html",
            hops = listOf(Hop("https://www.rbcroyalbank.com", 301, via = "http"), Hop("https://www.rbcroyalbank.com/personal.html", 200)),
            domainAgeDays = 10_000,
            page = PageSignals(title = "RBC Royal Bank", asksPassword = true),
        )
        assertTrue(ServerFlags.of(report).isEmpty())
        assertFalse(engine.analyze(text, listOf(report)).flagIds.any { it in setOf("PL03", "PL08", "PL09") })
    }

    @Test
    fun `a report for a link that is not in the text is ignored`() {
        val text = "See you at 6!"
        val a = engine.analyze(text, listOf(ServerReport(url = "https://evil.top", domainAgeDays = 1)))
        assertEquals(Verdict.NO_RED_FLAGS, a.verdict)
    }
}
