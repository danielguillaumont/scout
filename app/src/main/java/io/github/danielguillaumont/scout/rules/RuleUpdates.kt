package io.github.danielguillaumont.scout.rules

import android.content.Context
import android.util.Log
import io.github.danielguillaumont.scout.engine.RulePacks
import io.github.danielguillaumont.scout.engine.RuleSigning
import io.github.danielguillaumont.scout.net.KennelClient
import java.io.File

/**
 * Signed rule packs (F12): new scam types between app releases. At most once a week Scout asks
 * kennel for the pack. It is used only if its Ed25519 signature matches the key built into this
 * app and its version is higher than any pack seen before. On any problem Scout keeps the rules it
 * has. The request carries nothing about the user: it is the same file for everyone.
 */
class RuleUpdates(context: Context, private val kennel: KennelClient, private val publicKey: String) {
    private val file = File(context.noBackupFilesDir, "rules/rules.signed.json")
    private val prefs = context.getSharedPreferences("rule_updates", Context.MODE_PRIVATE)

    val enabled: Boolean get() = publicKey.isNotBlank() && kennel.enabled

    /** Puts the saved pack back in use. The signature is checked again, as the file could be damaged. */
    fun loadSaved() {
        if (!enabled || !file.exists()) return
        runCatching { RulePacks.install(RuleSigning.open(file.readBytes(), publicKey)) }
            .onFailure {
                Log.w(TAG, "Saved rule pack refused: ${it.javaClass.simpleName}")
                file.delete()
            }
    }

    /** Fetches a newer pack if a week has passed since the last check (a day, after a failure). */
    suspend fun checkIfDue(now: Long = System.currentTimeMillis()) {
        if (!enabled || now < prefs.getLong(NEXT_CHECK, 0)) return
        val response = kennel.rules()
        prefs.edit().putLong(NEXT_CHECK, now + if (response.ok) WEEK else DAY).apply()
        val bytes = response.bytes ?: return
        val highest = maxOf(prefs.getLong(HIGHEST, 0), RulePacks.active.version)
        val pack = runCatching { RuleSigning.openNewer(bytes, publicKey, highest) }
            .onFailure { Log.i(TAG, "Rule pack not used: ${it.message}") }
            .getOrNull() ?: return
        file.parentFile?.mkdirs()
        val tmp = File(file.path + ".tmp")
        tmp.writeBytes(bytes)
        if (!tmp.renameTo(file)) {
            tmp.delete()
            return
        }
        prefs.edit().putLong(HIGHEST, pack.version).apply()
        RulePacks.install(pack)
        Log.i(TAG, "Rule pack ${pack.version} in use")
    }

    private companion object {
        const val TAG = "ScoutRules"
        const val NEXT_CHECK = "next_check"
        const val HIGHEST = "highest_version"
        const val DAY = 24L * 60 * 60 * 1000
        const val WEEK = 7 * DAY
    }
}
