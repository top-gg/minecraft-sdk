package gg.top.minecraft.forge

import gg.top.minecraft.TopggPlugin
import gg.top.minecraft.forge.compat.modVersion
import gg.top.minecraft.metrics.ServerMetrics
import gg.top.minecraft.metrics.jvmUptimeSeconds
import gg.top.minecraft.platform.PlatformAdapter
import gg.top.minecraft.platform.PlatformLogger
import gg.top.minecraft.platform.ServerInfo
import net.minecraft.server.MinecraftServer
import net.minecraftforge.fml.loading.FMLPaths
import org.slf4j.LoggerFactory
import java.nio.file.Path

internal class ForgePlatformAdapter : PlatformAdapter {
    // Set on ServerStartedEvent, before anything below reads it.
    lateinit var server: MinecraftServer

    override val platformName = "Forge"
    override val serverVersion: String get() = server.serverVersion
    override val pluginVersion = modVersion(TopggForgeMod.MOD_ID)
    override val configDir: Path = FMLPaths.CONFIGDIR.get().resolve("topgg")
    override val dataDir: Path = FMLPaths.GAMEDIR.get().resolve("topgg")
    override val logger = object : PlatformLogger {
        private val log = LoggerFactory.getLogger("Topgg")
        override fun info(message: String) = log.info(message)
        override fun warn(message: String, error: Throwable?) = log.warn(message, error)
    }

    val plugin = TopggPlugin(this)

    override fun serverInfo() = ServerInfo(server.motd, server.localIp, server.port)

    override fun collectMetrics(): ServerMetrics {
        val border = server.overworld().worldBorder.size.toInt()
        return ServerMetrics(
            playersOnline = server.playerCount,
            playersMax = server.maxPlayers,
            uptimeSeconds = jvmUptimeSeconds(),
            tickRate = plugin.tickTracker.tickRate(),
            tickDurationAvg = plugin.tickTracker.tickDurationAvg(),
            worldSizeX = border,
            worldSizeY = border,
        )
    }

    // Once the server is stopped, before ServerStoppingEvent, execute runs tasks inline on the calling thread.
    override fun runOnMainThread(task: Runnable) = server.execute { if (!server.isStopped) task.run() }
}
