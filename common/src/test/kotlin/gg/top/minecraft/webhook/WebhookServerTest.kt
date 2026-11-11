package gg.top.minecraft.webhook

import gg.top.minecraft.RecordingLogger
import gg.top.minecraft.api.TopggVote
import gg.top.minecraft.config.WebhookConfig
import gg.top.minecraft.signWebhook
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Assumptions.assumeTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.net.InetAddress
import java.net.Socket
import java.net.SocketTimeoutException
import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger

private const val SECRET = "whsec_test_secret"
private const val SIGNATURE_HEADER = "x-topgg-signature"
private const val MAX_BODY = 64 * 1024

private val VOTE = """
    {"type":"vote.create","data":{"id":"808499215864008704","weight":1,
      "created_at":"2026-11-09T12:00:00+00:00","expires_at":"2026-11-10T00:00:00+00:00",
      "project":{"id":"803190510032756736","type":"game_server","platform":"minecraft","platform_id":"0f8fad5b-d9cb-469f-a165-70867728950e"},
      "user":{"id":"1234567890123456789","platform_id":"069a79f4-44e9-4726-a5be-fca90e38aaf5","name":"Notch"},
      "query":{}}}
""".trimIndent().toByteArray(Charsets.UTF_8)

class WebhookServerTest {
    private val logger = RecordingLogger()
    private val votes = LinkedBlockingQueue<TopggVote>()
    private lateinit var server: WebhookServer

    @AfterEach
    fun stop() {
        if (::server.isInitialized) server.stop()
    }

    private fun start(secret: String? = SECRET) {
        server = WebhookServer(WebhookConfig(true, "127.0.0.1", 0, "/webhook", secret), logger) { votes.add(it) }
        server.start()
    }

    private fun signed(body: ByteArray, secret: String = SECRET): Map<String, String> {
        val now = System.currentTimeMillis() / 1000
        return mapOf(SIGNATURE_HEADER to "t=$now,v1=${signWebhook(secret, now, body)}")
    }

    /**
     * Sends one raw HTTP/1.1 request and returns the response status. Each later part of the request is held back
     * until the server had a chance to answer: a server that answers early and closes over unread request bytes
     * resets the connection, which can drop the response before it is read.
     */
    private fun send(
        method: String,
        path: String,
        body: ByteArray = ByteArray(0),
        headers: Map<String, String> = emptyMap(),
        chunked: Boolean = false,
    ): Int = Socket(InetAddress.getByName("127.0.0.1"), server.boundPort).use { socket ->
        val head = StringBuilder("$method $path HTTP/1.1\r\nHost: 127.0.0.1\r\nConnection: close\r\n")
        headers.forEach { (name, value) -> head.append("$name: $value\r\n") }
        head.append(if (chunked) "Transfer-Encoding: chunked" else "Content-Length: ${body.size}").append("\r\n\r\n")
        val parts = mutableListOf(head.toString().toByteArray(Charsets.US_ASCII))
        if (chunked) {
            parts.add(chunks(body))
            parts.add("0\r\n\r\n".toByteArray(Charsets.US_ASCII))
        } else {
            parts.add(body)
        }

        socket.soTimeout = 500
        for (part in parts.dropLast(1)) {
            socket.getOutputStream().apply { write(part); flush() }
            try {
                return statusOf(socket)
            } catch (e: SocketTimeoutException) {
                // The server is waiting for the rest of the request.
            }
        }
        socket.getOutputStream().apply { write(parts.last()); flush() }
        socket.soTimeout = 10_000
        statusOf(socket)
    }

    private fun chunks(body: ByteArray): ByteArray {
        val out = ByteArrayOutputStream()
        for (offset in body.indices step 8192) {
            val length = minOf(8192, body.size - offset)
            out.write("${Integer.toHexString(length)}\r\n".toByteArray(Charsets.US_ASCII))
            out.write(body, offset, length)
            out.write("\r\n".toByteArray(Charsets.US_ASCII))
        }
        return out.toByteArray()
    }

    private fun statusOf(socket: Socket): Int {
        val line = StringBuilder()
        val input = socket.getInputStream()
        while (true) {
            val c = input.read()
            if (c == -1 || c == '\n'.code) break
            line.append(c.toChar())
        }
        return line.split(' ')[1].toInt()
    }

    private fun post(body: ByteArray, headers: Map<String, String> = signed(body)) = send("POST", "/webhook", body, headers)

    @Test
    fun otherPathsAre404() {
        start()

        assertEquals(404, send("POST", "/other"))
        assertEquals(404, send("POST", "/webhook/extra"))
    }

    @Test
    fun getIs405() {
        start()

        assertEquals(405, send("GET", "/webhook"))
    }

    @Test
    fun fixedLengthBodyOver64KibIs413() {
        start()
        val body = ByteArray(MAX_BODY + 1) { 'a'.code.toByte() }

        assertEquals(413, send("POST", "/webhook", body, signed(body)))
    }

