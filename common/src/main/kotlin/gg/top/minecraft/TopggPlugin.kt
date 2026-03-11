package gg.top.minecraft

import gg.top.minecraft.command.LinkCommand
import gg.top.minecraft.command.StatsCommand
import gg.top.minecraft.config.PluginConfig
import gg.top.minecraft.http.HttpServer
import gg.top.minecraft.platform.PlatformAdapter
import gg.top.minecraft.serverlist.TopggClient
import gg.top.minecraft.stats.StatCollector

class TopggPlugin(private val platform: PlatformAdapter) {

    private lateinit var config: PluginConfig
    private lateinit var statCollector: StatCollector
    private lateinit var httpServer: HttpServer
    private lateinit var topggClient: TopggClient

    fun enable() {
        config = PluginConfig.load(platform.configDir)
        statCollector = StatCollector(platform)
        topggClient = TopggClient(config, statCollector)
        httpServer = HttpServer(config)

        httpServer.start()
        platform.logger.info("HTTP server started on port ${config.httpPort}")

        // Schedule periodic stat reporting
        platform.scheduleRepeating(topggClient::register, config.reportIntervalTicks)

        // Register commands
        platform.registerCommand("topgg", StatsCommand(statCollector))
        platform.registerCommand("topgglink", LinkCommand(config))

        // Register on server list
        topggClient.register()

        platform.logger.info("Top.gg plugin enabled")
    }

    fun disable() {
        httpServer.stop()
        platform.logger.info("Top.gg plugin disabled")
    }
}
