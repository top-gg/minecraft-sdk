package gg.top.minecraft.http.routes

import com.google.gson.Gson
import com.sun.net.httpserver.HttpExchange
import com.sun.net.httpserver.HttpHandler
import gg.top.minecraft.stats.StatCollector

class StatsRoute(private val collector: StatCollector) : HttpHandler {

    private val gson = Gson()

    override fun handle(exchange: HttpExchange) {
        if (exchange.requestMethod != "GET") {
            exchange.sendResponseHeaders(405, -1)
            return
        }

        val stats = collector.collect()
        val json = gson.toJson(stats)

        val bytes = json.toByteArray()
        exchange.responseHeaders.add("Content-Type", "application/json")
        exchange.sendResponseHeaders(200, bytes.size.toLong())
        exchange.responseBody.use { it.write(bytes) }
    }
}
