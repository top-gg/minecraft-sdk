package gg.top.minecraft.spigot.legacy

import gg.top.minecraft.api.models.ServerMetrics
import gg.top.minecraft.platform.CommandContext
import gg.top.minecraft.platform.CommandHandler
import gg.top.minecraft.platform.PlatformAdapter
import org.bukkit.Bukkit
import org.bukkit.entity.Player
import org.slf4j.Logger
import org.slf4j.LoggerFactory
import java.nio.file.Path

class LegacyPlatformAdapter(private val plugin: TopggLegacyPlugin) : PlatformAdapter {

    private val startTime = System.currentTimeMillis()

    override val metrics: ServerMetrics
        get() {
            val tps = getLegacyTps()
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
        get() = "Spigot-Legacy"

    override val configDir: Path
        get() = plugin.dataFolder.toPath()

    override val logger: Logger
        get() = LoggerFactory.getLogger("Topgg")

    override fun registerCommand(name: String, handler: CommandHandler) {
        plugin.getCommand(name)?.let { cmd ->
            cmd.setExecutor { sender, _, _, args ->
                val context = CommandContext(
                    senderName = sender.name,
                    args = args.toList(),
                    isPlayer = sender is Player,
                    sendMessage = { sender.sendMessage(it) },
                )
                handler.execute(context)
            }
            cmd.setTabCompleter { _, _, _, args ->
                if (args.size == 1) {
                    handler.subcommands.filter { it.startsWith(args[0], ignoreCase = true) }
                } else {
                    emptyList()
                }
            }
        }
    }

    override fun scheduleRepeating(task: () -> Unit, intervalTicks: Long) {
        Bukkit.getScheduler().runTaskTimerAsynchronously(plugin, Runnable { task() }, 0L, intervalTicks)
    }

    override fun shutdown() {
        Bukkit.getScheduler().cancelTasks(plugin)
    }

    private fun getLegacyTps(): Double {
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
}
