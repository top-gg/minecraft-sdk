package gg.top.minecraft

import gg.top.minecraft.command.StatsCommand
import gg.top.minecraft.config.ConfigService
import gg.top.minecraft.http.HttpServer
import gg.top.minecraft.platform.PlatformAdapter
import gg.top.minecraft.serverlist.TopggClient
import gg.top.minecraft.stats.StatCollector

class TopggPlugin(private val platform: PlatformAdapter) {

    private lateinit var configService: ConfigService
    private lateinit var statCollector: StatCollector
    private lateinit var httpServer: HttpServer
    private lateinit var topggClient: TopggClient

    fun enable() {
        configService = ConfigService()
        val config = configService.load(platform.configDir)
        statCollector = StatCollector(platform)
        topggClient = TopggClient(config, statCollector)
        httpServer = HttpServer(config)

        if (config.http.enabled) {
            httpServer.start()
            platform.logger.info("HTTP server started on port ${config.http.port}")
        }

        // Schedule periodic stat reporting
        platform.scheduleRepeating(topggClient::register, config.reporting.intervalTicks)

        // Register commands
        platform.registerCommand("topgg", StatsCommand(statCollector))

        // Register on server list
        topggClient.register()

        platform.logger.info("Top.gg plugin enabled")
    }

    fun disable() {
        httpServer.stop()
        platform.logger.info("Top.gg plugin disabled")
    }
}
