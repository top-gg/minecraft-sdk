package gg.top.minecraft.http

import com.sun.net.httpserver.HttpServer as SunHttpServer
import gg.top.minecraft.config.PluginConfig
import gg.top.minecraft.http.routes.StatsRoute
import gg.top.minecraft.stats.StatCollector
import java.net.InetSocketAddress

class HttpServer(
    private val config: PluginConfig,
    private val statCollector: StatCollector,
) {
    private var server: SunHttpServer? = null

    fun start() {
        val srv = SunHttpServer.create(InetSocketAddress(config.httpPort), 0)

        srv.createContext("/stats", StatsRoute(statCollector))

        srv.executor = null
        srv.start()
        server = srv
    }

    fun stop() {
        server?.stop(0)
        server = null
    }
}
