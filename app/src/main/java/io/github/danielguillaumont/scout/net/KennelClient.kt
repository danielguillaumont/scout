package io.github.danielguillaumont.scout.net

import io.github.danielguillaumont.scout.engine.ServerReport
import java.net.HttpURLConnection
import java.net.URL
import java.util.UUID
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/**
 * Asks `kennel` to follow a link (F7). Only the link is sent, never the message. The token is
 * random, lives only in memory and changes every day, so the server can rate-limit without
 * knowing who anyone is.
 */
class KennelClient(private val baseUrl: String) {
    val enabled: Boolean get() = baseUrl.isNotBlank()

    @Serializable
    private data class Body(val url: String)

    private val json = Json { ignoreUnknownKeys = true }
    private var token = UUID.randomUUID().toString()
    private var tokenDay = day()

    suspend fun inspect(url: String): ServerReport? = withContext(Dispatchers.IO) {
        if (!enabled) return@withContext null
        runCatching {
            val conn = URL("$baseUrl/v1/inspect").openConnection() as HttpURLConnection
            try {
                conn.connectTimeout = 3_000
                conn.readTimeout = 12_000 // room for a Cloud Run cold start; the on-phone answer shows first
                conn.requestMethod = "POST"
                conn.doOutput = true
                conn.setRequestProperty("Content-Type", "application/json")
                conn.setRequestProperty("X-Scout-Token", currentToken())
                conn.outputStream.use { it.write(json.encodeToString(Body.serializer(), Body(url)).toByteArray()) }
                if (conn.responseCode != 200) return@runCatching null
                val text = conn.inputStream.bufferedReader().use { it.readText() }
                json.decodeFromString(ServerReport.serializer(), text).copy(url = url)
            } finally {
                conn.disconnect()
            }
        }.getOrNull()
    }

    /** [ok] is false when the server couldn't be reached; [bytes] is null when it has no pack. */
    class RulesResponse(val ok: Boolean, val bytes: ByteArray?)

    /** The signed rule pack (F12). The same file for everyone, so no token is sent. */
    suspend fun rules(): RulesResponse = withContext(Dispatchers.IO) {
        if (!enabled) return@withContext RulesResponse(false, null)
        runCatching {
            val conn = URL("$baseUrl/v1/rules").openConnection() as HttpURLConnection
            try {
                conn.connectTimeout = 5_000
                conn.readTimeout = 15_000
                when (conn.responseCode) {
                    200 -> RulesResponse(true, conn.inputStream.use { readAtMost(it, MAX_RULES_BYTES) })
                    404 -> RulesResponse(true, null)
                    else -> RulesResponse(false, null)
                }
            } finally {
                conn.disconnect()
            }
        }.getOrElse { RulesResponse(false, null) }
    }

    private fun readAtMost(input: java.io.InputStream, max: Int): ByteArray? {
        val out = java.io.ByteArrayOutputStream()
        val buf = ByteArray(8192)
        while (true) {
            val n = input.read(buf)
            if (n < 0) return out.toByteArray()
            out.write(buf, 0, n)
            if (out.size() > max) return null
        }
    }

    @Serializable
    private data class RelayBody(val to: String, val box: String)

    enum class Relay { SENT, GONE, FAILED }

    /**
     * Pack alerts: hands kennel a push token and a box sealed on this phone. kennel passes it to
     * Firebase without being able to read it.
     */
    suspend fun relay(to: String, box: String): Relay = withContext(Dispatchers.IO) {
        if (!enabled) return@withContext Relay.FAILED
        runCatching {
            val conn = URL("$baseUrl/v1/relay").openConnection() as HttpURLConnection
            try {
                conn.connectTimeout = 5_000
                conn.readTimeout = 15_000
                conn.requestMethod = "POST"
                conn.doOutput = true
                conn.setRequestProperty("Content-Type", "application/json")
                conn.setRequestProperty("X-Scout-Token", currentToken())
                conn.outputStream.use { it.write(json.encodeToString(RelayBody.serializer(), RelayBody(to, box)).toByteArray()) }
                when (conn.responseCode) {
                    202 -> Relay.SENT
                    410 -> Relay.GONE
                    else -> Relay.FAILED
                }
            } finally {
                conn.disconnect()
            }
        }.getOrDefault(Relay.FAILED)
    }

    @Synchronized
    private fun currentToken(): String {
        if (day() != tokenDay) {
            token = UUID.randomUUID().toString()
            tokenDay = day()
        }
        return token
    }

    private fun day() = System.currentTimeMillis() / 86_400_000L
}

private const val MAX_RULES_BYTES = 256 * 1024
