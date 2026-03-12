package gg.top.minecraft

import gg.top.minecraft.command.TopggCommand
import gg.top.minecraft.config.ConfigService
import gg.top.minecraft.http.HttpServer
import gg.top.minecraft.platform.PlatformAdapter
import gg.top.minecraft.topgg.TopggClient

class TopggPlugin(private val platform: PlatformAdapter) {

    companion object {
        const val COMMAND_NAME = "topgg"
    }

    private lateinit var configService: ConfigService
    private lateinit var httpServer: HttpServer
    private lateinit var topggClient: TopggClient

    fun enable() {
        configService = ConfigService()
        val config = configService.load(platform.configDir)
        topggClient = TopggClient(config)
        httpServer = HttpServer(config)

        if (config.http.enabled) {
            httpServer.start()
            platform.logger.info("HTTP server started on port ${config.http.port}")
        }

        // Schedule periodic stat reporting
        platform.scheduleRepeating({
            topggClient.updateMetrics(platform.metrics)
        }, config.reporting.intervalTicks)

        // Register commands
        platform.registerCommand(COMMAND_NAME, TopggCommand(platform))

        // Register on server list
        topggClient.register()

        platform.logger.info("Top.gg plugin enabled")
    }

    fun disable() {
        httpServer.stop()
        platform.logger.info("Top.gg plugin disabled")
    }
}
