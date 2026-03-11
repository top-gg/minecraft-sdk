package gg.top.minecraft.fabric

import gg.top.minecraft.fabric.compat.FabricCompatImpl
import gg.top.minecraft.platform.CommandContext
import gg.top.minecraft.platform.CommandHandler
import net.minecraft.server.MinecraftServer
import net.minecraft.server.command.CommandManager.literal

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
                    sendMessage = { msg -> FabricCompatImpl.sendFeedback(source, msg) },
                )
                if (handler.execute(context)) 1 else 0
            }
        )
    }
}
