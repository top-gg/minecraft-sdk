package gg.top.minecraft.neoforge

import gg.top.minecraft.TopggPlugin
import gg.top.minecraft.metrics.ServerMetrics
import gg.top.minecraft.metrics.jvmUptimeSeconds
import gg.top.minecraft.platform.PlatformAdapter
import gg.top.minecraft.platform.PlatformLogger
import gg.top.minecraft.platform.ServerInfo
import net.minecraft.server.MinecraftServer
import net.neoforged.api.distmarker.Dist
import net.neoforged.fml.ModContainer
import net.neoforged.fml.common.Mod
import net.neoforged.fml.loading.FMLPaths
import net.neoforged.neoforge.common.NeoForge
import net.neoforged.neoforge.event.RegisterCommandsEvent
import net.neoforged.neoforge.event.server.ServerStartedEvent
import net.neoforged.neoforge.event.server.ServerStoppingEvent
import net.neoforged.neoforge.event.tick.ServerTickEvent
import org.slf4j.LoggerFactory
import java.nio.file.Path

// Single-player and LAN worlds run an integrated server on the client, which the mod does not serve.
@Mod(value = "topgg", dist = [Dist.DEDICATED_SERVER])
class TopggNeoForgeMod(container: ModContainer) : PlatformAdapter {
    // Set on ServerStartedEvent, before anything below reads it.
    private lateinit var server: MinecraftServer

    override val platformName = "NeoForge"
    override val pluginVersion = container.modInfo.version.toString()
    override val serverVersion: String get() = server.serverVersion
    override val configDir: Path = FMLPaths.CONFIGDIR.get().resolve("topgg")
    override val dataDir: Path = FMLPaths.GAMEDIR.get().resolve("topgg")
    override val logger: PlatformLogger = object : PlatformLogger {
        private val log = LoggerFactory.getLogger("Topgg")
        override fun info(message: String) = log.info(message)
        override fun warn(message: String, error: Throwable?) = log.warn(message, error)
    }

    private val plugin = TopggPlugin(this)

    init {
        val bus = NeoForge.EVENT_BUS
        bus.addListener(RegisterCommandsEvent::class.java) { registerTopggCommand(it.dispatcher, plugin.command) }
        bus.addListener(ServerTickEvent.Pre::class.java) { plugin.tickTracker.tickStart() }
        bus.addListener(ServerTickEvent.Post::class.java) { plugin.tickTracker.tickEnd() }
        bus.addListener(ServerStartedEvent::class.java) {
            server = it.server
            plugin.enable()
        }
        bus.addListener(ServerStoppingEvent::class.java) { plugin.disable() }
    }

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