    @Test
    fun chunkedBodyOver64KibIs413() {
        start()
        val body = ByteArray(MAX_BODY + 1) { 'a'.code.toByte() }

        assertEquals(413, send("POST", "/webhook", body, signed(body), chunked = true))
    }

    @Test
    fun badSignatureIs401() {
        start()

        assertEquals(401, post(VOTE, signed(VOTE, secret = "other-secret")))
        assertEquals(401, post(VOTE, emptyMap()))
        assertNull(votes.poll(200, TimeUnit.MILLISECONDS))
    }

    @Test
    fun missingSecretIs401() {
        start(secret = null)

        assertEquals(401, post(VOTE))
        assertNull(votes.poll(200, TimeUnit.MILLISECONDS))
    }

    @Test
    fun signedNonJsonIs400() {
        start()

        assertEquals(400, post("""{"type":"vote.create","data":""".toByteArray(Charsets.UTF_8)))
    }

    @Test
    fun validVoteIs204AndDelivered() {
        start()

        assertEquals(204, post(VOTE))

        assertEquals("808499215864008704", votes.poll(5, TimeUnit.SECONDS)?.id)
    }

    @Test
    fun duplicateVoteIsDeliveredOnce() {
        start()

        assertEquals(204, post(VOTE))
        assertEquals(204, post(VOTE))

        assertEquals("808499215864008704", votes.poll(5, TimeUnit.SECONDS)?.id)
        assertNull(votes.poll(200, TimeUnit.MILLISECONDS))
    }

    @Test
    fun voteIsDeliveredOnRetryAfterOnVoteFailed() {
        val calls = AtomicInteger()
        server = WebhookServer(WebhookConfig(true, "127.0.0.1", 0, "/webhook", SECRET), logger) {
            if (calls.getAndIncrement() == 0) throw IllegalStateException("main thread queue is closed")
            votes.add(it)
        }
        server.start()

        // The failed delivery gets no response, so its status cannot be read.
        runCatching { post(VOTE) }
        assertEquals(204, post(VOTE))

        assertEquals("808499215864008704", votes.poll(5, TimeUnit.SECONDS)?.id)
        assertEquals(2, calls.get())
    }

    @Test
    fun startBoundsRequestTimeOnly() {
        start()

        assertEquals("10", System.getProperty("sun.net.httpserver.maxReqTime"))
        assertNull(System.getProperty("sun.net.httpserver.maxRspTime"))
    }

    @Test
    fun startKeepsAndLogsExistingMaxReqTime() {
        val previous = System.setProperty("sun.net.httpserver.maxReqTime", "30")
        try {
            start()

            assertEquals("30", System.getProperty("sun.net.httpserver.maxReqTime"))
            assertTrue(
                logger.messages.contains("Using the existing sun.net.httpserver.maxReqTime=30 for the vote webhook."),
                logger.messages.toString(),
            )
        } finally {
            if (previous == null) System.clearProperty("sun.net.httpserver.maxReqTime") else System.setProperty("sun.net.httpserver.maxReqTime", previous)
        }
    }

    @Test
    fun startWarnsWhenExistingMaxReqTimeIsNotPositive() {
        val previous = System.setProperty("sun.net.httpserver.maxReqTime", "-1")
        try {
            start()

            assertTrue(
                logger.messages.contains(
                    "sun.net.httpserver.maxReqTime=-1 is not a positive number of seconds, so the vote webhook does not cut off slow clients.",
                ),
                logger.messages.toString(),
            )
        } finally {
            if (previous == null) System.clearProperty("sun.net.httpserver.maxReqTime") else System.setProperty("sun.net.httpserver.maxReqTime", previous)
        }
    }

    @Test
    fun noHeaderSizeLimitRefusesNonLoopbackHost() {
        assumeTrue(
            runCatching {
                Class.forName("sun.net.httpserver.ServerConfig").getDeclaredMethod("getMaxReqHeaderSize")
            }.isFailure,
        )
        val webhook = WebhookServer(WebhookConfig(true, "0.0.0.0", 0, "/webhook", SECRET), logger) { votes.add(it) }

        val error = assertThrows<IOException> { webhook.start() }

        assertEquals(
            "This Java version has no HTTP header size limit, so the vote webhook only starts on a loopback address such as 127.0.0.1 behind a reverse proxy.",
            error.message,
        )
    }

    @Test
    fun webhookTestIs204WithoutVote() {
        start()
        val logged = logger.messages.size
        val body = """{"type":"webhook.test","data":{"user":{"id":"1234567890123456789","name":"Notch"},"project":{"id":"803190510032756736"}}}"""
            .toByteArray(Charsets.UTF_8)

        assertEquals(204, post(body))

        assertNull(votes.poll(200, TimeUnit.MILLISECONDS))
        assertTrue(logger.messages.size > logged, "webhook.test deliveries are logged")
    }
}
