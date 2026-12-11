package io.github.danielguillaumont.scout.kennel

import java.net.Proxy
import java.time.Duration
import java.time.Instant
import java.time.OffsetDateTime
import java.time.temporal.ChronoUnit
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.OkHttpClient
import okhttp3.Request

/**
 * How old a domain is, from RDAP (the modern WHOIS). Asks rdap.org, which sends us on to the
 * registry that runs the domain's ending. Answers are cached for a week.
 */
class Rdap(
    guard: NetGuard,
    private val base: String = "https://rdap.org/domain/",
    private val now: () -> Instant = Instant::now,
) {
    private val client = OkHttpClient.Builder()
        .dns(guard.dns)
        .proxy(Proxy.NO_PROXY)
        .connectTimeout(Duration.ofSeconds(3))
        .callTimeout(Duration.ofSeconds(4))
        .build()
    private val cache = TtlCache<String, Int>(maxEntries = 20_000, ttl = Duration.ofDays(7))
    private val json = Json { ignoreUnknownKeys = true }

    fun ageDays(domain: String): Int? {
        if (domain.isBlank() || '.' !in domain) return null
        cache[domain]?.let { return it }
        val request = Request.Builder().url(base + domain).header("Accept", "application/rdap+json").header("User-Agent", "ScoutLinkChecker/0.7").build()
        val body = client.newCall(request).execute().use { r ->
            if (!r.isSuccessful) return null
            (r.body ?: return null).source().let { src ->
                src.request(256_000)
                src.buffer.readUtf8()
            }
        }
        val registered = registrationDate(json.parseToJsonElement(body).jsonObject) ?: return null
        val days = ChronoUnit.DAYS.between(registered, now()).toInt().coerceAtLeast(0)
        cache[domain] = days
        return days
    }

    companion object {
        fun registrationDate(rdap: JsonObject): Instant? {
            val events = rdap["events"]?.jsonArray ?: return null
            val date = events.map { it.jsonObject }
                .firstOrNull { it["eventAction"]?.jsonPrimitive?.content == "registration" }
                ?.get("eventDate")?.jsonPrimitive?.content ?: return null
            return runCatching { OffsetDateTime.parse(date).toInstant() }.getOrNull()
        }
    }
}
