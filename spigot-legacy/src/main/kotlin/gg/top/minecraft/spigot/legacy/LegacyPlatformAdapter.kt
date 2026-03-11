package gg.top.minecraft.spigot.legacy

import gg.top.minecraft.platform.CommandContext
import gg.top.minecraft.platform.CommandHandler
import gg.top.minecraft.platform.PlatformAdapter
import org.bukkit.Bukkit
import org.bukkit.command.Command
import org.bukkit.command.CommandExecutor
import org.bukkit.command.CommandSender
import org.bukkit.entity.Player
import org.slf4j.Logger
import org.slf4j.LoggerFactory
import java.nio.file.Path

class LegacyPlatformAdapter(private val plugin: TopggLegacyPlugin) : PlatformAdapter {

    override val onlinePlayerCount: Int
        get() = Bukkit.getOnlinePlayers().size

    override val maxPlayerCount: Int
        get() = Bukkit.getMaxPlayers()

    override val tps: Double
        get() {
            return try {
                val server = Bukkit.getServer()
                val getServer = server.javaClass.getMethod("getServer")
                val mcServer = getServer.invoke(server)
                val tpsField = mcServer.javaClass.getField("recentTps")
                val tps = tpsField.get(mcServer) as DoubleArray
                tps[0]
            } catch (_: Exception) {
                20.0
            }
        }

    override val motd: String
        get() = Bukkit.motd().toString()

    override val serverVersion: String
        get() = Bukkit.getVersion()

    override val platformName: String
        get() = "Spigot-Legacy"

    override val configDir: Path
        get() = plugin.dataFolder.toPath()

    override val logger: Logger
        get() = LoggerFactory.getLogger("Topgg")

    override fun registerCommand(name: String, handler: CommandHandler) {
        plugin.getCommand(name)?.setExecutor(object : CommandExecutor {
            override fun onCommand(sender: CommandSender, command: Command, label: String, args: Array<out String>): Boolean {
                val context = CommandContext(
                    senderName = sender.name,
                    args = args.toList(),
                    isPlayer = sender is Player,
                    sendMessage = { sender.sendMessage(it) },
                )
                return handler.execute(context)
            }
        })
    }

    override fun scheduleRepeating(task: () -> Unit, intervalTicks: Long) {
        Bukkit.getScheduler().runTaskTimerAsynchronously(plugin, Runnable { task() }, 0L, intervalTicks)
    }

    override fun shutdown() {
        Bukkit.getScheduler().cancelTasks(plugin)
    }
}
