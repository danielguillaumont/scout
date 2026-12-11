package io.github.danielguillaumont.scout.watch

import io.github.danielguillaumont.scout.engine.ScoutEngine
import io.github.danielguillaumont.scout.engine.Verdict
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class WatcherTest {
    private var clock = 1_000_000L
    private var hour = 14
    private val watcher = Watcher(ScoutEngine(), ownPackage = "io.github.danielguillaumont.scout", now = { clock }, hourOfDay = { hour })
    private val prefs = WatchPrefs(apps = setOf("com.whatsapp", "com.google.android.apps.messaging"))

    private val scam = "CRA: You owe \$1,240 in back taxes. Pay today with Apple gift cards or police will be sent to your home."
    private val careful = "Hi Mom it's me, I got a new phone. Save this number"
    private val fine = "Running 10 minutes late, save me a seat please!"

    private fun post(text: String, pkg: String = "com.whatsapp", sender: String? = "+1 555 0100") = Posted(pkg, sender, text)

    @Test
    fun growlsAtAScamFromAWatchedApp() {
        val alert = watcher.consider(post(scam), prefs)
        assertNotNull(alert)
        alert!!
        assertEquals(Verdict.LIKELY_SCAM, alert.verdict)
        assertEquals("WhatsApp", alert.appLabel)
        assertEquals("+1 555 0100", alert.sender)
        assertTrue(alert.flagTitles.isNotEmpty() && alert.flagTitles.size <= 2)
        assertFalse(alert.silent)
    }

    @Test
    fun theAlertNeverShowsTheMessage() {
        val alert = watcher.consider(post(scam), prefs)!!
        // Only the tap action carries the text; nothing shown on the lock screen contains it.
        val shown = listOf(alert.appLabel, alert.sender.orEmpty()) + alert.flagTitles
        assertTrue(shown.none { "gift cards or police" in it })
    }

    @Test
    fun staysQuietForOrdinaryMessages() {
        assertNull(watcher.consider(post(fine), prefs))
    }

    @Test
    fun beCarefulOnlyWhenAskedFor() {
        assertNull(watcher.consider(post(careful), prefs))
        val w2 = Watcher(ScoutEngine(), "own", now = { clock }, hourOfDay = { hour })
        val alert = w2.consider(post(careful), prefs.copy(careful = true))
        assertEquals(Verdict.BE_CAREFUL, alert?.verdict)
    }

    @Test
    fun ignoresAppsTheUserDidNotPick() {
        assertNull(watcher.consider(post(scam, pkg = "com.facebook.orca"), prefs))
        assertNull(watcher.consider(post(scam), WatchPrefs()))
    }

    @Test
    fun ignoresItsOwnAlertsSummariesOngoingAndTinyMessages() {
        val everything = prefs.copy(apps = prefs.apps + "io.github.danielguillaumont.scout")
        assertNull(watcher.consider(post(scam, pkg = "io.github.danielguillaumont.scout"), everything))
        assertNull(watcher.consider(post(scam).copy(groupSummary = true), prefs))
        assertNull(watcher.consider(post(scam).copy(ongoing = true), prefs))
        assertNull(watcher.consider(post("gift cards"), prefs))
    }

    @Test
    fun theSameMessageOnlyGrowlsOnceADay() {
        assertNotNull(watcher.consider(post(scam), prefs))
        assertNull(watcher.consider(post(scam), prefs))
        assertNotNull("another app is another alert", watcher.consider(post(scam, pkg = "com.google.android.apps.messaging"), prefs))
        clock += Watcher.DAY_MS + 1
        assertNotNull(watcher.consider(post(scam), prefs))
    }

    @Test
    fun quietHoursMakeAlertsSilentNotMissing() {
        val quiet = prefs.copy(quietNight = true)
        hour = 23
        assertTrue(watcher.consider(post(scam), quiet)!!.silent)
        hour = 6
        assertTrue(watcher.consider(post(scam, pkg = "com.google.android.apps.messaging"), quiet)!!.silent)
        hour = 7
        assertFalse(watcher.consider(post(scam + " Now."), quiet)!!.silent)
    }

    @Test
    fun aBlankSenderIsDropped() {
        assertNull(watcher.consider(post(scam, sender = "  "), prefs)!!.sender)
    }
}
