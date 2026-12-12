package io.github.danielguillaumont.scout.kennel

import io.github.danielguillaumont.scout.engine.ServerReport
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.HttpStatusCode
import io.ktor.http.contentType
import io.ktor.server.testing.testApplication
import java.time.Duration
import java.time.Instant
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.jupiter.api.Test

class ServerTest {
    private val json = Json { ignoreUnknownKeys = true }

    private fun newKennel(burst: Int = 10) = Kennel(inspector = Inspector(rdap = null), limiter = RateLimiter(perMinute = 30, burst = burst))

    @Test
    fun `health and a blocked link`() = testApplication {
        application { kennel(newKennel()) }
        assertEquals("ok", client.get("/health").bodyAsText())
        val r = client.post("/v1/inspect") {
            contentType(ContentType.Application.Json)
            setBody("""{"url":"http://169.254.169.254/latest/meta-data/"}""")
        }
        assertEquals(HttpStatusCode.OK, r.status)
        val report = json.decodeFromString<ServerReport>(r.bodyAsText())
        assertNotNull(report.blocked)
        assertEquals("http://169.254.169.254/latest/meta-data/", report.url)
    }

    @Test
    fun `rule pack is served when the deploy signed one`() = testApplication {
        val signed = """{"payload":"e30=","signature":"AA=="}"""
        application { kennel(Kennel(inspector = Inspector(rdap = null), rules = signed.toByteArray())) }
        val r = client.get("/v1/rules")
        assertEquals(HttpStatusCode.OK, r.status)
        assertEquals(signed, r.bodyAsText())
    }

    @Test
    fun `no rule pack means 404`() = testApplication {
        application { kennel(Kennel(inspector = Inspector(rdap = null), rules = null)) }
        assertEquals(HttpStatusCode.NotFound, client.get("/v1/rules").status)
    }

    @Test
    fun `bad requests`() = testApplication {
        application { kennel(newKennel()) }
        val bad = client.post("/v1/inspect") { setBody("not json") }
        assertEquals(HttpStatusCode.BadRequest, bad.status)
        val empty = client.post("/v1/inspect") { setBody("""{"url":""}""") }
        assertEquals(HttpStatusCode.BadRequest, empty.status)
        val huge = client.post("/v1/inspect") { setBody("""{"url":"https://example.com/${"a".repeat(5000)}"}""") }
        assertEquals(HttpStatusCode.PayloadTooLarge, huge.status)
        val error = json.parseToJsonElement(bad.bodyAsText()).jsonObject["error"]?.jsonPrimitive?.content
        assertNotNull(error)
    }

    @Test
    fun `rate limits per token`() = testApplication {
        application { kennel(newKennel(burst = 2)) }
        suspend fun ask(token: String) = client.post("/v1/inspect") {
            header("X-Scout-Token", token)
            setBody("""{"url":"http://10.0.0.1/"}""")
        }.status
        assertEquals(HttpStatusCode.OK, ask("a"))
        assertEquals(HttpStatusCode.OK, ask("a"))
        assertEquals(HttpStatusCode.TooManyRequests, ask("a"))
        assertEquals(HttpStatusCode.OK, ask("b"), "another token has its own bucket")
    }

    @Test
    fun `cache forgets after its time is up`() {
        var t = Instant.parse("2026-12-11T00:00:00Z")
        val c = TtlCache<String, Int>(maxEntries = 2, ttl = Duration.ofHours(24), now = { t })
        c["a"] = 1
        assertEquals(1, c["a"])
        t = t.plus(Duration.ofHours(25))
        assertNull(c["a"])
        c["a"] = 1
        c["b"] = 2
        c["c"] = 3
        assertEquals(2, c.size)
    }

    @Test
    fun `log hashes never contain the url`() {
        val h = UrlHasher("salt")
        val hash = h.hash("https://secret.example/reset?token=abc")
        assertEquals(12, hash.length)
        assertTrue("secret" !in hash)
        assertEquals(hash, h.hash("https://secret.example/reset?token=abc"))
        assertTrue(hash != UrlHasher("other").hash("https://secret.example/reset?token=abc"))
    }

    @Test
    fun `RDAP registration date`() {
        val body = """{"objectClassName":"domain","events":[{"eventAction":"last changed","eventDate":"2026-12-01T00:00:00Z"},
            {"eventAction":"registration","eventDate":"2026-11-27T10:00:00Z"}]}"""
        val date = Rdap.registrationDate(json.parseToJsonElement(body).jsonObject)
        assertEquals(Instant.parse("2026-11-27T10:00:00Z"), date)
        assertNull(Rdap.registrationDate(json.parseToJsonElement("{}").jsonObject))
    }
}
