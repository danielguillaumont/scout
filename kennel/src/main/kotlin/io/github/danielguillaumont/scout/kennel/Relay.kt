package io.github.danielguillaumont.scout.kennel

import java.time.Duration
import java.time.Instant
import java.util.Base64
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.long
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody

/**
 * Pack alerts: the app sends a push token and a sealed box, the relay hands them to Firebase Cloud
 * Messaging. The box is end-to-end encrypted on the phone (see the `pack` module), so this server
 * can't read it. Nothing is stored, and neither the token nor the box is ever logged.
 */
@Serializable
data class RelayRequest(val to: String, val box: String)

enum class PushResult {
    SENT,

    /** The token is no longer valid (the app was uninstalled or its token changed). */
    GONE,
    FAILED,
}

fun interface Pusher {
    fun push(
        token: String,
        box: String,
    ): PushResult
}

object RelayRules {
    private val TOKEN = Regex("^[A-Za-z0-9_:\\-]{20,400}$")

    /** Sealed boxes are at most this many bytes (matches the app's limit). */
    const val MAX_BOX = 3_000

    fun valid(req: RelayRequest): Boolean {
        if (!TOKEN.matches(req.to) || req.box.length > MAX_BOX * 4 / 3 + 4) return false
        val bytes = runCatching { Base64.getDecoder().decode(req.box) }.getOrNull() ?: return false
        return bytes.size in 48..MAX_BOX
    }
}

/**
 * Sends through the FCM HTTP v1 API as this server's own Google service account. On Cloud Run the
 * access token comes from the metadata server, so there's no key file to leak.
 */
class FcmPusher(
    private val projectId: String,
    private val http: OkHttpClient =
        OkHttpClient.Builder()
            .connectTimeout(Duration.ofSeconds(5))
            .readTimeout(Duration.ofSeconds(10))
            .followRedirects(false)
            .build(),
    private val now: () -> Instant = Instant::now,
) : Pusher {
    private var accessToken: String? = null
    private var expires: Instant = Instant.EPOCH

    @Synchronized
    private fun token(): String {
        accessToken?.let { if (now().isBefore(expires.minusSeconds(60))) return it }
        val req =
            Request.Builder()
                .url("http://metadata.google.internal/computeMetadata/v1/instance/service-accounts/default/token")
                .header("Metadata-Flavor", "Google")
                .build()
        http.newCall(req).execute().use { res ->
            check(res.isSuccessful) { "metadata ${res.code}" }
            val o = json.decodeFromString<JsonObject>(res.body!!.string())
            val t = o["access_token"]!!.jsonPrimitive.content
            accessToken = t
            expires = now().plusSeconds(o["expires_in"]!!.jsonPrimitive.long)
            return t
        }
    }

    override fun push(
        token: String,
        box: String,
    ): PushResult {
        val body =
            buildMessage(token, box).toRequestBody("application/json".toMediaType())
        val req =
            Request.Builder()
                .url("https://fcm.googleapis.com/v1/projects/$projectId/messages:send")
                .header("Authorization", "Bearer ${token()}")
                .post(body)
                .build()
        return http.newCall(req).execute().use { res ->
            when {
                res.isSuccessful -> PushResult.SENT
                // FCM answers 404 UNREGISTERED, or 400 for a malformed token.
                res.code == 404 || (res.code == 400 && "registration token" in res.body!!.string()) -> PushResult.GONE
                else -> PushResult.FAILED
            }
        }
    }

    companion object {
        private val json = Json { ignoreUnknownKeys = true }

        /** A data-only message, high priority, kept for up to 3 days if the phone is off. */
        fun buildMessage(
            token: String,
            box: String,
        ): String =
            """{"message":{"token":${q(token)},"data":{"box":${q(box)}},""" +
                """"android":{"priority":"HIGH","ttl":"259200s"}}}"""

        // Tokens and base64 never contain quotes or backslashes (RelayRules checks), but be safe.
        private fun q(s: String) = "\"" + s.replace("\\", "\\\\").replace("\"", "\\\"") + "\""
    }
}
