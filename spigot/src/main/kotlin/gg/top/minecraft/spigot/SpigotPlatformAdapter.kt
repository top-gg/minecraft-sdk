package gg.top.minecraft.spigot

import gg.top.minecraft.platform.CommandHandler
import gg.top.minecraft.platform.PlatformAdapter
import gg.top.minecraft.spigot.compat.TPSCompat
import org.bukkit.Bukkit
import org.slf4j.Logger
import org.slf4j.LoggerFactory
import java.nio.file.Path

class SpigotPlatformAdapter(private val plugin: TopggSpigotPlugin) : PlatformAdapter {

    override val onlinePlayerCount: Int
        get() = Bukkit.getOnlinePlayers().size

    override val maxPlayerCount: Int
        get() = Bukkit.getMaxPlayers()

    override val tps: Double
        get() = TPSCompat.getTps()

    override val motd: String
        get() = Bukkit.getMotd()

    override val serverVersion: String
        get() = Bukkit.getVersion()

    override val platformName: String
        get() = Bukkit.getName()

    override val configDir: Path
        get() = plugin.dataFolder.toPath()

    override val logger: Logger
        get() = LoggerFactory.getLogger("Topgg")

    override fun registerCommand(name: String, handler: CommandHandler) {
        plugin.getCommand(name)?.setExecutor(SpigotCommandBridge(handler))
    }

    override fun scheduleRepeating(task: () -> Unit, intervalTicks: Long) {
        Bukkit.getScheduler().runTaskTimerAsynchronously(plugin, Runnable { task() }, 0L, intervalTicks)
    }

    override fun shutdown() {
        Bukkit.getScheduler().cancelTasks(plugin)
    }
}
