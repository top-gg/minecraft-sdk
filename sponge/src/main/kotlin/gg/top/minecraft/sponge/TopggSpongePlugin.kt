package gg.top.minecraft.sponge

import com.google.inject.Inject
import gg.top.minecraft.TopggPlugin
import gg.top.minecraft.command.TopggCommand
import gg.top.minecraft.platform.CommandContext
import gg.top.minecraft.platform.CommandHandler
import net.kyori.adventure.text.Component
import org.spongepowered.api.Server
import org.spongepowered.api.command.Command
import org.spongepowered.api.command.CommandResult
import org.spongepowered.api.entity.living.player.server.ServerPlayer
import org.spongepowered.api.event.Listener
import org.spongepowered.api.event.lifecycle.RegisterCommandEvent
import org.spongepowered.api.event.lifecycle.StartedEngineEvent
import org.spongepowered.api.event.lifecycle.StoppingEngineEvent
import org.spongepowered.plugin.PluginContainer
import org.spongepowered.plugin.builtin.jvm.Plugin

@Plugin("topgg")
class TopggSpongePlugin {

    @Inject
    private lateinit var container: PluginContainer

    private var plugin: TopggPlugin? = null
    internal val commandHandlers = mutableMapOf<String, CommandHandler>()

    @Listener
    fun onRegisterCommands(event: RegisterCommandEvent<Command.Parameterized>) {
        val name = TopggPlugin.COMMAND_NAME
        val builder = Command.builder()
            .executor { ctx ->
                val handler = commandHandlers[name]
                    ?: return@executor CommandResult.error(Component.text("Command not ready"))
                val context = CommandContext(
                    senderName = ctx.cause().root().toString(),
                    args = emptyList(),
                    isPlayer = ctx.cause().first(ServerPlayer::class.java).isPresent,
                    sendMessage = { msg -> ctx.cause().audience().sendMessage(Component.text(msg)) },
                )
                if (handler.execute(context)) CommandResult.success() else CommandResult.error(Component.text("Command failed"))
            }

        for (sub in TopggCommand.SUBCOMMAND_NAMES) {
            builder.addChild(
                Command.builder()
                    .executor { ctx ->
                        val handler = commandHandlers[name]
                            ?: return@executor CommandResult.error(Component.text("Command not ready"))
                        val context = CommandContext(
                            senderName = ctx.cause().root().toString(),
                            args = listOf(sub),
                            isPlayer = ctx.cause().first(ServerPlayer::class.java).isPresent,
                            sendMessage = { msg -> ctx.cause().audience().sendMessage(Component.text(msg)) },
                        )
                        if (handler.execute(context)) CommandResult.success() else CommandResult.error(Component.text("Command failed"))
                    }
                    .build(),
                sub,
            )
        }

        event.register(container, builder.build(), name)
    }

    @Listener
    fun onServerStarted(event: StartedEngineEvent<Server>) {
        val adapter = SpongePlatformAdapter(event.engine(), container, this)
        plugin = TopggPlugin(adapter).also { it.enable() }
    }

    @Listener
    fun onServerStopping(event: StoppingEngineEvent<Server>) {
        plugin?.disable()
    }
}
