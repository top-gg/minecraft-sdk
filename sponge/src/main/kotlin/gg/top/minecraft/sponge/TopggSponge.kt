package gg.top.minecraft.sponge

import com.google.inject.Inject
import gg.top.minecraft.TopggPlugin
import gg.top.minecraft.platform.CommandContext
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer
import org.apache.logging.log4j.Logger
import org.spongepowered.api.Server
import org.spongepowered.api.command.Command
import org.spongepowered.api.command.CommandCompletion
import org.spongepowered.api.command.CommandResult
import org.spongepowered.api.command.parameter.Parameter
import org.spongepowered.api.entity.living.player.server.ServerPlayer
import org.spongepowered.api.event.Listener
import org.spongepowered.api.event.lifecycle.RegisterCommandEvent
import org.spongepowered.api.event.lifecycle.StartedEngineEvent
import org.spongepowered.api.event.lifecycle.StoppingEngineEvent
import org.spongepowered.plugin.PluginContainer
import org.spongepowered.plugin.builtin.jvm.Plugin

@Plugin("topgg")
class TopggSponge @Inject constructor(private val container: PluginContainer, logger: Logger) {
    private val topgg = TopggPlugin(SpongePlatform(container, logger))

    @Listener
    fun onRegisterCommands(event: RegisterCommandEvent<Command.Parameterized>) {
        val args = Parameter.remainingJoinedStrings().key("args").optional()
            .completer { _, input ->
                if (' ' in input) emptyList()
                else topgg.command.subcommands.filter { it.startsWith(input, ignoreCase = true) }.map(CommandCompletion::of)
            }
            .build()
        val command = Command.builder()
            .permission("topgg.admin")
            .addParameter(args)
            .executor { context ->
                val cause = context.cause()
                val subject = cause.subject()
                topgg.command.execute(
                    CommandContext(
                        subject.friendlyIdentifier().orElse(subject.identifier()),
                        context.one(args).map { it.trim() }.filter { it.isNotEmpty() }
                            .map { it.split(Regex("\\s+")) }.orElse(emptyList()),
                        cause.root() is ServerPlayer,
                    ) { cause.audience().sendMessage(LegacyComponentSerializer.legacySection().deserialize(it)) },
                )
                CommandResult.success()
            }
            .build()
        event.register(container, command, TopggPlugin.COMMAND_NAME)
    }

    @Listener
    fun onServerStarted(event: StartedEngineEvent<Server>) {
        topgg.enable()
    }

    @Listener
    fun onServerStopping(event: StoppingEngineEvent<Server>) {
        topgg.disable()
    }
}
