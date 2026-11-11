package gg.top.minecraft.webhook

import com.google.gson.JsonParser
import com.sun.net.httpserver.HttpExchange
import com.sun.net.httpserver.HttpServer
import gg.top.minecraft.api.TopggVote
import gg.top.minecraft.config.WebhookConfig
import gg.top.minecraft.platform.PlatformLogger
import gg.top.minecraft.string
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.io.InputStream
import java.net.InetSocketAddress
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors

private const val MAX_BODY = 64 * 1024
private const val SIGNATURE_HEADER = "x-topgg-signature"
private const val REMEMBERED_VOTES = 1000
private const val MAX_REQ_TIME = "sun.net.httpserver.maxReqTime"

/** Receives signed top.gg webhook deliveries and hands each new vote to [onVote] on a webhook thread. */
class WebhookServer(
    private val config: WebhookConfig,
    private val logger: PlatformLogger,
    private val onVote: (TopggVote) -> Unit,
) {
    private lateinit var server: HttpServer
    private lateinit var executor: ExecutorService
    private val seenVotes = object : LinkedHashMap<String, Unit>() {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, Unit>) = size > REMEMBERED_VOTES
    }

    val boundPort: Int get() = server.address.port

    fun start() {
        val address = InetSocketAddress(config.host, config.port)
        // Without a request header size cap one client could fill the heap before the signature check.
        if (!hasHeaderSizeLimit() && address.address?.isLoopbackAddress != true) {
            throw IOException(
                "This Java version has no HTTP header size limit, so the vote webhook only starts on a loopback address such as 127.0.0.1 behind a reverse proxy.",
            )
        }
        // The JDK reads this once, when the first HttpServer is created. Unset, a client that sends slowly holds one of
        // the two webhook threads forever.
        val maxReqTime = System.getProperty(MAX_REQ_TIME)
        if (maxReqTime == null) {
            System.setProperty(MAX_REQ_TIME, "10")
        } else if ((maxReqTime.toLongOrNull() ?: 0) <= 0) {
            logger.warn("$MAX_REQ_TIME=$maxReqTime is not a positive number of seconds, so the vote webhook does not cut off slow clients.")
        } else if (maxReqTime != "10") {
            // "10" is also what a reload finds, since the first start set it.
            logger.info("Using the existing $MAX_REQ_TIME=$maxReqTime for the vote webhook.")
        }
        server = HttpServer.create(address, 0)
        executor = Executors.newFixedThreadPool(2) { Thread(it, "Topgg-Webhook").apply { isDaemon = true } }
        server.executor = executor
        // Contexts match by prefix, so the exact path is checked per request.
        server.createContext("/") { exchange ->
            try {
                // On Java 8 closing the body after a -1 length finishes the exchange twice; close the exchange instead.
                exchange.sendResponseHeaders(status(exchange), -1)
            } catch (e: Exception) {
                logger.warn("Could not answer a top.gg webhook request: ${e.message}")
            } finally {
                exchange.close()
            }
        }
        server.start()
    }

    fun stop() {
        server.stop(0)
        executor.shutdownNow()
    }

    private fun status(exchange: HttpExchange): Int {
        if (exchange.requestURI.path != config.path) return 404
        if (exchange.requestMethod != "POST") return 405
        val length = exchange.requestHeaders.getFirst("Content-Length")?.toLongOrNull()
        if (length != null && length > MAX_BODY) return 413
        val body = readBody(exchange.requestBody) ?: return 413
        val secret = config.secret ?: return 401
        val header = exchange.requestHeaders.getFirst(SIGNATURE_HEADER)
        if (!WebhookSignature.verify(secret, header, body, System.currentTimeMillis() / 1000)) return 401

        val (type, vote) = try {
            val json = JsonParser.parseString(String(body, Charsets.UTF_8)).asJsonObject
            json.string("type") to VotePayload.parse(json)
        } catch (e: RuntimeException) {
            return 400
        }
        if (type == "webhook.test") logger.info("Received a top.gg webhook test.")
        if (vote != null && firstDelivery(vote.id)) {
            try {
                onVote(vote)
            } catch (e: Throwable) {
                // No response is sent, so top.gg retries; the retry must not be dropped as a duplicate.
                synchronized(seenVotes) { seenVotes.remove(vote.id) }
                throw e
            }
        }
        return 204
    }

    /** Reads the whole body, or returns null once it exceeds [MAX_BODY], however it is framed. */
    private fun readBody(input: InputStream): ByteArray? {
        val out = ByteArrayOutputStream()
        val buffer = ByteArray(8192)
        while (true) {
            val read = input.read(buffer)
            if (read == -1) return out.toByteArray()
            out.write(buffer, 0, read)
            if (out.size() > MAX_BODY) return null
        }
    }

    private fun firstDelivery(voteId: String): Boolean = synchronized(seenVotes) { seenVotes.put(voteId, Unit) == null }
}

// Java 8 and older 11, 17 and 21 updates have no sun.net.httpserver.maxReqHeaderSize.
private fun hasHeaderSizeLimit(): Boolean = try {
    Class.forName("sun.net.httpserver.ServerConfig", false, HttpServer::class.java.classLoader).getDeclaredMethod("getMaxReqHeaderSize")
    true
} catch (e: ReflectiveOperationException) {
    false
}
