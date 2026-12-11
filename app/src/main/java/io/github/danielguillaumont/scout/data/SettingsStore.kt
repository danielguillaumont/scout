package io.github.danielguillaumont.scout.data

import android.content.Context
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import io.github.danielguillaumont.scout.help.Happened
import io.github.danielguillaumont.scout.help.Region
import io.github.danielguillaumont.scout.walk.Streak
import io.github.danielguillaumont.scout.watch.WatchPrefs
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore by preferencesDataStore(name = "scout_settings")

/** The person to call or text after a scary verdict. */
data class MyPerson(val name: String, val phone: String)

data class Settings(
    val onboarded: Boolean = false,
    val simpleMode: Boolean = false,
    val keepText: Boolean = false,
    /** "Check without opening links": never send links to kennel. */
    val offlineLinks: Boolean = false,
    val person: MyPerson? = null,
    val bark: Boolean = false,
    /** Null until the user picks; the screens fall back to the phone's locale. */
    val region: Region? = null,
    /** What the user said happened in the emergency flow, and which steps they ticked off. Kept so they can come back. */
    val happened: Set<Happened> = emptySet(),
    val stepsDone: Set<String> = emptySet(),
    /** On Watch: which apps to watch, and how. Off until the user ticks an app. */
    val watch: WatchPrefs = WatchPrefs(),
) {
    val regionOrDefault: Region get() = region ?: Region.fromLocale()
}

/** The Daily Walk's saved progress. */
data class WalkProgress(
    val streak: Streak = Streak(),
    val biscuits: Int = 0,
    /** Red flags the user has pointed out in a Walk: these are unlocked in the Field Guide. */
    val spotted: Set<String> = emptySet(),
    /** How many times each flag was pointed out in a Walk. Stored as "ID:count". */
    val spottedCounts: Map<String, Int> = emptyMap(),
)

class SettingsStore(private val context: Context) {
    private object Keys {
        val onboarded = booleanPreferencesKey("onboarded")
        val simple = booleanPreferencesKey("simple_mode")
        val keepText = booleanPreferencesKey("keep_text")
        val offlineLinks = booleanPreferencesKey("offline_links")
        val watchApps = stringSetPreferencesKey("watch_apps")
        val watchCareful = booleanPreferencesKey("watch_careful")
        val watchQuiet = booleanPreferencesKey("watch_quiet")
        val personName = stringPreferencesKey("person_name")
        val personPhone = stringPreferencesKey("person_phone")
        val bark = booleanPreferencesKey("bark")
        val region = stringPreferencesKey("region")
        val happened = stringSetPreferencesKey("happened")
        val stepsDone = stringSetPreferencesKey("steps_done")
        val streakDays = intPreferencesKey("walk_streak_days")
        val streakLast = longPreferencesKey("walk_streak_last")
        val streakRest = intPreferencesKey("walk_streak_rest_week")
        val biscuits = intPreferencesKey("walk_biscuits")
        val spotted = stringSetPreferencesKey("walk_spotted")
    }

    val walk: Flow<WalkProgress> = context.dataStore.data.map { p ->
        val counts = p[Keys.spotted].orEmpty().mapNotNull { e ->
            val (id, n) = e.split(':').let { it.getOrNull(0) to it.getOrNull(1)?.toIntOrNull() }
            if (id != null && n != null) id to n else null
        }.toMap()
        WalkProgress(
            streak = Streak(p[Keys.streakDays] ?: 0, p[Keys.streakLast] ?: Long.MIN_VALUE, p[Keys.streakRest] ?: -1),
            biscuits = p[Keys.biscuits] ?: 0,
            spotted = counts.keys,
            spottedCounts = counts,
        )
    }

