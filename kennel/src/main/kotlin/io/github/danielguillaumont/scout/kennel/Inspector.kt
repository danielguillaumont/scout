package io.github.danielguillaumont.scout.kennel

import io.github.danielguillaumont.scout.engine.Hop
import io.github.danielguillaumont.scout.engine.PageSignals
import io.github.danielguillaumont.scout.engine.ServerReport
import io.github.danielguillaumont.scout.engine.links.PublicSuffixes
import java.io.IOException
import java.net.Proxy
import java.net.SocketTimeoutException
import java.security.cert.X509Certificate
import java.time.Duration
import java.time.Instant
import java.time.temporal.ChronoUnit
import javax.net.ssl.SSLException
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import org.jsoup.Jsoup

/**
 * Follows one link the way a phone would, but from the server and without running JavaScript.
 * Every hop goes through [NetGuard]. Bodies are read only for the final page, and only the first
 * [maxBytes] of it.
 */
class Inspector(
    private val guard: NetGuard = NetGuard(),
    private val rdap: Rdap? = Rdap(guard),
    private val maxHops: Int = 10,
    private val maxBytes: Long = 1_000_000,
    hopTimeout: Duration = Duration.ofSeconds(5),
    private val now: () -> Instant = Instant::now,
) {
    private val client = OkHttpClient.Builder()
        .dns(guard.dns)
        .proxy(Proxy.NO_PROXY)
        .followRedirects(false)
        .followSslRedirects(false)
        .retryOnConnectionFailure(false)
        .connectTimeout(hopTimeout)
        .readTimeout(hopTimeout)
        .callTimeout(hopTimeout)
        .build()

    fun inspect(raw: String): ServerReport {
        val start = normalize(raw) ?: return ServerReport(url = raw, error = "That doesn't look like a web link.")
        val hops = mutableListOf<Hop>()
        var current: HttpUrl = start
        var page: PageSignals? = null

        while (true) {
            guard.refuse(current)?.let { return ServerReport(raw, current.toString(), hops, blocked = it) }
            if (hops.size >= maxHops) {
                return ServerReport(raw, current.toString(), hops, error = "The link bounced more than $maxHops times, so Scout stopped following it.")
            }
            val response = try {
                client.newCall(request(current)).execute()
            } catch (e: BlockedAddressException) {
                return ServerReport(raw, current.toString(), hops, blocked = e.message)
            } catch (e: IOException) {
                return ServerReport(raw, current.toString(), hops, error = plainError(e, current))
            }
            val outcome = runCatching { response.use { r -> step(r, current) } }
            val (hop, next) = outcome.getOrElse { e ->
                if (e is BlockedHopException) return ServerReport(raw, current.toString(), hops, blocked = e.message)
                return ServerReport(raw, current.toString(), hops, error = plainError(e as? IOException ?: IOException(e), current))
            }
            hops += hop.first
            if (next == null) {
                page = hop.second
                val age = rdap?.let { runCatching { it.ageDays(PublicSuffixes.registrableDomain(current.host)) }.getOrNull() }
                return ServerReport(raw, current.toString(), hops, domainAgeDays = age, page = page)
            }
            current = next
        }
    }

    /** Records one hop: the hop itself, the final page's signals if this is the last stop, and the next URL. */
    private fun step(r: Response, current: HttpUrl): Pair<Pair<Hop, PageSignals?>, HttpUrl?> {
        val cert = r.handshake?.peerCertificates?.firstOrNull() as? X509Certificate
        val next = nextHop(r, current)
        val hop = Hop(
            url = current.toString(),
            status = r.code,
            via = next?.second,
            tlsIssuer = cert?.issuerX500Principal?.name?.let(::issuerName),
            certAgeDays = cert?.notBefore?.toInstant()?.let { ChronoUnit.DAYS.between(it, now()).toInt() },
        )
        val page = if (next == null && r.isSuccessful && isHtml(r)) pageSignals(r) else null
        return (hop to page) to next?.first
    }

    /** The next stop and how we got there, or null if this is the last one. */
    private fun nextHop(r: Response, base: HttpUrl): Pair<HttpUrl, String>? {
        if (r.isRedirect) {
            val location = r.header("Location") ?: return null
            val next = base.resolve(location) ?: throw BlockedHopException("The link tries to open something that isn't a website.")
            return next to "http"
        }
        if (r.isSuccessful && isHtml(r)) {
            // A meta refresh is a redirect without JavaScript; phishing kits use it a lot.
            val head = Jsoup.parse(r.peekBody(16_384).string(), base.toString())
            val content = head.select("meta[http-equiv~=(?i)refresh]").firstOrNull()?.attr("content") ?: return null
            val target = Regex("""^\s*\d+\s*[;,]\s*url\s*=\s*['"]?([^'"]+)""", RegexOption.IGNORE_CASE).find(content)?.groupValues?.get(1)
            if (target != null) return base.resolve(target.trim())?.let { it to "meta" }
        }
        return null
    }

    private fun pageSignals(r: Response): PageSignals {
        val bytes = r.body!!.source().let { src ->
            src.request(maxBytes)
            src.buffer.let { buf -> buf.readByteArray(minOf(buf.size, maxBytes)) }
        }
        val doc = Jsoup.parse(String(bytes, Charsets.UTF_8), r.request.url.toString())
        val inputs = doc.select("input")
        val password = inputs.any { it.attr("type").equals("password", true) || it.attr("autocomplete").contains("password", true) }
        val card = inputs.any { i ->
            val hints = listOf(i.attr("autocomplete"), i.attr("name"), i.attr("id"), i.attr("placeholder")).joinToString(" ").lowercase()
            "cc-number" in hints || "cardnumber" in hints || "card-number" in hints || "card_number" in hints ||
                "cc-csc" in hints || "cvv" in hints || "cvc" in hints
        }
        val scripts = doc.select("script").joinToString("\n") { it.data() }
        val scriptRedirect = Regex("""(window\.|document\.|top\.)?location(\.href)?\s*=|location\.(replace|assign)\s*\(""").containsMatchIn(scripts)
        return PageSignals(
            title = doc.title().trim().take(120).ifEmpty { null },
            asksPassword = password,
            asksCard = card,
            scriptRedirect = scriptRedirect,
        )
    }

    private fun request(url: HttpUrl) = Request.Builder()
        .url(url)
        .header("User-Agent", USER_AGENT)
        .header("Accept", "text/html,application/xhtml+xml;q=0.9,*/*;q=0.5")
        .header("Accept-Language", "en-CA,en;q=0.9")
        .get()
        .build()

    private fun isHtml(r: Response) = r.header("Content-Type")?.contains("html", ignoreCase = true) == true

    private fun plainError(e: IOException, url: HttpUrl): String = when {
        e is SocketTimeoutException || e.message?.contains("timeout", true) == true -> "${url.host} took too long to answer."
        e is SSLException -> "${url.host} has a broken or fake security certificate."
        e.message?.contains("doesn't exist") == true -> e.message!!
        else -> "Scout couldn't reach ${url.host}."
    }

    companion object {
        /** A plain phone browser, so scam sites show the server what they show a victim. */
        const val USER_AGENT = "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0 Mobile Safari/537.36"

        fun normalize(raw: String): HttpUrl? {
            val trimmed = raw.trim()
            if (trimmed.length > 2048) return null
            val withScheme = if ("://" in trimmed) trimmed else "https://$trimmed"
            return withScheme.toHttpUrlOrNull()
        }

        private fun issuerName(dn: String): String =
            Regex("""(?:^|,)\s*O=("[^"]+"|[^,]+)""").find(dn)?.groupValues?.get(1)?.trim('"')
                ?: Regex("""(?:^|,)\s*CN=([^,]+)""").find(dn)?.groupValues?.get(1)
                ?: dn
    }
}

class BlockedHopException(message: String) : IOException(message)
