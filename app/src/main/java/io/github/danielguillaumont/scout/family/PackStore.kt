package io.github.danielguillaumont.scout.family

import android.content.Context
import com.google.crypto.tink.Aead
import com.google.crypto.tink.KeyTemplates
import com.google.crypto.tink.RegistryConfiguration
import com.google.crypto.tink.aead.AeadConfig
import com.google.crypto.tink.integration.android.AndroidKeysetManager
import io.github.danielguillaumont.scout.pack.PackState
import java.io.File
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/** One line in the Pack feed: an alert this phone got, or one it sent about its owner. */
@Serializable
data class FeedItem(
    val name: String,
    val verdict: String,
    val flags: List<String>,
    val source: String,
    val at: Long,
    /** True for alerts this phone sent: the protected person sees every alert sent about them. */
    val sent: Boolean,
)

@Serializable
data class SavedPack(
    val publicKey: String,
    val privateKey: String,
    val myName: String = "",
    val state: PackState = PackState(),
    val feed: List<FeedItem> = emptyList(),
)

/**
 * The Pack's keys and members, in one file encrypted with a key that lives in the Android Keystore
 * (it never leaves the phone's secure hardware where there is some). Backups are off for the app,
 * so a restored phone starts with an empty pack.
 */
class PackStore(private val context: Context) {
    private val file = File(context.noBackupFilesDir, "pack.bin")
    private val json = Json { ignoreUnknownKeys = true }

    private val aead: Aead by lazy {
        AeadConfig.register()
        AndroidKeysetManager.Builder()
            .withSharedPref(context, "pack_keyset", "scout_pack_keys")
            .withKeyTemplate(KeyTemplates.get("AES256_GCM"))
            .withMasterKeyUri("android-keystore://scout_pack")
            .build()
            .keysetHandle
            .getPrimitive(RegistryConfiguration.get(), Aead::class.java)
    }

    fun load(): SavedPack? {
        if (!file.exists()) return null
        return runCatching {
            json.decodeFromString(SavedPack.serializer(), String(aead.decrypt(file.readBytes(), AD)))
        }.getOrNull()
    }

    fun save(pack: SavedPack) {
        val tmp = File(file.parentFile, "pack.bin.tmp")
        tmp.writeBytes(aead.encrypt(json.encodeToString(SavedPack.serializer(), pack).toByteArray(), AD))
        if (!tmp.renameTo(file)) {
            file.delete()
            tmp.renameTo(file)
        }
    }

    private companion object {
        val AD = "scout-pack-store-v1".toByteArray()
    }
}
