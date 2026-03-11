package gg.top.minecraft.forge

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

    override val onlinePlayerCount: Int
        get() = server.playerCount

    override val maxPlayerCount: Int
        get() = server.maxPlayers

    override val tps: Double
        get() {
            val tickTimes = server.tickTimes
            if (tickTimes.isEmpty()) return 20.0
            val mspt = tickTimes.average() / 1_000_000.0
            return if (mspt > 0) (1000.0 / mspt).coerceAtMost(20.0) else 20.0
        }

    override val motd: String
        get() = server.motd

    override val serverVersion: String
        get() = server.serverVersion

    override val platformName: String
        get() = "Forge"

    override val configDir: Path
        get() = server.serverDirectory.toPath().resolve("config").resolve("topgg")

    override val logger: Logger
        get() = LoggerFactory.getLogger("Topgg")

    override fun registerCommand(name: String, handler: CommandHandler) {
        // Commands are pre-registered as stubs in RegisterCommandsEvent.
        // Here we just wire up the handler so the stub can delegate to it.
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
