package gg.top.minecraft.http.routes

import com.sun.net.httpserver.HttpExchange
import com.sun.net.httpserver.HttpHandler
import gg.top.minecraft.api.TopggProvider
import gg.top.minecraft.api.events.WebhookEvent

class WebhookRoute : HttpHandler {

    override fun handle(exchange: HttpExchange) {
        if (exchange.requestMethod != "POST") {
            exchange.sendResponseHeaders(405, -1)
            return
        }

        TopggProvider.eventBus.publish(WebhookEvent("example data"))

        exchange.sendResponseHeaders(204, -1)
    }
}
