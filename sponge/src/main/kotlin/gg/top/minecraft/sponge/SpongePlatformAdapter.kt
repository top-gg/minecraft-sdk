package gg.top.minecraft.sponge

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

    override val onlinePlayerCount: Int
        get() = server.onlinePlayers().size

    override val maxPlayerCount: Int
        get() = server.maxPlayers()

    override val tps: Double
        get() = server.ticksPerSecond()

    override val motd: String
        get() = net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer
            .plainText().serialize(server.motd())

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

    override fun shutdown() {
        // Sponge cleans up plugin tasks on disable
    }
}
