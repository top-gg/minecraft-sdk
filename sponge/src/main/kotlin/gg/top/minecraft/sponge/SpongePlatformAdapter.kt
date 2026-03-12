package gg.top.minecraft.sponge

import gg.top.minecraft.api.models.ServerMetrics
import gg.top.minecraft.platform.CommandHandler
import gg.top.minecraft.platform.PlatformAdapter
import org.spongepowered.api.Server
import org.spongepowered.api.Sponge
import org.spongepowered.api.scheduler.Task
import org.spongepowered.plugin.PluginContainer
import org.slf4j.Logger
import org.slf4j.LoggerFactory
import java.nio.file.Path
import java.util.concurrent.TimeUnit

class SpongePlatformAdapter(
    private val server: Server,
    private val container: PluginContainer,
    private val plugin: TopggSpongePlugin,
) : PlatformAdapter {

    private val startTime = System.currentTimeMillis()

    override val metrics: ServerMetrics
        get() {
            val tps = server.ticksPerSecond()
            val mspt = if (tps > 0) (1000.0 / tps).toLong() else 50L
            return ServerMetrics(
                onlinePlayers = server.onlinePlayers().size,
                maxPlayers = server.maxPlayers(),
                uptime = System.currentTimeMillis() - startTime,
                tps = tps.toLong(),
                mspt = mspt,
                currentWorldSize = 0,
            )
        }

    override val serverVersion: String
        get() = Sponge.platform().minecraftVersion().name()

    override val platformName: String
        get() = "Sponge"

    override val configDir: Path
        get() = Sponge.configManager().pluginConfig(container).directory()

    override val logger: Logger
        get() = LoggerFactory.getLogger("Topgg")

    override fun registerCommand(name: String, handler: CommandHandler) {
        plugin.commandHandlers[name] = handler
    }

    override fun scheduleRepeating(task: () -> Unit, intervalTicks: Long) {
        val spongeTask = Task.builder()
            .execute(Runnable { task() })
            .interval(intervalTicks * 50, TimeUnit.MILLISECONDS)
            .plugin(container)
            .build()
        Sponge.asyncScheduler().submit(spongeTask)
    }

    override fun shutdown() {}
}
