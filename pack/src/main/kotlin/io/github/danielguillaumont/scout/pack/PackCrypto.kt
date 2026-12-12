package io.github.danielguillaumont.scout.pack

import com.google.crypto.tink.HybridDecrypt
import com.google.crypto.tink.HybridEncrypt
import com.google.crypto.tink.InsecureSecretKeyAccess
import com.google.crypto.tink.KeysetHandle
import com.google.crypto.tink.RegistryConfiguration
import com.google.crypto.tink.hybrid.HpkeParameters
import com.google.crypto.tink.hybrid.HpkePrivateKey
import com.google.crypto.tink.hybrid.HpkePublicKey
import com.google.crypto.tink.hybrid.HybridConfig
import com.google.crypto.tink.util.Bytes
import com.google.crypto.tink.util.SecretBytes
import java.security.SecureRandom

/**
 * HPKE (RFC 9180) through Tink: X25519 key agreement, HKDF-SHA256, ChaCha20-Poly1305.
 *
 * Every sealed box binds a secret into HPKE's `info` parameter. `info` feeds the key schedule,
 * so a box made without the right secret can't be opened. That is what stops someone who only
 * knows a phone's public key and push token from sending it fake alerts:
 * - the first message of a pairing binds the invite secret from the QR code,
 * - every message after that binds the pair secret the two phones agreed on.
 */
object PackCrypto {
    private val params: HpkeParameters =
        HpkeParameters.builder()
            .setKemId(HpkeParameters.KemId.DHKEM_X25519_HKDF_SHA256)
            .setKdfId(HpkeParameters.KdfId.HKDF_SHA256)
            .setAeadId(HpkeParameters.AeadId.CHACHA20_POLY1305)
            .setVariant(HpkeParameters.Variant.NO_PREFIX)
            .build()

    private val random = SecureRandom()

    init {
        HybridConfig.register()
    }

    /** A phone's own key pair. Raw 32-byte X25519 keys, so they fit in a QR code. */
    class KeyPair(val publicKey: ByteArray, internal val privateKey: ByteArray) {
        /** For storing the key (the app encrypts it with the Android Keystore first). */
        fun privateKeyBytes(): ByteArray = privateKey.copyOf()
    }

    fun newKeyPair(): KeyPair {
        val key = KeysetHandle.generateNew(params).primary.key as HpkePrivateKey
        return KeyPair(
            publicKey = key.publicKey.publicKeyBytes.toByteArray(),
            privateKey = key.privateKeyBytes.toByteArray(InsecureSecretKeyAccess.get()),
        )
    }

    fun keyPairOf(publicKey: ByteArray, privateKey: ByteArray): KeyPair {
        require(publicKey.size == KEY_SIZE && privateKey.size == KEY_SIZE) { "bad key size" }
        return KeyPair(publicKey.copyOf(), privateKey.copyOf())
    }

    fun randomSecret(): ByteArray = ByteArray(SECRET_SIZE).also { random.nextBytes(it) }

    fun seal(
        recipientPublicKey: ByteArray,
        secret: ByteArray,
        plaintext: ByteArray,
    ): ByteArray = encrypter(recipientPublicKey).encrypt(plaintext, info(secret))

    /** Returns null for anything that isn't a box sealed to [me] with [secret]. */
    fun open(
        me: KeyPair,
        secret: ByteArray,
        box: ByteArray,
    ): ByteArray? =
        try {
            decrypter(me).decrypt(box, info(secret))
        } catch (e: java.security.GeneralSecurityException) {
            null
        }

    private fun info(secret: ByteArray): ByteArray = INFO_PREFIX + secret

    private fun publicKey(raw: ByteArray): HpkePublicKey {
        require(raw.size == KEY_SIZE) { "bad key size" }
        return HpkePublicKey.create(params, Bytes.copyFrom(raw), null)
    }

    private fun encrypter(recipient: ByteArray): HybridEncrypt =
        KeysetHandle.newBuilder()
            .addEntry(KeysetHandle.importKey(publicKey(recipient)).withRandomId().makePrimary())
            .build()
            .getPrimitive(RegistryConfiguration.get(), HybridEncrypt::class.java)

    private fun decrypter(me: KeyPair): HybridDecrypt {
        val key =
            HpkePrivateKey.create(
                publicKey(me.publicKey),
                SecretBytes.copyFrom(me.privateKey, InsecureSecretKeyAccess.get()),
            )
        return KeysetHandle.newBuilder()
            .addEntry(KeysetHandle.importKey(key).withRandomId().makePrimary())
            .build()
            .getPrimitive(RegistryConfiguration.get(), HybridDecrypt::class.java)
    }

    const val KEY_SIZE = 32
    const val SECRET_SIZE = 32
    private val INFO_PREFIX = "scout-pack-v1".toByteArray()
}
