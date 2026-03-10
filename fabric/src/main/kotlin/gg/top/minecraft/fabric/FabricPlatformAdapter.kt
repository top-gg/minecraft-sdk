package gg.top.minecraft.fabric

import gg.top.minecraft.platform.CommandHandler
import gg.top.minecraft.platform.PlatformAdapter
import net.minecraft.server.MinecraftServer
import java.nio.file.Path
import java.util.logging.Logger

class FabricPlatformAdapter(private val server: MinecraftServer) : PlatformAdapter {

    override val onlinePlayerCount: Int
        get() = server.currentPlayerCount

    override val maxPlayerCount: Int
        get() = server.maxPlayerCount

    override val tps: Double
        get() {
            // Calculate TPS from average tick time
            val mspt = server.tickTimes.average() / 1_000_000.0
            return if (mspt > 0) (1000.0 / mspt).coerceAtMost(20.0) else 20.0
        }

    override val motd: String
        get() = server.serverMotd

    override val serverVersion: String
        get() = server.version

    override val platformName: String
        get() = "Fabric"

    override val configDir: Path
        get() = server.runDirectory.resolve("config").resolve("topgg")

    override val logger: Logger
        get() = Logger.getLogger("Topgg")

    override fun registerCommand(name: String, handler: CommandHandler) {
        FabricCommandBridge.register(server, name, handler)
    }

    override fun scheduleRepeating(task: () -> Unit, intervalTicks: Long) {
        // Fabric doesn't have a built-in async scheduler — use a thread
        val thread = Thread({
            while (!Thread.currentThread().isInterrupted) {
                try {
                    Thread.sleep(intervalTicks * 50) // ticks to ms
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
