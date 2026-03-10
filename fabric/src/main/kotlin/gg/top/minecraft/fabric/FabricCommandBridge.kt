package gg.top.minecraft.fabric

import gg.top.minecraft.platform.CommandContext
import gg.top.minecraft.platform.CommandHandler
import net.minecraft.server.MinecraftServer
import net.minecraft.server.command.CommandManager.literal
import net.minecraft.text.Text

object FabricCommandBridge {

    fun register(server: MinecraftServer, name: String, handler: CommandHandler) {
        val dispatcher = server.commandManager.dispatcher
        dispatcher.register(
            literal(name).executes { ctx ->
                val source = ctx.source
                val context = CommandContext(
                    senderName = source.name,
                    args = emptyList(),
                    isPlayer = source.player != null,
                    sendMessage = { msg -> source.sendFeedback({ Text.literal(msg) }, false) },
                )
                if (handler.execute(context)) 1 else 0
            }
        )
    }
}
