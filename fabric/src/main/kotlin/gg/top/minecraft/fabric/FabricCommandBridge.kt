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
        val text = Text.of(msg)
        val methods = source.javaClass.methods

        // 1.20+: sendFeedback(Supplier<Text>, boolean)
        val supplierMethod = methods.find {
            it.parameterCount == 2 &&
                it.parameterTypes[0] == java.util.function.Supplier::class.java &&
                it.parameterTypes[1] == Boolean::class.javaPrimitiveType
        }
        if (supplierMethod != null) {
            supplierMethod.invoke(source, java.util.function.Supplier { text }, false)
            return
        }

        // 1.19 and older: sendFeedback(Text, boolean)
        val textMethod = methods.find {
            it.parameterCount == 2 &&
                Text::class.java.isAssignableFrom(it.parameterTypes[0]) &&
                it.parameterTypes[1] == Boolean::class.javaPrimitiveType
        }
        textMethod?.invoke(source, text, false)
    }
}
