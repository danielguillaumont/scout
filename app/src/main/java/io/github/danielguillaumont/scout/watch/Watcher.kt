package io.github.danielguillaumont.scout.watch

import io.github.danielguillaumont.scout.engine.ScoutEngine
import io.github.danielguillaumont.scout.engine.Verdict

/** Messaging apps On Watch can keep an eye on. Only the ones the user ticks are read. */
object WatchApps {
    data class App(val pkg: String, val label: String)

    val known = listOf(
        App("com.google.android.apps.messaging", "Messages"),
        App("com.samsung.android.messaging", "Samsung Messages"),
        App("com.whatsapp", "WhatsApp"),
        App("com.whatsapp.w4b", "WhatsApp Business"),
        App("com.facebook.orca", "Messenger"),
        App("org.telegram.messenger", "Telegram"),
        App("org.thoughtcrime.securesms", "Signal"),
        App("com.google.android.gm", "Gmail"),
        App("com.microsoft.office.outlook", "Outlook"),
        App("com.instagram.android", "Instagram"),
        App("com.facebook.katana", "Facebook"),
    )

    fun label(pkg: String): String = known.firstOrNull { it.pkg == pkg }?.label ?: pkg
}

/** One incoming notification, reduced to what Scout needs. Built by [WatchService]. */
data class Posted(
    val pkg: String,
    val sender: String?,
    val text: String,
    val ongoing: Boolean = false,
    val groupSummary: Boolean = false,
)

data class WatchPrefs(
    val apps: Set<String> = emptySet(),
    /** Also alert on "Be careful", not just "Likely scam". */
    val careful: Boolean = false,
    /** Alerts arrive silently between 10 pm and 7 am. */
    val quietNight: Boolean = false,
)

/** What Scout tells the user. Never contains the message itself: only who it's from and why. */
data class Alert(
    val pkg: String,
    val appLabel: String,
    val sender: String?,
    val verdict: Verdict,
    val flagTitles: List<String>,
    /** Red-flag IDs, for Pack alerts. */
    val flagIds: List<String> = emptyList(),
    val silent: Boolean,
    /** Kept only inside the alert's tap action, so tapping it can show the full check. */
    val text: String,
)

/**
 * Decides whether an incoming notification deserves a growl (F10). Pure Kotlin, so it is tested
 * without Android. It remembers fingerprints of recent messages, in memory only, so a message
 * that is posted again (edits, re-sorting, reconnects) doesn't alert twice.
 */
class Watcher(
    private val engine: ScoutEngine,
    private val ownPackage: String,
    private val now: () -> Long = System::currentTimeMillis,
    private val hourOfDay: (Long) -> Int = { java.time.Instant.ofEpochMilli(it).atZone(java.time.ZoneId.systemDefault()).hour },
) {
    private val seen = object : LinkedHashMap<Int, Long>(64, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<Int, Long>) = size > 500
    }

    @Synchronized
    fun consider(p: Posted, prefs: WatchPrefs): Alert? {
        if (p.pkg == ownPackage || p.pkg !in prefs.apps || p.ongoing || p.groupSummary) return null
        val text = p.text.trim()
        if (text.length < MIN_CHARS) return null

        val fingerprint = (p.pkg + '\u0000' + text).hashCode()
        val t = now()
        val last = seen[fingerprint]
        seen[fingerprint] = t
        if (last != null && t - last < DAY_MS) return null

        val a = engine.analyze(text)
        val alert = a.verdict == Verdict.LIKELY_SCAM || (a.verdict == Verdict.BE_CAREFUL && prefs.careful)
        if (!alert) return null
        val hour = hourOfDay(t)
        return Alert(
            pkg = p.pkg,
            appLabel = WatchApps.label(p.pkg),
            sender = p.sender?.trim()?.take(60)?.ifEmpty { null },
            verdict = a.verdict,
            flagTitles = a.hits.take(2).map { it.flag.title },
            flagIds = a.hits.map { it.flag.id },
            silent = prefs.quietNight && (hour >= 22 || hour < 7),
            text = text,
        )
    }

    companion object {
        /** Shorter than this is "ok", "lol" or a sticker: nothing to check. */
        const val MIN_CHARS = 12
        const val DAY_MS = 24 * 60 * 60 * 1000L
    }
}
