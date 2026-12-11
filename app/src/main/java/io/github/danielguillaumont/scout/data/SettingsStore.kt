package io.github.danielguillaumont.scout.data

import android.content.Context
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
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
)

class SettingsStore(private val context: Context) {
    private object Keys {
        val onboarded = booleanPreferencesKey("onboarded")
        val simple = booleanPreferencesKey("simple_mode")
        val keepText = booleanPreferencesKey("keep_text")
        val personName = stringPreferencesKey("person_name")
        val personPhone = stringPreferencesKey("person_phone")
        val bark = booleanPreferencesKey("bark")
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
        )
    }

    suspend fun setOnboarded(value: Boolean) = context.dataStore.edit { it[Keys.onboarded] = value }
    suspend fun setSimpleMode(value: Boolean) = context.dataStore.edit { it[Keys.simple] = value }
    suspend fun setKeepText(value: Boolean) = context.dataStore.edit { it[Keys.keepText] = value }
    suspend fun setBark(value: Boolean) = context.dataStore.edit { it[Keys.bark] = value }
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
