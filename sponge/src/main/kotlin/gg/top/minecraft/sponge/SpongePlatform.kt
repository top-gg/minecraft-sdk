package gg.top.minecraft.sponge

import gg.top.minecraft.metrics.ServerMetrics
import gg.top.minecraft.metrics.jvmUptimeSeconds
import gg.top.minecraft.platform.PlatformAdapter
import gg.top.minecraft.platform.PlatformLogger
import gg.top.minecraft.platform.ServerInfo
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer
import org.apache.logging.log4j.Logger
import org.spongepowered.api.Sponge
import org.spongepowered.api.scheduler.Task
import org.spongepowered.api.world.DefaultWorldKeys
import org.spongepowered.plugin.PluginContainer
import java.nio.file.Path

internal class SpongePlatform(private val container: PluginContainer, log: Logger) : PlatformAdapter {
    override val platformName = "Sponge"
    override val serverVersion: String get() = Sponge.platform().minecraftVersion().name()
    override val pluginVersion: String = container.metadata().version().toString()
    override val configDir: Path get() = Sponge.configManager().pluginConfig(container).directory()
    override val dataDir: Path get() = Sponge.game().gameDirectory().resolve("topgg")

    override val logger = object : PlatformLogger {
        override fun info(message: String) = log.info(message)
        override fun warn(message: String, error: Throwable?) = log.warn(message, error)
    }

    override fun serverInfo(): ServerInfo {
        val server = Sponge.server()
        val address = server.boundAddress().orElse(null)
        val ip = address?.takeUnless { it.address?.isAnyLocalAddress == true }?.hostString
        return ServerInfo(LegacyComponentSerializer.legacySection().serialize(server.motd()), ip, address?.port ?: 25565)
    }

    override fun collectMetrics(): ServerMetrics {
        val server = Sponge.server()
        val border = server.worldManager().world(DefaultWorldKeys.DEFAULT).map { it.border().diameter().toInt() }.orElse(null)
        return ServerMetrics(
            playersOnline = server.onlinePlayers().size,
            playersMax = server.maxPlayers(),
            uptimeSeconds = jvmUptimeSeconds(),
            tickRate = server.ticksPerSecond(),
            tickDurationAvg = server.averageTickTime(),
            worldSizeX = border,
            worldSizeY = border,
        )
    }

    override fun runOnMainThread(task: Runnable) {
        try {
            Sponge.server().scheduler().submit(Task.builder().plugin(container).execute(task).build())
        } catch (e: IllegalStateException) {
            // Sponge throws once the engine has stopped, so no task can run anymore.
        }
    }
}
