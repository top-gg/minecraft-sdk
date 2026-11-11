package gg.top.minecraft.bukkit

import gg.top.minecraft.metrics.ServerMetrics
import gg.top.minecraft.metrics.jvmUptimeSeconds
import gg.top.minecraft.platform.PlatformAdapter
import gg.top.minecraft.platform.PlatformLogger
import gg.top.minecraft.platform.ServerInfo
import org.bukkit.Server
import org.bukkit.plugin.IllegalPluginAccessException
import java.lang.reflect.Method
import java.nio.file.Path
import java.util.logging.Level

internal class BukkitPlatform(private val plugin: TopggBukkit) : PlatformAdapter {
    private val server = plugin.server

    // Paper only.
    private val averageTickTime: Method? = try {
        Server::class.java.getMethod("getAverageTickTime")
    } catch (e: NoSuchMethodException) {
        null
    }

    override val platformName: String = server.name
    override val serverVersion: String = server.bukkitVersion
    override val pluginVersion: String = plugin.description.version
    override val configDir: Path = plugin.dataFolder.toPath()
    override val dataDir: Path = configDir

    override val logger = object : PlatformLogger {
        override fun info(message: String) = plugin.logger.info(message)
        override fun warn(message: String, error: Throwable?) = plugin.logger.log(Level.WARNING, message, error)
    }

    override fun serverInfo() = ServerInfo(server.motd, server.ip, server.port)

    override fun collectMetrics(): ServerMetrics {
        val border = server.worlds.firstOrNull()?.worldBorder?.size?.toInt()
        return ServerMetrics(
            playersOnline = server.onlinePlayers.size,
            playersMax = server.maxPlayers,
            uptimeSeconds = jvmUptimeSeconds(),
            tickRate = plugin.topgg.tickTracker.tickRate(),
            tickDurationAvg = averageTickTime?.invoke(server) as Double?,
            worldSizeX = border,
            worldSizeY = border,
        )
    }

    override fun runOnMainThread(task: Runnable) {
        try {
            server.scheduler.runTask(plugin, task)
        } catch (e: IllegalPluginAccessException) {
            // Disabled, so the server no longer runs this plugin's tasks.
        }
    }
}
