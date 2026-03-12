package gg.top.minecraft.forge

import gg.top.minecraft.api.models.ServerMetrics
import gg.top.minecraft.platform.CommandHandler
import gg.top.minecraft.platform.PlatformAdapter
import net.minecraft.server.MinecraftServer
import org.slf4j.Logger
import org.slf4j.LoggerFactory
import java.nio.file.Path

class ForgePlatformAdapter(
    private val server: MinecraftServer,
    private val mod: TopggForgeMod,
) : PlatformAdapter {

    private val startTime = System.currentTimeMillis()

    override val metrics: ServerMetrics
        get() {
            val tickTimes = server.tickTimes
            val mspt = if (tickTimes.isNotEmpty()) (tickTimes.average() / 1_000_000.0).toLong() else 50L
            val tps = if (mspt > 0) (1000L / mspt).coerceAtMost(20L) else 20L
            return ServerMetrics(
                onlinePlayers = server.playerCount,
                maxPlayers = server.maxPlayers,
                uptime = System.currentTimeMillis() - startTime,
                tps = tps,
                mspt = mspt,
                currentWorldSize = 0,
            )
        }

    override val serverVersion: String
        get() = server.serverVersion

    override val platformName: String
        get() = "Forge"

    override val configDir: Path
        get() = server.serverDirectory.toPath().resolve("config").resolve("topgg")

    override val logger: Logger
        get() = LoggerFactory.getLogger("Topgg")

    override fun registerCommand(name: String, handler: CommandHandler) {
        mod.commandHandlers[name] = handler
    }

    override fun scheduleRepeating(task: () -> Unit, intervalTicks: Long) {
        val thread = Thread({
            while (!Thread.currentThread().isInterrupted) {
                try {
                    Thread.sleep(intervalTicks * 50)
                    task()
                } catch (_: InterruptedException) {
                    break
                }
            }
        }, "Topgg-Reporter")
        thread.isDaemon = true
        thread.start()
    }

    override fun shutdown() {}
}
