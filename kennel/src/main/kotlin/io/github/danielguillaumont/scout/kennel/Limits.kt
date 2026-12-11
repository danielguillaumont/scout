package io.github.danielguillaumont.scout.kennel

import java.security.MessageDigest
import java.security.SecureRandom
import java.time.Duration
import java.time.Instant

/** A small, thread-safe cache that forgets entries after [ttl] and drops the oldest past [maxEntries]. */
class TtlCache<K : Any, V : Any>(
    private val maxEntries: Int,
    private val ttl: Duration,
    private val now: () -> Instant = Instant::now,
) {
    private data class Entry<V>(val value: V, val at: Instant)

    private val map = object : LinkedHashMap<K, Entry<V>>(64, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<K, Entry<V>>) = size > maxEntries
    }

    @Synchronized
    operator fun get(key: K): V? {
        val e = map[key] ?: return null
        if (Duration.between(e.at, now()) > ttl) {
            map.remove(key)
            return null
        }
        return e.value
    }

    @Synchronized
    operator fun set(key: K, value: V) {
        map[key] = Entry(value, now())
    }

    @get:Synchronized
    val size: Int get() = map.size
}

/**
 * Token buckets per caller. The caller is the app's anonymous rotating token if it sent one,
 * otherwise the client address. Nothing here is stored beyond memory.
 */
class RateLimiter(
    private val perMinute: Int = 30,
    private val burst: Int = 10,
    private val now: () -> Instant = Instant::now,
) {
    private data class Bucket(var tokens: Double, var at: Instant)

    private val buckets = object : LinkedHashMap<String, Bucket>(64, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, Bucket>) = size > 50_000
    }

    @Synchronized
    fun allow(caller: String): Boolean {
        val t = now()
        val b = buckets.getOrPut(caller) { Bucket(burst.toDouble(), t) }
        val refill = Duration.between(b.at, t).toMillis() / 60_000.0 * perMinute
        b.tokens = minOf(burst.toDouble(), b.tokens + refill)
        b.at = t
        if (b.tokens < 1.0) return false
        b.tokens -= 1.0
        return true
    }
}

/** Logs never hold a URL: only a salted hash, so repeats can be counted but not read. */
class UrlHasher(salt: String? = null) {
    private val salt: ByteArray = salt?.toByteArray() ?: ByteArray(16).also { SecureRandom().nextBytes(it) }

    fun hash(url: String): String {
        val md = MessageDigest.getInstance("SHA-256")
        md.update(salt)
        return md.digest(url.toByteArray()).take(6).joinToString("") { "%02x".format(it) }
    }
}
