package gg.top.minecraft.fabric

import gg.top.minecraft.TopggPlugin
import gg.top.minecraft.metrics.ServerMetrics
import gg.top.minecraft.metrics.jvmUptimeSeconds
import gg.top.minecraft.platform.PlatformAdapter
import gg.top.minecraft.platform.PlatformLogger
import gg.top.minecraft.platform.ServerInfo
import net.fabricmc.api.DedicatedServerModInitializer
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents
import net.fabricmc.loader.api.FabricLoader
import net.minecraft.server.MinecraftServer
import org.slf4j.LoggerFactory
import java.nio.file.Path

class TopggFabricMod : DedicatedServerModInitializer, PlatformAdapter {
    private val loader = FabricLoader.getInstance()
    private val log = LoggerFactory.getLogger("Topgg")

    override val platformName = "Fabric"
    override val serverVersion = modVersion("minecraft")
    override val pluginVersion = modVersion("topgg")
    override val configDir: Path = loader.configDir.resolve("topgg")
    override val dataDir: Path = loader.gameDir.resolve("topgg")
    override val logger = object : PlatformLogger {
        override fun info(message: String) = log.info(message)
        override fun warn(message: String, error: Throwable?) = log.warn(message, error)
    }

    private lateinit var server: MinecraftServer
    private val plugin = TopggPlugin(this)

    override fun onInitializeServer() {
        onRegisterCommands { registerTopggCommand(it, plugin.command) }
        ServerTickEvents.START_SERVER_TICK.register { plugin.tickTracker.tickStart() }
        ServerTickEvents.END_SERVER_TICK.register { plugin.tickTracker.tickEnd() }
        ServerLifecycleEvents.SERVER_STARTED.register {
            server = it
            plugin.enable()
        }
        ServerLifecycleEvents.SERVER_STOPPING.register { plugin.disable() }
    }

    override fun serverInfo() = ServerInfo(server.motd, server.localIp, server.port)

    override fun collectMetrics(): ServerMetrics {
        val worldSize = server.overworld().worldBorder.size.toInt()
        return ServerMetrics(
            playersOnline = server.playerCount,
            playersMax = server.maxPlayers,
            uptimeSeconds = jvmUptimeSeconds(),
            tickRate = plugin.tickTracker.tickRate(),
            tickDurationAvg = plugin.tickTracker.tickDurationAvg(),
            worldSizeX = worldSize,
            worldSizeY = worldSize,
        )
    }

    // Once the server is stopped (already true at SERVER_STOPPING), execute() runs tasks inline on the calling thread.
    override fun runOnMainThread(task: Runnable) = server.execute { if (!server.isStopped) task.run() }

    private fun modVersion(id: String) = loader.getModContainer(id).get().metadata.version.friendlyString
}
