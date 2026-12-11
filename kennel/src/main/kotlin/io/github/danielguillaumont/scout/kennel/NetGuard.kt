package io.github.danielguillaumont.scout.kennel

import java.net.Inet4Address
import java.net.Inet6Address
import java.net.InetAddress
import java.net.UnknownHostException
import okhttp3.Dns
import okhttp3.HttpUrl

/**
 * Keeps `kennel` from being turned against the network it runs in (SSRF).
 *
 * - Only http and https, only ports 80 and 443, no user:password@ in links.
 * - Every hostname is resolved here, and if ANY address it resolves to is not public the hop is
 *   refused (fail closed). OkHttp then connects only to the addresses this returned, so a second
 *   DNS answer can't swap in a private address (DNS rebinding).
 * - Checked again on every redirect hop.
 */
open class NetGuard(
    private val resolver: (String) -> List<InetAddress> = { InetAddress.getAllByName(it).toList() },
    private val allowedPorts: Set<Int> = setOf(80, 443),
) {
    /** Why this URL may not be fetched, or null if it may. Checked before DNS. */
    open fun refuse(url: HttpUrl): String? = when {
        url.scheme != "http" && url.scheme != "https" -> "Only web links can be checked."
        url.port !in allowedPorts -> "The link uses an unusual port (${url.port})."
        url.username.isNotEmpty() || url.password.isNotEmpty() -> "The link hides a user name before the website name."
        // An IP written straight into the link may never reach the DNS check, so judge it here.
        literal(url.host)?.let { !isPublic(it) } == true -> "The link points into a private network (${url.host})."
        else -> null
    }

    /** The address if [host] is an IP literal (no DNS lookup happens for these), else null. */
    private fun literal(host: String): InetAddress? {
        val looksLikeIp = ':' in host || Regex("""^[0-9.]+$""").matches(host)
        return if (looksLikeIp) runCatching { InetAddress.getByName(host) }.getOrNull() else null
    }

    /** The DNS OkHttp must use: it returns only addresses that passed [isPublic]. */
    val dns: Dns = object : Dns {
        override fun lookup(hostname: String): List<InetAddress> = this@NetGuard.lookup(hostname)
    }

    open fun lookup(host: String): List<InetAddress> {
        val addresses = try {
            resolver(host)
        } catch (e: UnknownHostException) {
            throw UnknownHostException("The website $host doesn't exist.")
        }
        if (addresses.isEmpty()) throw UnknownHostException("The website $host doesn't exist.")
        val bad = addresses.firstOrNull { !isPublic(it) }
        if (bad != null) throw BlockedAddressException(host, bad)
        return addresses
    }

    companion object {
        /** True only for ordinary public internet addresses. */
        fun isPublic(address: InetAddress): Boolean {
            if (address.isAnyLocalAddress || address.isLoopbackAddress || address.isLinkLocalAddress ||
                address.isSiteLocalAddress || address.isMulticastAddress
            ) {
                return false
            }
            return when (address) {
                is Inet4Address -> isPublicV4(address.address)
                is Inet6Address -> isPublicV6(address.address)
                else -> false
            }
        }

        private fun isPublicV4(b: ByteArray): Boolean {
            val a0 = b[0].toInt() and 0xff
            val a1 = b[1].toInt() and 0xff
            val a2 = b[2].toInt() and 0xff
            return when {
                a0 == 0 -> false // "this network"
                a0 == 10 -> false
                a0 == 100 && a1 in 64..127 -> false // carrier-grade NAT
                a0 == 127 -> false
                a0 == 169 && a1 == 254 -> false // link-local, cloud metadata (169.254.169.254)
                a0 == 172 && a1 in 16..31 -> false
                a0 == 192 && a1 == 0 && a2 == 0 -> false // IETF protocol assignments
                a0 == 192 && a1 == 0 && a2 == 2 -> false // documentation
                a0 == 192 && a1 == 88 && a2 == 99 -> false // 6to4 relay
                a0 == 192 && a1 == 168 -> false
                a0 == 198 && a1 in 18..19 -> false // benchmarking
                a0 == 198 && a1 == 51 && a2 == 100 -> false // documentation
                a0 == 203 && a1 == 0 && a2 == 113 -> false // documentation
                a0 >= 224 -> false // multicast, reserved, broadcast
                else -> true
            }
        }

        private fun isPublicV6(b: ByteArray): Boolean {
            val first = b[0].toInt() and 0xff
            val second = b[1].toInt() and 0xff
            // IPv4-mapped (::ffff:a.b.c.d) and IPv4-compatible (::a.b.c.d): judge the IPv4 part.
            if ((0 until 10).all { b[it].toInt() == 0 }) {
                val tail = b.copyOfRange(12, 16)
                val mapped = (b[10].toInt() and 0xff) == 0xff && (b[11].toInt() and 0xff) == 0xff
                val compatible = b[10].toInt() == 0 && b[11].toInt() == 0
                if (mapped || compatible) return isPublicV4(tail)
            }
            // NAT64 (64:ff9b::/96): judge the embedded IPv4 address.
            if (first == 0x00 && second == 0x64 && (b[2].toInt() and 0xff) == 0xff && (b[3].toInt() and 0xff) == 0x9b) {
                return isPublicV4(b.copyOfRange(12, 16))
            }
            return when {
                first and 0xfe == 0xfc -> false // unique local fc00::/7
                first == 0xfe && second and 0xc0 == 0x80 -> false // link-local fe80::/10
                first == 0xfe && second and 0xc0 == 0xc0 -> false // old site-local fec0::/10
                first == 0xff -> false // multicast
                first == 0x20 && second == 0x01 && b[2].toInt() == 0x0d && (b[3].toInt() and 0xff) == 0xb8 -> false // 2001:db8::/32
                first == 0x20 && second == 0x01 && b[2].toInt() == 0 && b[3].toInt() == 0 -> false // Teredo 2001::/32
                first == 0x20 && second == 0x02 -> false // 6to4 2002::/16 can wrap private IPv4
                first and 0xe0 != 0x20 -> false // only 2000::/3 is global unicast
                else -> true
            }
        }
    }
}

class BlockedAddressException(host: String, address: InetAddress) :
    UnknownHostException("$host points into a private network (${address.hostAddress}).")
