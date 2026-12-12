package io.github.danielguillaumont.scout.engine

import com.google.crypto.tink.subtle.Ed25519Sign
import com.google.crypto.tink.subtle.Ed25519Verify
import java.util.Base64
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/**
 * Ed25519 signatures for rule packs (F12). The app holds only the public key; the private key
 * lives in a GitHub secret and signs the pack when `kennel` is deployed. A signed pack is:
 *
 * `{"payload": base64(rules.json bytes), "signature": base64(Ed25519 over those bytes)}`
 *
 * Tink is `compileOnly` here: the app brings `tink-android` and the CLI brings `tink`, while
 * `kennel` never calls this and so doesn't need it.
 */
object RuleSigning {
    @Serializable
    data class Signed(val payload: String, val signature: String)

    class KeyPair(val publicKey: String, val privateKey: String)

    private val json = Json { ignoreUnknownKeys = true }
    private val b64 = Base64.getEncoder()
    private val unb64 = Base64.getDecoder()

    fun newKeyPair(): KeyPair {
        val pair = Ed25519Sign.KeyPair.newKeyPair()
        return KeyPair(b64.encodeToString(pair.publicKey), b64.encodeToString(pair.privateKey))
    }

    /** Checks [rules] and signs it. Returns the signed pack as JSON. */
    fun sign(rules: ByteArray, privateKey: String): String {
        RulePacks.parse(rules)
        val signature = Ed25519Sign(unb64.decode(privateKey.trim())).sign(rules)
        return json.encodeToString(Signed.serializer(), Signed(b64.encodeToString(rules), b64.encodeToString(signature)))
    }

    /**
     * Returns the pack inside [signed] if the signature is good for [publicKey] and the pack is
     * well formed. Throws otherwise ([java.security.GeneralSecurityException] for a bad signature).
     */
    fun open(signed: ByteArray, publicKey: String): RulePack {
        val envelope = runCatching { json.decodeFromString(Signed.serializer(), signed.decodeToString()) }
            .getOrElse { throw IllegalArgumentException("Not a signed rule pack") }
        val payload = unb64.decode(envelope.payload)
        Ed25519Verify(unb64.decode(publicKey.trim())).verify(unb64.decode(envelope.signature), payload)
        return RulePacks.parse(payload)
    }

    /** [open], and also refuses a pack that isn't newer than [current] (no rollback). */
    fun openNewer(signed: ByteArray, publicKey: String, current: Long): RulePack {
        val pack = open(signed, publicKey)
        require(pack.version > current) { "Pack ${pack.version} is not newer than $current" }
        return pack
    }
}
