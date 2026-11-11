package gg.top.minecraft.auth

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

private const val DEFAULT_PORT = 25565
private const val PUBLIC_IP = "203.0.113.7"

class ServerAddressTest {
    private val noHost = ServerAddress(null, DEFAULT_PORT)

    @Test
    fun configuredHostUsesDefaultPort() {
        assertEquals(ServerAddress("play.example.com", DEFAULT_PORT), resolveServerAddress("play.example.com", null, DEFAULT_PORT))
        assertEquals(ServerAddress("play.example.com", DEFAULT_PORT), resolveServerAddress("play.example.com", PUBLIC_IP, DEFAULT_PORT))
    }

    @Test
    fun configuredHostAndPort() {
        assertEquals(ServerAddress("play.example.com", 25570), resolveServerAddress("play.example.com:25570", null, DEFAULT_PORT))
    }

    @Test
    fun configuredBracketedIpv6AndPort() {
        assertEquals(ServerAddress("2001:db8::1", 25570), resolveServerAddress("[2001:db8::1]:25570", null, DEFAULT_PORT))
    }

    @Test
    fun configuredBracketedIpv6WithoutPortUsesDefaultPort() {
        assertEquals(ServerAddress("2001:db8::1", DEFAULT_PORT), resolveServerAddress("[2001:db8::1]", null, DEFAULT_PORT))
    }

    @Test
    fun configuredBareIpv6UsesDefaultPort() {
        assertEquals(ServerAddress("2001:db8::1", DEFAULT_PORT), resolveServerAddress("2001:db8::1", null, DEFAULT_PORT))
    }

    @Test
    fun configuredValueWithBadPortIsIgnored() {
        for (configured in listOf("play.example.com:0", "play.example.com:70000", "play.example.com:abc", "[2001:db8::1]:0")) {
            assertEquals(noHost, resolveServerAddress(configured, null, DEFAULT_PORT), configured)
            assertEquals(ServerAddress(PUBLIC_IP, DEFAULT_PORT), resolveServerAddress(configured, PUBLIC_IP, DEFAULT_PORT), configured)
        }
    }

    @Test
    fun publicServerIpIsUsed() {
        for (ip in listOf(PUBLIC_IP, "8.8.8.8", "100.128.0.1", "172.32.0.1", "2606:4700::1111")) {
            assertEquals(ServerAddress(ip, DEFAULT_PORT), resolveServerAddress(null, ip, DEFAULT_PORT), ip)
        }
    }

    @Test
    fun nonPublicServerIpIsIgnored() {
        val ips = listOf(
            "127.0.0.1", "10.0.0.5", "192.168.1.10", "172.16.0.1", "172.31.255.254", "169.254.1.1", "0.0.0.0",
            "100.64.0.1", "100.127.255.254", "224.0.0.1", "fc00::1", "fd12:3456::1", "fe80::1", "::1", "::", "ff02::1",
        )
        for (ip in ips) {
            assertEquals(noHost, resolveServerAddress(null, ip, DEFAULT_PORT), ip)
        }
    }

    @Test
    fun hostnameServerIpIsIgnored() {
        for (name in listOf("play.example.com", "localhost", "mc-1")) {
            assertEquals(noHost, resolveServerAddress(null, name, DEFAULT_PORT), name)
        }
    }

    @Test
    fun blankOrNullResolvesToNoHost() {
        for (blank in listOf(null, "", "   ")) {
            assertEquals(noHost, resolveServerAddress(blank, blank, DEFAULT_PORT), "'$blank'")
            assertEquals(ServerAddress(PUBLIC_IP, DEFAULT_PORT), resolveServerAddress(blank, PUBLIC_IP, DEFAULT_PORT), "'$blank'")
        }
    }
}
