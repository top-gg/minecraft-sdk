package gg.top.minecraft.neoforge

import gg.top.minecraft.platform.CommandContext
import gg.top.minecraft.platform.CommandHandler
import net.minecraft.commands.Commands.literal
import net.minecraft.network.chat.Component
import net.minecraft.server.MinecraftServer

object NeoForgeCommandBridge {

    fun register(server: MinecraftServer, name: String, handler: CommandHandler) {
        val dispatcher = server.commands.dispatcher
        dispatcher.register(
            literal(name).executes { ctx ->
                val source = ctx.source
                val context = CommandContext(
                    senderName = source.textName,
                    args = emptyList(),
                    isPlayer = source.player != null,
                    sendMessage = { msg -> source.sendSuccess({ Component.literal(msg) }, false) },
                )
                if (handler.execute(context)) 1 else 0
            }
        )
    }
}
