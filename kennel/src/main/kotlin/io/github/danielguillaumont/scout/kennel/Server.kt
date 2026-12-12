package io.github.danielguillaumont.scout.kennel

import io.github.danielguillaumont.scout.engine.ServerReport
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.serialization.kotlinx.json.json
import io.ktor.server.application.Application
import io.ktor.server.application.install
import io.ktor.server.plugins.contentnegotiation.ContentNegotiation
import io.ktor.server.plugins.origin
import io.ktor.server.plugins.statuspages.StatusPages
import io.ktor.server.request.receiveChannel
import io.ktor.server.response.header
import io.ktor.server.response.respond
import io.ktor.server.response.respondBytes
import io.ktor.server.response.respondText
import io.ktor.server.routing.get
import io.ktor.server.routing.post
import io.ktor.server.routing.routing
import io.ktor.utils.io.readRemaining
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import kotlinx.io.readByteArray
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import org.slf4j.LoggerFactory

@Serializable
data class InspectRequest(val url: String)

@Serializable
data class Problem(val error: String)

/** Everything the routes need, so tests can swap in a local-only guard or a fake clock. */
class Kennel(
    val inspector: Inspector = Inspector(),
    val limiter: RateLimiter = RateLimiter(),
    val cache: TtlCache<String, ServerReport> = TtlCache(maxEntries = 50_000, ttl = java.time.Duration.ofHours(24)),
    val hasher: UrlHasher = UrlHasher(System.getenv("KENNEL_LOG_SALT")),
    maxConcurrent: Int = 16,
    /** Null when family alerts aren't set up on this server (FCM_PROJECT unset). */
    val pusher: Pusher? = System.getenv("FCM_PROJECT")?.takeIf { it.isNotBlank() }?.let { FcmPusher(it) },
    /** Per sender: a phone sends one box per guardian per alert. */
    val relayLimiter: RateLimiter = RateLimiter(perMinute = 10, burst = 10),
    /** Per recipient, so nobody's phone can be flooded. */
    val inboxLimiter: RateLimiter = RateLimiter(perMinute = 6, burst = 6),
    /** The signed rule pack (F12), added to the image by the deploy. Null if it wasn't signed. */
    val rules: ByteArray? = Kennel::class.java.getResourceAsStream("/rules.signed.json")?.use { it.readBytes() },
) {
    val slots = Semaphore(maxConcurrent)
}

private const val MAX_BODY = 4096
private val log = LoggerFactory.getLogger("kennel")
private val json = Json { ignoreUnknownKeys = true }

fun Application.kennel(k: Kennel = Kennel()) {
    install(ContentNegotiation) { json(Json { encodeDefaults = false }) }
    install(StatusPages) {
        exception<Throwable> { call, cause ->
            log.warn("unhandled {}", cause.javaClass.simpleName)
            call.respond(HttpStatusCode.InternalServerError, Problem("Something went wrong."))
        }
    }
    routing {
        get("/health") { call.respondText("ok") }

        // Rule pack: the same signed file for everyone, so nothing here identifies anyone.
        get("/v1/rules") {
            val body = k.rules ?: return@get call.respond(HttpStatusCode.NotFound, Problem("No rule pack here."))
            call.response.header(HttpHeaders.CacheControl, "public, max-age=3600")
            call.respondBytes(body, ContentType.Application.Json)
        }

        post("/v1/inspect") {
            val caller = call.request.headers["X-Scout-Token"]?.take(64) ?: call.request.origin.remoteAddress
            if (!k.limiter.allow(caller)) {
                call.respond(HttpStatusCode.TooManyRequests, Problem("Slow down a little."))
                return@post
            }
            val declared = call.request.headers["Content-Length"]?.toLongOrNull()
            if (declared != null && declared > MAX_BODY) {
                call.respond(HttpStatusCode.PayloadTooLarge, Problem("Too big."))
                return@post
            }
            val bytes = call.receiveChannel().readRemaining(MAX_BODY + 1L).readByteArray()
            if (bytes.size > MAX_BODY) {
                call.respond(HttpStatusCode.PayloadTooLarge, Problem("Too big."))
                return@post
            }
            val url = runCatching { json.decodeFromString<InspectRequest>(bytes.decodeToString()).url }.getOrNull()
            if (url.isNullOrBlank() || url.length > 2048) {
                call.respond(HttpStatusCode.BadRequest, Problem("Send {\"url\": \"...\"}."))
                return@post
            }

            val key = Inspector.normalize(url)?.toString() ?: url
            val cached = k.cache[key]
            val report = cached ?: k.slots.withPermit { withContext(Dispatchers.IO) { k.inspector.inspect(url) } }
                .also { if (cached == null && it.error == null) k.cache[key] = it } // a timeout may pass; don't keep it
            // Never the URL itself: a salted hash, the outcome and the number of hops.
            log.info(
                "inspect {} hops={} cached={} outcome={}",
                k.hasher.hash(key),
                report.hops.size,
                cached != null,
                when {
                    report.blocked != null -> "blocked"
                    report.error != null -> "error"
                    else -> "ok"
                },
            )
            call.respond(report.copy(url = url))
        }

        post("/v1/relay") {
            val pusher = k.pusher
            if (pusher == null) {
                call.respond(HttpStatusCode.ServiceUnavailable, Problem("Family alerts aren't set up on this server."))
                return@post
            }
            val caller = call.request.headers["X-Scout-Token"]?.take(64) ?: call.request.origin.remoteAddress
            if (!k.relayLimiter.allow(caller)) {
                call.respond(HttpStatusCode.TooManyRequests, Problem("Slow down a little."))
                return@post
            }
            val declared = call.request.headers["Content-Length"]?.toLongOrNull()
            if (declared != null && declared > MAX_BODY + 1024) {
                call.respond(HttpStatusCode.PayloadTooLarge, Problem("Too big."))
                return@post
            }
            val bytes = call.receiveChannel().readRemaining(MAX_BODY + 1025L).readByteArray()
            val req = runCatching { json.decodeFromString<RelayRequest>(bytes.decodeToString()) }.getOrNull()
            if (bytes.size > MAX_BODY + 1024 || req == null || !RelayRules.valid(req)) {
                call.respond(HttpStatusCode.BadRequest, Problem("Send {\"to\": \"...\", \"box\": \"...\"}."))
                return@post
            }
            if (!k.inboxLimiter.allow("to:" + k.hasher.hash(req.to))) {
                call.respond(HttpStatusCode.TooManyRequests, Problem("Slow down a little."))
                return@post
            }
            val result =
                k.slots.withPermit {
                    withContext(Dispatchers.IO) { runCatching { pusher.push(req.to, req.box) }.getOrDefault(PushResult.FAILED) }
                }
            // Never the token or the box: only the outcome.
            log.info("relay outcome={}", result.name.lowercase())
            when (result) {
                PushResult.SENT -> call.respond(HttpStatusCode.Accepted, mapOf("sent" to true))
                PushResult.GONE -> call.respond(HttpStatusCode.Gone, Problem("That phone isn't reachable any more."))
                PushResult.FAILED -> call.respond(HttpStatusCode.BadGateway, Problem("Couldn't send it. Try again later."))
            }
        }
    }
}
