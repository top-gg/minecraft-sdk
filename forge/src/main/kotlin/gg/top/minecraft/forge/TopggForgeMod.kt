package gg.top.minecraft.forge

import gg.top.minecraft.TopggPlugin
import gg.top.minecraft.platform.CommandContext
import gg.top.minecraft.platform.CommandHandler
import net.minecraft.commands.Commands
import net.minecraft.commands.arguments.MessageArgument
import net.minecraft.server.level.ServerPlayer
import net.minecraftforge.common.MinecraftForge
import net.minecraftforge.event.RegisterCommandsEvent
import net.minecraftforge.event.server.ServerStartedEvent
import net.minecraftforge.event.server.ServerStoppingEvent
import net.minecraftforge.eventbus.api.SubscribeEvent
import net.minecraftforge.fml.common.Mod

@Mod("topgg")
class TopggForgeMod {

    private var plugin: TopggPlugin? = null
    internal val commandHandlers = mutableMapOf<String, CommandHandler>()

    init {
        MinecraftForge.EVENT_BUS.register(this)
    }

    @SubscribeEvent
    fun onRegisterCommands(event: RegisterCommandsEvent) {
        val name = TopggPlugin.COMMAND_NAME
        event.dispatcher.register(
            Commands.literal(name)
                .executes { ctx -> executeCommand(ctx.source, name, emptyList()) }
                .then(
                    Commands.argument("args", MessageArgument.message())
                        .executes { ctx ->
                            val args = MessageArgument.getMessage(ctx, "args").string.split(" ")
                            executeCommand(ctx.source, name, args)
                        }
                )
        )
    }

    private fun executeCommand(
        source: net.minecraft.commands.CommandSourceStack,
        name: String,
        args: List<String>,
    ): Int {
        val handler = commandHandlers[name] ?: return 0
        val isPlayer = try {
            source.entity is ServerPlayer
        } catch (_: Exception) {
            false
        }
        val context = CommandContext(
            senderName = source.textName,
            args = args,
            isPlayer = isPlayer,
            sendMessage = { msg -> ForgeCommandBridge.sendSuccessCompat(source, msg) },
        )
        return if (handler.execute(context)) 1 else 0
    }

    @SubscribeEvent
    fun onServerStarted(event: ServerStartedEvent) {
        val adapter = ForgePlatformAdapter(event.server, this)
        plugin = TopggPlugin(adapter).also { it.enable() }
    }

    @SubscribeEvent
    fun onServerStopping(event: ServerStoppingEvent) {
        plugin?.disable()
    }
}
