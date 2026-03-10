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
                    sendMessage = { msg ->
                        source.sendFeedback({ createText(msg) }, false)
                    },
                )
                if (handler.execute(context)) 1 else 0
            }
        )
    }

    private fun createText(msg: String): Text {
        // Text.literal() exists in 1.19.1+, older versions use LiteralText constructor
        return try {
            Text::class.java.getMethod("literal", String::class.java).invoke(null, msg) as Text
        } catch (_: Exception) {
            try {
                Class.forName("net.minecraft.text.LiteralText")
                    .getConstructor(String::class.java)
                    .newInstance(msg) as Text
            } catch (_: Exception) {
                Text.of(msg)
            }
        }
    }
}
