package gg.top.minecraft.fabric

import gg.top.minecraft.platform.CommandContext
import gg.top.minecraft.platform.CommandHandler
import net.minecraft.server.MinecraftServer
import net.minecraft.server.command.CommandManager.literal
import net.minecraft.server.command.ServerCommandSource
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
                    sendMessage = { msg -> sendFeedbackCompat(source, msg) },
                )
                if (handler.execute(context)) 1 else 0
            }
        )
    }

    private fun sendFeedbackCompat(source: ServerCommandSource, msg: String) {
        val text = createText(msg)
        // Try Supplier<Text> overload (1.19.3+), fall back to Text overload (older)
        try {
            val method = source.javaClass.getMethod("sendFeedback", java.util.function.Supplier::class.java, Boolean::class.java)
            method.invoke(source, java.util.function.Supplier { text }, false)
        } catch (_: NoSuchMethodException) {
            try {
                val method = source.javaClass.getMethod("sendFeedback", Text::class.java, Boolean::class.java)
                method.invoke(source, text, false)
            } catch (_: Exception) {
                // Last resort
            }
        }
    }

    private fun createText(msg: String): Text {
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
