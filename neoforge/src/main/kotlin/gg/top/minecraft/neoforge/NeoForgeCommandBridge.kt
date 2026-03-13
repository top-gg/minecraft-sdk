package gg.top.minecraft.neoforge

import gg.top.minecraft.platform.CommandContext
import gg.top.minecraft.platform.CommandHandler
import net.minecraft.commands.Commands.literal
import net.minecraft.network.chat.Component
import net.minecraft.server.MinecraftServer
import net.minecraft.commands.CommandSourceStack

object NeoForgeCommandBridge {

    fun register(server: MinecraftServer, name: String, handler: CommandHandler) {
        val dispatcher = server.commands.dispatcher
        val root = literal(name)
            .executes { ctx -> executeCommand(ctx.source, handler, emptyList()) }

        for (sub in handler.subcommands) {
            root.then(
                literal(sub).executes { ctx -> executeCommand(ctx.source, handler, listOf(sub)) }
            )
        }

        dispatcher.register(root)
    }

    private fun executeCommand(source: CommandSourceStack, handler: CommandHandler, args: List<String>): Int {
        val context = CommandContext(
            senderName = source.textName,
            args = args,
            isPlayer = source.player != null,
            sendMessage = { msg -> source.sendSuccess({ Component.literal(msg) }, false) },
        )
        return if (handler.execute(context)) 1 else 0
    }
}
