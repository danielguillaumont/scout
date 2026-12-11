package io.github.danielguillaumont.scout.data

import android.content.Context
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import io.github.danielguillaumont.scout.help.Happened
import io.github.danielguillaumont.scout.help.Region
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore by preferencesDataStore(name = "scout_settings")

/** The person to call or text after a scary verdict. */
data class MyPerson(val name: String, val phone: String)

data class Settings(
    val onboarded: Boolean = false,
    val simpleMode: Boolean = false,
    val keepText: Boolean = false,
    val person: MyPerson? = null,
    val bark: Boolean = false,
    /** Null until the user picks; the screens fall back to the phone's locale. */
    val region: Region? = null,
    /** What the user said happened in the emergency flow, and which steps they ticked off. Kept so they can come back. */
    val happened: Set<Happened> = emptySet(),
    val stepsDone: Set<String> = emptySet(),
) {
    val regionOrDefault: Region get() = region ?: Region.fromLocale()
}

class SettingsStore(private val context: Context) {
    private object Keys {
        val onboarded = booleanPreferencesKey("onboarded")
        val simple = booleanPreferencesKey("simple_mode")
        val keepText = booleanPreferencesKey("keep_text")
        val personName = stringPreferencesKey("person_name")
        val personPhone = stringPreferencesKey("person_phone")
        val bark = booleanPreferencesKey("bark")
        val region = stringPreferencesKey("region")
        val happened = stringSetPreferencesKey("happened")
        val stepsDone = stringSetPreferencesKey("steps_done")
    }

    val settings: Flow<Settings> = context.dataStore.data.map { p -> p.toSettings() }

    private fun Preferences.toSettings(): Settings {
        val name = this[Keys.personName]
        val phone = this[Keys.personPhone]
        return Settings(
            onboarded = this[Keys.onboarded] ?: false,
            simpleMode = this[Keys.simple] ?: false,
            keepText = this[Keys.keepText] ?: false,
            person = if (!name.isNullOrBlank() && !phone.isNullOrBlank()) MyPerson(name, phone) else null,
            bark = this[Keys.bark] ?: false,
            region = this[Keys.region]?.let { r -> Region.entries.firstOrNull { it.name == r } },
            happened = this[Keys.happened].orEmpty().mapNotNull { h -> Happened.entries.firstOrNull { it.name == h } }.toSet(),
            stepsDone = this[Keys.stepsDone].orEmpty(),
        )
    }

    suspend fun setOnboarded(value: Boolean) = context.dataStore.edit { it[Keys.onboarded] = value }
    suspend fun setSimpleMode(value: Boolean) = context.dataStore.edit { it[Keys.simple] = value }
    suspend fun setKeepText(value: Boolean) = context.dataStore.edit { it[Keys.keepText] = value }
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
