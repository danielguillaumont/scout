package io.github.danielguillaumont.scout.net

import java.net.InetAddress
import java.net.ServerSocket
import java.util.Collections
import kotlin.concurrent.thread
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/** Talks to a tiny stand-in for kennel (Android unit tests have no JDK HTTP server). */
class KennelClientTest {
    private lateinit var socket: ServerSocket
    private val bodies = Collections.synchronizedList(mutableListOf<String>())
    private val tokens = Collections.synchronizedList(mutableListOf<String?>())
    private val port get() = socket.localPort

    @Before
    fun start() {
        socket = ServerSocket(0, 10, InetAddress.getByName("127.0.0.1"))
        thread(isDaemon = true) {
            while (!socket.isClosed) {
                val conn = runCatching { socket.accept() }.getOrNull() ?: break
                conn.use { c ->
                    val input = c.getInputStream().bufferedReader()
                    val requestLine = input.readLine() ?: return@use
                    var length = 0
                    var token: String? = null
                    while (true) {
                        val line = input.readLine() ?: break
                        if (line.isEmpty()) break
                        val (name, value) = line.split(":", limit = 2).let { it[0].trim().lowercase() to it.getOrElse(1) { "" }.trim() }
                        if (name == "content-length") length = value.toInt()
                        if (name == "x-scout-token") token = value
                    }
                    val body = CharArray(length).also { input.read(it) }.concatToString()
                    val out = c.getOutputStream()
                    if (requestLine.contains("/down")) {
                        out.write("HTTP/1.1 503 Unavailable\r\nContent-Length: 0\r\nConnection: close\r\n\r\n".toByteArray())
                    } else {
                        bodies += body
                        tokens += token
                        val json = """{"url":"ignored","finalUrl":"https://real.example/","hops":[{"url":"https://bit.ly/x","status":301,"via":"http"}],"domainAgeDays":3,"extra":1}"""
                        out.write("HTTP/1.1 200 OK\r\nContent-Type: application/json\r\nContent-Length: ${json.length}\r\nConnection: close\r\n\r\n$json".toByteArray())
                    }
                    out.flush()
                }
            }
        }
    }

    @After
    fun stop() = socket.close()

    @Test
    fun sendsOnlyTheLinkAndReadsTheReport() = runBlocking {
        val client = KennelClient("http://127.0.0.1:$port")
        val report = client.inspect("https://bit.ly/x")!!
        assertEquals("https://bit.ly/x", report.url)
        assertEquals("https://real.example/", report.finalUrl)
        assertEquals(3, report.domainAgeDays)
        assertEquals("""{"url":"https://bit.ly/x"}""", bodies.single())
        client.inspect("https://bit.ly/y")
        assertEquals("the token stays the same within a day", tokens[0], tokens[1])
        assertTrue(tokens[0]!!.length >= 32)
    }

    @Test
    fun failuresGiveNothing() = runBlocking {
        assertFalse(KennelClient("").enabled)
        assertNull(KennelClient("").inspect("https://bit.ly/x"))
        assertNull(KennelClient("http://127.0.0.1:$port/down").inspect("https://bit.ly/x"))
        assertNull(KennelClient("http://127.0.0.1:1").inspect("https://bit.ly/x"))
    }
}
