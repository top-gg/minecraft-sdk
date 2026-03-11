package gg.top.minecraft.neoforge

import gg.top.minecraft.platform.CommandHandler
import gg.top.minecraft.platform.PlatformAdapter
import net.minecraft.server.MinecraftServer
import org.slf4j.Logger
import org.slf4j.LoggerFactory
import java.nio.file.Path

class NeoForgePlatformAdapter(private val server: MinecraftServer) : PlatformAdapter {

    override val onlinePlayerCount: Int
        get() = server.playerCount

    override val maxPlayerCount: Int
        get() = server.maxPlayers

    override val tps: Double
        get() {
            val tickTimes = server.getTickTime(server.overworld().dimension()) ?: return 20.0
            val mspt = tickTimes.average() / 1_000_000.0
            return if (mspt > 0) (1000.0 / mspt).coerceAtMost(20.0) else 20.0
        }

    override val motd: String
        get() = server.motd

    override val serverVersion: String
        get() = server.serverVersion

    override val platformName: String
        get() = "NeoForge"

    override val configDir: Path
        get() = server.serverDirectory.resolve("config/topgg")

    override val logger: Logger
        get() = LoggerFactory.getLogger("Topgg")

    override fun registerCommand(name: String, handler: CommandHandler) {
        NeoForgeCommandBridge.register(server, name, handler)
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

    override fun shutdown() {
        // Daemon threads will stop on server shutdown
    }
}
