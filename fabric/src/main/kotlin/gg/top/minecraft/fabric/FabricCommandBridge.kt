package gg.top.minecraft.fabric

import gg.top.minecraft.fabric.compat.FabricCompatImpl
import gg.top.minecraft.platform.CommandContext
import gg.top.minecraft.platform.CommandHandler
import net.minecraft.command.argument.MessageArgumentType
import net.minecraft.server.MinecraftServer
import net.minecraft.server.command.CommandManager.argument
import net.minecraft.server.command.CommandManager.literal
import net.minecraft.server.command.ServerCommandSource

object FabricCommandBridge {

    fun register(server: MinecraftServer, name: String, handler: CommandHandler) {
        val dispatcher = server.commandManager.dispatcher
        dispatcher.register(
            literal(name)
                .executes { ctx -> executeCommand(ctx.source, handler, emptyList()) }
                .then(
                    argument("args", MessageArgumentType.message())
                        .executes { ctx ->
                            val args = MessageArgumentType.getMessage(ctx, "args").string.split(" ")
                            executeCommand(ctx.source, handler, args)
                        }
                )
        )
    }

    private fun executeCommand(source: ServerCommandSource, handler: CommandHandler, args: List<String>): Int {
        val context = CommandContext(
            senderName = source.name,
            args = args,
            isPlayer = source.player != null,
            sendMessage = { msg -> FabricCompatImpl.sendFeedback(source, msg) },
        )
        return if (handler.execute(context)) 1 else 0
    }
}
