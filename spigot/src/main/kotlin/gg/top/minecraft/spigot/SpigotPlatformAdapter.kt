package gg.top.minecraft.spigot

import gg.top.minecraft.api.models.ServerMetrics
import gg.top.minecraft.platform.CommandHandler
import gg.top.minecraft.platform.PlatformAdapter
import gg.top.minecraft.spigot.compat.TPSCompat
import org.bukkit.Bukkit
import org.slf4j.Logger
import org.slf4j.LoggerFactory
import java.nio.file.Path

class SpigotPlatformAdapter(private val plugin: TopggSpigotPlugin) : PlatformAdapter {

    private val startTime = System.currentTimeMillis()

    override val metrics: ServerMetrics
        get() {
            val tps = TPSCompat.getTps()
            val mspt = if (tps > 0) (1000.0 / tps).toLong() else 50L
            return ServerMetrics(
                onlinePlayers = Bukkit.getOnlinePlayers().size,
                maxPlayers = Bukkit.getMaxPlayers(),
                uptime = System.currentTimeMillis() - startTime,
                tps = tps.toLong(),
                mspt = mspt,
                currentWorldSize = Bukkit.getWorlds().sumOf { it.loadedChunks.size.toLong() },
            )
        }

    override val serverVersion: String
        get() = Bukkit.getVersion()

    override val platformName: String
        get() = Bukkit.getName()

    override val configDir: Path
        get() = plugin.dataFolder.toPath()

    override val logger: Logger
        get() = LoggerFactory.getLogger("Topgg")

    override fun registerCommand(name: String, handler: CommandHandler) {
        val bridge = SpigotCommandBridge(handler)
        plugin.getCommand(name)?.let {
            it.setExecutor(bridge)
            it.tabCompleter = bridge
        }
    }

    override fun scheduleRepeating(task: () -> Unit, intervalTicks: Long) {
        Bukkit.getScheduler().runTaskTimerAsynchronously(plugin, Runnable { task() }, 0L, intervalTicks)
    }

    override fun shutdown() {
        Bukkit.getScheduler().cancelTasks(plugin)
    }
}