    /** Saves a finished walk: streak, biscuits and newly spotted flags. Returns flags spotted for the first time. */
    suspend fun finishWalk(today: Long, earned: Int, spottedNow: Collection<String>): Set<String> {
        var fresh = emptySet<String>()
        context.dataStore.edit { p ->
            val streak = Streak(p[Keys.streakDays] ?: 0, p[Keys.streakLast] ?: Long.MIN_VALUE, p[Keys.streakRest] ?: -1).afterWalk(today)
            p[Keys.streakDays] = streak.days
            p[Keys.streakLast] = streak.lastDay
            p[Keys.streakRest] = streak.restWeek
            p[Keys.biscuits] = (p[Keys.biscuits] ?: 0) + earned
            val counts = p[Keys.spotted].orEmpty().mapNotNull { e ->
                e.split(':').takeIf { it.size == 2 }?.let { it[0] to (it[1].toIntOrNull() ?: 0) }
            }.toMap().toMutableMap()
            fresh = spottedNow.filter { it !in counts }.toSet()
            spottedNow.forEach { counts[it] = (counts[it] ?: 0) + 1 }
            p[Keys.spotted] = counts.map { (id, n) -> "$id:$n" }.toSet()
        }
        return fresh
    }

    val settings: Flow<Settings> = context.dataStore.data.map { p -> p.toSettings() }

    private fun Preferences.toSettings(): Settings {
        val name = this[Keys.personName]
        val phone = this[Keys.personPhone]
        return Settings(
            onboarded = this[Keys.onboarded] ?: false,
            simpleMode = this[Keys.simple] ?: false,
            keepText = this[Keys.keepText] ?: false,
            offlineLinks = this[Keys.offlineLinks] ?: false,
            person = if (!name.isNullOrBlank() && !phone.isNullOrBlank()) MyPerson(name, phone) else null,
            bark = this[Keys.bark] ?: false,
            region = this[Keys.region]?.let { r -> Region.entries.firstOrNull { it.name == r } },
            happened = this[Keys.happened].orEmpty().mapNotNull { h -> Happened.entries.firstOrNull { it.name == h } }.toSet(),
            stepsDone = this[Keys.stepsDone].orEmpty(),
            watch = WatchPrefs(
                apps = this[Keys.watchApps].orEmpty(),
                careful = this[Keys.watchCareful] ?: false,
                quietNight = this[Keys.watchQuiet] ?: false,
            ),
        )
    }

    suspend fun setOnboarded(value: Boolean) = context.dataStore.edit { it[Keys.onboarded] = value }
    suspend fun setSimpleMode(value: Boolean) = context.dataStore.edit { it[Keys.simple] = value }
    suspend fun setKeepText(value: Boolean) = context.dataStore.edit { it[Keys.keepText] = value }

    suspend fun setOfflineLinks(value: Boolean) = context.dataStore.edit { it[Keys.offlineLinks] = value }

    suspend fun setWatchApp(pkg: String, on: Boolean) = context.dataStore.edit {
        val now = it[Keys.watchApps].orEmpty()
        it[Keys.watchApps] = if (on) now + pkg else now - pkg
    }

    suspend fun setWatchCareful(value: Boolean) = context.dataStore.edit { it[Keys.watchCareful] = value }

    suspend fun setWatchQuiet(value: Boolean) = context.dataStore.edit { it[Keys.watchQuiet] = value }
    suspend fun setBark(value: Boolean) = context.dataStore.edit { it[Keys.bark] = value }
    suspend fun setRegion(region: Region) = context.dataStore.edit { it[Keys.region] = region.name }
    suspend fun setHappened(happened: Set<Happened>) = context.dataStore.edit { it[Keys.happened] = happened.map { h -> h.name }.toSet() }
    suspend fun setStepDone(key: String, done: Boolean) = context.dataStore.edit {
        val now = it[Keys.stepsDone].orEmpty()
        it[Keys.stepsDone] = if (done) now + key else now - key
    }

    /** Clears the emergency flow, and ticks from the What now plans. */
    suspend fun resetHelp() = context.dataStore.edit {
        it.remove(Keys.happened)
        it.remove(Keys.stepsDone)
    }

    suspend fun setPerson(person: MyPerson?) = context.dataStore.edit {
        if (person == null) {
            it.remove(Keys.personName)
            it.remove(Keys.personPhone)
        } else {
            it[Keys.personName] = person.name
            it[Keys.personPhone] = person.phone
        }
    }
}
