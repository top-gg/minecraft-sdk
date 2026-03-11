package gg.top.minecraft.http

import gg.top.minecraft.api.models.config.PluginConfig
import gg.top.minecraft.http.routes.WebhookRoute
import java.net.InetSocketAddress
import com.sun.net.httpserver.HttpServer as SunHttpServer

class HttpServer(
    private val config: PluginConfig,
) {
    private var server: SunHttpServer? = null

    fun start() {
        val srv = SunHttpServer.create(InetSocketAddress(config.http.port), 0)

        srv.createContext("/webhook", WebhookRoute())

        srv.executor = null
        srv.start()
        server = srv
    }

    fun stop() {
        server?.stop(0)
        server = null
    }
}
