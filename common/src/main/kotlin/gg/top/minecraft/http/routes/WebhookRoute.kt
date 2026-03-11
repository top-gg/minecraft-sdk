package gg.top.minecraft.http.routes

import com.sun.net.httpserver.HttpExchange
import com.sun.net.httpserver.HttpHandler

class WebhookRoute : HttpHandler {

    override fun handle(exchange: HttpExchange) {
        if (exchange.requestMethod != "POST") {
            exchange.sendResponseHeaders(405, -1)
            return
        }

        exchange.sendResponseHeaders(204, -1)
    }
}
