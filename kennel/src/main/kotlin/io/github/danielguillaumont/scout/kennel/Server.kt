package io.github.danielguillaumont.scout.kennel

import io.github.danielguillaumont.scout.engine.ServerReport
import io.ktor.http.HttpStatusCode
import io.ktor.serialization.kotlinx.json.json
import io.ktor.server.application.Application
import io.ktor.server.application.install
import io.ktor.server.plugins.contentnegotiation.ContentNegotiation
import io.ktor.server.plugins.origin
import io.ktor.server.plugins.statuspages.StatusPages
import io.ktor.server.request.receiveChannel
import io.ktor.server.response.respond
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
    }
}
