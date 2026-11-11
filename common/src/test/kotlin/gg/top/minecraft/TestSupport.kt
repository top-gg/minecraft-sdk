package gg.top.minecraft

import com.google.gson.JsonElement
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import com.sun.net.httpserver.HttpExchange
import com.sun.net.httpserver.HttpServer
import gg.top.minecraft.metrics.ServerMetrics
import gg.top.minecraft.platform.PlatformAdapter
import gg.top.minecraft.platform.PlatformLogger
import gg.top.minecraft.platform.ServerInfo
import org.junit.jupiter.api.fail
import java.net.InetSocketAddress
import java.net.URLDecoder
import java.nio.file.Path
import java.util.TreeMap
import java.util.concurrent.ConcurrentLinkedQueue
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.TimeUnit
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec

fun parseJson(text: String): JsonElement = JsonParser.parseString(text)

/** Hex HMAC-SHA256 of "<timestamp>." + body, the v1 value of a top.gg webhook signature. */
fun signWebhook(secret: String, timestamp: Long, body: ByteArray): String {
    val mac = Mac.getInstance("HmacSHA256")
    mac.init(SecretKeySpec(secret.toByteArray(Charsets.UTF_8), "HmacSHA256"))
    mac.update("$timestamp.".toByteArray(Charsets.UTF_8))
    return mac.doFinal(body).joinToString("") { String.format("%02x", it.toInt() and 0xff) }
}

class RecordingLogger : PlatformLogger {
    val messages: MutableList<String> = CopyOnWriteArrayList()

    override fun info(message: String) {
        messages.add(message)
    }

    override fun warn(message: String, error: Throwable?) {
        messages.add(message)
    }
}

/** A platform under [root] whose main thread is the test: [runOnMainThread] queues until [runMainThread]. */
class FakePlatform(root: Path) : PlatformAdapter {
    override val platformName = "Test"
    override val serverVersion = "1.21.11"
    override val pluginVersion = "1.2.3"
    override val configDir: Path = root.resolve("config")
    override val dataDir: Path = root.resolve("data")
    override val logger = RecordingLogger()
    var metrics = ServerMetrics(playersOnline = 3, playersMax = 20)
    val mainThread = LinkedBlockingQueue<Runnable>()

    override fun serverInfo() = ServerInfo("My Server", null, 25565)

    override fun collectMetrics() = metrics

    override fun runOnMainThread(task: Runnable) {
        mainThread.add(task)
    }

    /** Waits for the next queued main-thread task and runs it. */
    fun runMainThread() = (mainThread.poll(10, TimeUnit.SECONDS) ?: fail("no main-thread task was queued")).run()
}

/** A scripted stand-in for the top.gg API on 127.0.0.1; every request takes the next queued reply. */
class FakeTopgg : AutoCloseable {
    class Request(val method: String, val path: String, private val headers: Map<String, String>, val body: ByteArray) {
        val line: String get() = "$method $path"
        val contentType: String? get() = header("Content-Type")?.substringBefore(';')?.trim()

        fun header(name: String): String? = headers[name]

        fun text(): String = String(body, Charsets.UTF_8)

        fun json(): JsonObject = parseJson(text()).asJsonObject

        fun form(): Map<String, String> = text().split('&').filter { it.isNotEmpty() }.associate {
            URLDecoder.decode(it.substringBefore('='), "UTF-8") to URLDecoder.decode(it.substringAfter('=', ""), "UTF-8")
        }
    }

    private class Reply(
        val status: Int,
        val body: String,
        val contentType: String,
        val headers: Map<String, String>,
        val onRequest: (Request) -> Unit,
    )

    val requests: MutableList<Request> = CopyOnWriteArrayList()
    private val replies = ConcurrentLinkedQueue<Reply>()
    private val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
    val apiUrl: String

    init {
        server.createContext("/") { handle(it) }
        server.start()
        apiUrl = "http://127.0.0.1:${server.address.port}/api/v1"
    }

    /** Queues the reply for the next request; [onRequest] runs before the reply is sent. */
    fun reply(
        status: Int,
        body: String = "",
        contentType: String = "application/json",
        headers: Map<String, String> = emptyMap(),
        onRequest: (Request) -> Unit = {},
    ) {
        replies.add(Reply(status, body, contentType, headers, onRequest))
    }

    /** The next request gets no response at all: its connection is closed after the request is read. */
    fun dropConnection() = reply(0)

    private fun handle(exchange: HttpExchange) {
        val headers = TreeMap<String, String>(String.CASE_INSENSITIVE_ORDER)
        exchange.requestHeaders.forEach { (name, values) -> headers[name] = values.first() }
        val request = Request(exchange.requestMethod, exchange.requestURI.rawPath, headers, exchange.requestBody.readBytes())
        requests.add(request)
        val reply = replies.poll() ?: Reply(500, """{"title":"unscripted request"}""", "application/problem+json", emptyMap()) {}
        reply.onRequest(request)
        if (reply.status == 0) return exchange.close()
        reply.headers.forEach { (name, value) -> exchange.responseHeaders.set(name, value) }
        val bytes = reply.body.toByteArray(Charsets.UTF_8)
        if (bytes.isEmpty()) {
            // Closing the body stream after a -1 length finishes the exchange twice on Java 8 and breaks keep-alive.
            exchange.sendResponseHeaders(reply.status, -1)
            return exchange.close()
        }
        exchange.responseHeaders.set("Content-Type", reply.contentType)
        exchange.sendResponseHeaders(reply.status, bytes.size.toLong())
        exchange.responseBody.use { it.write(bytes) }
    }

    override fun close() = server.stop(0)
}
