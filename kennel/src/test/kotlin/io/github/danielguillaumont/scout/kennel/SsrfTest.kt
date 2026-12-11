package io.github.danielguillaumont.scout.kennel

import com.sun.net.httpserver.HttpExchange
import com.sun.net.httpserver.HttpServer
import java.net.InetAddress
import java.net.InetSocketAddress
import java.time.Duration
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrl
import org.junit.jupiter.api.AfterAll
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.ValueSource

/**
 * The attack tests from PLAN F7. A local server plays the scam site; it is the ONLY private
 * address the guard lets through (127.0.0.1 on its own port). Every redirect it hands out tries
 * to reach somewhere `kennel` must never go.
 */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class SsrfTest {
    private lateinit var server: HttpServer
    private var port = 0
    private val hits = mutableListOf<String>()

    /** Production rules, plus exactly one hole: the test server. */
    private inner class TestGuard : NetGuard() {
        override fun refuse(url: HttpUrl): String? = if (url.host == "127.0.0.1" && url.port == port) null else super.refuse(url)

        override fun lookup(host: String): List<InetAddress> = if (host == "127.0.0.1") listOf(InetAddress.getByName(host)) else super.lookup(host)
    }

    private lateinit var inspector: Inspector

    @BeforeAll
    fun start() {
        server = HttpServer.create(InetSocketAddress(InetAddress.getByName("127.0.0.1"), 0), 0)
        port = server.address.port
        fun redirect(path: String, to: String, code: Int = 302) = server.createContext(path) { ex ->
            hits += ex.requestURI.path
            ex.responseHeaders.add("Location", to)
            ex.sendResponseHeaders(code, -1)
            ex.close()
        }
        fun html(path: String, body: String) = server.createContext(path) { ex -> sendHtml(ex, body) }
        val self = "http://127.0.0.1:$port"
        redirect("/start", "/hop2")
        redirect("/hop2", "$self/final", 301)
        html("/final", "<html><head><title>Sign in</title></head><body><form><input type=password name=p></form></body></html>")
        html("/meta", "<html><head><meta http-equiv=\"refresh\" content=\"0; url=/final\"></head></html>")
        html("/card", "<title>Pay</title><input autocomplete=cc-number><input name=cvv>")
        html("/js", "<title>Wait</title><script>window.location.href='https://example.top/x'</script>")
        redirect("/loop", "/loop")
        redirect("/to-metadata", "http://169.254.169.254/latest/meta-data/")
        redirect("/to-private", "http://10.0.0.1/admin")
        redirect("/to-loopback", "http://127.0.0.1/")
        redirect("/to-loopback-other-port", "http://127.0.0.1:22/")
        redirect("/to-v6-loopback", "http://[::1]/")
        redirect("/to-v4-mapped", "http://[::ffff:7f00:1]/")
        redirect("/to-zero", "http://0.0.0.0/")
        redirect("/to-decimal", "http://2130706433/")
        redirect("/to-localhost", "http://localhost/")
        redirect("/to-file", "file:///etc/passwd")
        redirect("/to-gopher", "gopher://127.0.0.1:$port/")
        redirect("/to-userinfo", "http://user:pass@example.com/")
        redirect("/to-port", "http://example.com:8080/")
        server.createContext("/big") { ex ->
            ex.responseHeaders.add("Content-Type", "text/html")
            ex.sendResponseHeaders(200, 0)
            ex.responseBody.use { out ->
                out.write("<html><head><title>Big</title></head><body>".toByteArray())
                val chunk = ByteArray(64 * 1024) { 'a'.code.toByte() }
                runCatching { repeat(80) { out.write(chunk) } } // 5 MB; we hang up after 1 MB
                runCatching { out.write("<input type=password></body></html>".toByteArray()) }
            }
        }
        server.createContext("/slow") { ex ->
            Thread.sleep(3_000)
            sendHtml(ex, "<title>Late</title>")
        }
        server.executor = java.util.concurrent.Executors.newFixedThreadPool(8)
        server.start()
        inspector = Inspector(guard = TestGuard(), rdap = null, hopTimeout = Duration.ofSeconds(1))
    }

    @AfterAll
    fun stop() = server.stop(0)

    private fun sendHtml(ex: HttpExchange, body: String) {
        val bytes = body.toByteArray()
        ex.responseHeaders.add("Content-Type", "text/html; charset=utf-8")
        ex.sendResponseHeaders(200, bytes.size.toLong())
        ex.responseBody.use { it.write(bytes) }
    }

    private fun url(path: String) = "http://127.0.0.1:$port$path"

    @Test
    fun `follows a redirect chain and reads the final page`() {
        val r = inspector.inspect(url("/start"))
        assertNull(r.blocked, "$r")
        assertNull(r.error, "$r")
        assertEquals(listOf(302, 301, 200), r.hops.map { it.status })
        assertEquals(listOf("http", "http", null), r.hops.map { it.via })
        assertEquals(url("/final"), r.finalUrl)
        assertEquals("Sign in", r.page?.title)
        assertEquals(true, r.page?.asksPassword)
    }

    @Test
    fun `follows a meta refresh without running anything`() {
        val r = inspector.inspect(url("/meta"))
        assertEquals(listOf("meta", null), r.hops.map { it.via })
        assertEquals(url("/final"), r.finalUrl)
    }

    @Test
    fun `spots card fields and script redirects`() {
        assertEquals(true, inspector.inspect(url("/card")).page?.asksCard)
        val js = inspector.inspect(url("/js")).page
        assertEquals(true, js?.scriptRedirect)
        assertEquals(false, js?.asksPassword)
    }

    @ParameterizedTest
    @ValueSource(
        strings = [
            "/to-metadata", "/to-private", "/to-loopback", "/to-loopback-other-port", "/to-v6-loopback", "/to-v4-mapped",
            "/to-zero", "/to-localhost", "/to-file", "/to-gopher", "/to-userinfo", "/to-port",
        ],
    )
    fun `refuses every hop into a private network or odd scheme`(path: String) {
        val r = inspector.inspect(url(path))
        assertNotNull(r.blocked, "expected $path to be blocked, got $r")
        assertNull(r.page)
        // Only the test server's own redirect was ever fetched.
        assertTrue(r.hops.size <= 1)
    }

    @Test
    fun `a decimal IP that means 127_0_0_1 never gets through`() {
        val r = inspector.inspect(url("/to-decimal"))
        assertTrue(r.blocked != null || r.error != null, "got $r")
        assertNull(r.page)
    }

    @Test
    fun `stops after ten hops`() {
        val r = inspector.inspect(url("/loop"))
        assertEquals(10, r.hops.size)
        assertTrue(r.error!!.contains("more than 10"))
    }

    @Test
    fun `reads at most 1 MB of a page`() {
        val start = System.nanoTime()
        val r = inspector.inspect(url("/big"))
        assertEquals("Big", r.page?.title)
        assertEquals(false, r.page?.asksPassword, "the password field sits after the first megabyte")
        assertTrue(Duration.ofNanos(System.nanoTime() - start) < Duration.ofSeconds(3))
    }

    @Test
    fun `gives up on a slow site`() {
        val r = inspector.inspect(url("/slow"))
        assertTrue(r.error!!.contains("too long"), "got ${r.error}")
    }

    @Test
    fun `starting links get the same checks as redirects`() {
        for (u in listOf("http://169.254.169.254/", "http://[::1]/", "http://10.1.2.3/", "ftp://example.com/", "https://example.com:8443/")) {
            val r = Inspector(rdap = null).inspect(u)
            assertTrue(r.blocked != null || r.error != null, "$u: $r")
            assertTrue(r.hops.isEmpty(), "$u was fetched")
        }
    }

    @Test
    fun `DNS rebinding is refused if any answer is private`() {
        val guard = NetGuard(resolver = { listOf(InetAddress.getByName("93.184.216.34"), InetAddress.getByName("10.0.0.5")) })
        assertFailsWith<BlockedAddressException> { guard.lookup("rebind.example") }
        val ok = NetGuard(resolver = { listOf(InetAddress.getByName("93.184.216.34")) })
        assertEquals(1, ok.lookup("example.com").size)
    }

    @Test
    fun `address rules`() {
        val private = listOf(
            "0.0.0.0", "10.0.0.1", "100.64.0.1", "100.127.255.254", "127.0.0.1", "127.255.255.255", "169.254.169.254",
            "172.16.0.1", "172.31.255.255", "192.0.0.1", "192.0.2.1", "192.168.1.1", "198.18.0.1", "198.51.100.1",
            "203.0.113.1", "224.0.0.1", "255.255.255.255", "::", "::1", "::ffff:10.0.0.1", "::ffff:127.0.0.1",
            "64:ff9b::a00:1", "fc00::1", "fd12:3456::1", "fe80::1", "fec0::1", "ff02::1", "2001:db8::1", "2001::1", "2002:a00:1::1",
        )
        for (a in private) assertFalse(NetGuard.isPublic(InetAddress.getByName(a)), "$a should be private")
        val public = listOf("8.8.8.8", "1.1.1.1", "93.184.216.34", "100.63.255.255", "172.32.0.1", "64:ff9b::808:808", "2606:4700:4700::1111")
        for (a in public) assertTrue(NetGuard.isPublic(InetAddress.getByName(a)), "$a should be public")
    }

    @Test
    fun `the guard refuses odd links before any lookup`() {
        val g = NetGuard()
        assertNotNull(g.refuse("http://example.com:8080/".toHttpUrl()))
        assertNotNull(g.refuse("http://a:b@example.com/".toHttpUrl()))
        assertNotNull(g.refuse("http://[::ffff:a9fe:a9fe]/".toHttpUrl()))
        assertNull(g.refuse("https://example.com/".toHttpUrl()))
    }
}
