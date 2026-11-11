package gg.top.minecraft.auth

import java.net.Inet4Address
import java.net.InetAddress
import java.net.UnknownHostException

data class ServerAddress(val host: String?, val port: Int)

private val IPV4 = Regex("""\d{1,3}(\.\d{1,3}){3}""")

// Starts with a hex digit or ':' and contains ':', so InetAddress.getByName parses it as a literal or fails without DNS.
private val IPV6 = Regex("""[0-9A-Fa-f:]*:[0-9A-Fa-f:.]*""")

/**
 * Picks the address to publish on top.gg: the configured `host`, `host:port`, `[v6]:port` or bare IPv6 literal, else
 * [serverIp] when it is a public IP literal. Never touches the network.
 */
fun resolveServerAddress(configured: String?, serverIp: String?, defaultPort: Int): ServerAddress {
    configured?.trim()?.ifEmpty { null }?.let { parseConfigured(it, defaultPort) }?.let { return it }
    val ip = serverIp?.trim()
    if (ip != null && ipLiteral(ip)?.let(::isPublic) == true) return ServerAddress(ip, defaultPort)
    return ServerAddress(null, defaultPort)
}

private fun parseConfigured(value: String, defaultPort: Int): ServerAddress? {
    if (value.startsWith("[")) {
        val host = value.substring(1).substringBefore(']')
        val suffix = value.substring(host.length + 1)
        val port = if (suffix == "]") defaultPort else if (suffix.startsWith("]:")) port(suffix.substring(2)) else null
        return if (port != null && ipLiteral(host) != null) ServerAddress(host, port) else null
    }
    return when (value.count { it == ':' }) {
        0 -> ServerAddress(value, defaultPort)
        1 -> value.substringBefore(':').ifEmpty { null }?.let { host -> port(value.substringAfter(':'))?.let { ServerAddress(host, it) } }
        else -> if (ipLiteral(value) != null) ServerAddress(value, defaultPort) else null
    }
}

private fun port(text: String): Int? = text.toIntOrNull()?.takeIf { it in 1..65535 }

private fun ipLiteral(text: String): InetAddress? = when {
    IPV4.matches(text) -> text.split('.').map { it.toInt() }.takeIf { parts -> parts.all { it <= 255 } }
        ?.let { parts -> InetAddress.getByAddress(ByteArray(4) { parts[it].toByte() }) }
    IPV6.matches(text) -> try {
        InetAddress.getByName(text)
    } catch (e: UnknownHostException) {
        null
    }
    else -> null
}

private fun isPublic(address: InetAddress): Boolean {
    if (address.isLoopbackAddress || address.isAnyLocalAddress || address.isLinkLocalAddress ||
        address.isSiteLocalAddress || address.isMulticastAddress
    ) {
        return false
    }
    val bytes = address.address
    return if (address is Inet4Address) {
        // 100.64.0.0/10, carrier-grade NAT.
        !(bytes[0] == 100.toByte() && (bytes[1].toInt() and 0xC0) == 0x40)
    } else {
        // fc00::/7, unique local addresses.
        (bytes[0].toInt() and 0xFE) != 0xFC
    }
}
