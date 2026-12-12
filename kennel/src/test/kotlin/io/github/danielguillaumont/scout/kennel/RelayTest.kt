package io.github.danielguillaumont.scout.kennel

import io.ktor.client.request.header
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.http.HttpStatusCode
import io.ktor.server.testing.testApplication
import java.util.Base64
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.jupiter.api.Test

class RelayTest {
    private val token = "fcm-token-" + "x".repeat(140)
    private val box = Base64.getEncoder().encodeToString(ByteArray(200) { it.toByte() })

    private class FakePusher(var result: PushResult = PushResult.SENT) : Pusher {
        val sent = mutableListOf<Pair<String, String>>()

        override fun push(token: String, box: String): PushResult {
            sent += token to box
            return result
        }
    }

    private fun kennelWith(p: Pusher?, inbox: Int = 6) = Kennel(
        inspector = Inspector(rdap = null),
        pusher = p,
        inboxLimiter = RateLimiter(perMinute = inbox, burst = inbox),
    )

    private fun body(to: String = token, b: String = box) = """{"to":"$to","box":"$b"}"""

    @Test
    fun `relays a sealed box as is`() = testApplication {
        val p = FakePusher()
        application { kennel(kennelWith(p)) }
        val res = client.post("/v1/relay") { setBody(body()) }
        assertEquals(HttpStatusCode.Accepted, res.status)
        assertEquals(listOf(token to box), p.sent)
    }

    @Test
    fun `off unless the server is set up for it`() = testApplication {
        application { kennel(kennelWith(null)) }
        assertEquals(HttpStatusCode.ServiceUnavailable, client.post("/v1/relay") { setBody(body()) }.status)
    }

    @Test
    fun `rejects junk before it reaches Firebase`() = testApplication {
        val p = FakePusher()
        application { kennel(kennelWith(p)) }
        val bad = listOf(
            "not json",
            body(to = "short"),
            body(to = "bad\"token" + "x".repeat(30)),
            body(b = "not base64!!"),
            body(b = Base64.getEncoder().encodeToString(ByteArray(10))),
            body(b = Base64.getEncoder().encodeToString(ByteArray(RelayRules.MAX_BOX + 1))),
        )
        for (b in bad) assertEquals(HttpStatusCode.BadRequest, client.post("/v1/relay") { setBody(b) }.status, b.take(40))
        assertTrue(p.sent.isEmpty())
    }

    @Test
    fun `one phone can't be flooded, even from many senders`() = testApplication {
        val p = FakePusher()
        application { kennel(kennelWith(p, inbox = 3)) }
        val codes = (1..5).map { i ->
            client.post("/v1/relay") {
                header("X-Scout-Token", "sender-$i")
                setBody(body())
            }.status
        }
        assertEquals(List(3) { HttpStatusCode.Accepted } + List(2) { HttpStatusCode.TooManyRequests }, codes)
        val other = client.post("/v1/relay") { setBody(body(to = "another-" + "y".repeat(40))) }
        assertEquals(HttpStatusCode.Accepted, other.status, "another phone has its own limit")
    }

    @Test
    fun `tells the app when a token is gone`() = testApplication {
        application { kennel(kennelWith(FakePusher(PushResult.GONE))) }
        assertEquals(HttpStatusCode.Gone, client.post("/v1/relay") { setBody(body()) }.status)
    }

    @Test
    fun `a Firebase failure is a clean error`() = testApplication {
        application { kennel(kennelWith(Pusher { _, _ -> error("boom") })) }
        assertEquals(HttpStatusCode.BadGateway, client.post("/v1/relay") { setBody(body()) }.status)
    }

    @Test
    fun `the FCM message is data only and well formed`() {
        val msg = Json.parseToJsonElement(FcmPusher.buildMessage(token, box)).jsonObject["message"]!!.jsonObject
        assertEquals(token, msg["token"]!!.jsonPrimitive.content)
        assertEquals(box, msg["data"]!!.jsonObject["box"]!!.jsonPrimitive.content)
        assertFalse("notification" in msg, "no visible notification text goes through Google")
        assertEquals("HIGH", msg["android"]!!.jsonObject["priority"]!!.jsonPrimitive.content)
    }
}
