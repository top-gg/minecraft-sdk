package gg.top.minecraft.forge

import gg.top.minecraft.platform.CommandContext
import gg.top.minecraft.platform.CommandHandler
import net.minecraft.commands.CommandSourceStack
import net.minecraft.commands.Commands.literal
import net.minecraft.network.chat.Component
import net.minecraft.server.MinecraftServer

object ForgeCommandBridge {

    fun register(server: MinecraftServer, name: String, handler: CommandHandler) {
        val dispatcher = server.commands.dispatcher
        dispatcher.register(
            literal(name).executes { ctx ->
                val source = ctx.source
                val context = CommandContext(
                    senderName = source.textName,
                    args = emptyList(),
                    isPlayer = isPlayer(source),
                    sendMessage = { msg -> sendSuccessCompat(source, msg) },
                )
                if (handler.execute(context)) 1 else 0
            }
        )
    }

    private fun isPlayer(source: CommandSourceStack): Boolean {
        return try {
            // 1.20+ has .player property
            val method = source.javaClass.getMethod("getPlayer")
            method.invoke(source) != null
        } catch (_: Exception) {
            try {
                // Older versions
                source.javaClass.getMethod("getPlayerOrException").invoke(source)
                true
            } catch (_: Exception) {
                false
            }
        }
    }

    private fun createText(msg: String): Component {
        return try {
            // 1.19.1+ has Component.literal()
            Component::class.java.getMethod("literal", String::class.java)
                .invoke(null, msg) as Component
        } catch (_: Exception) {
            try {
                // 1.18.2 and older use TextComponent
                Class.forName("net.minecraft.network.chat.TextComponent")
                    .getConstructor(String::class.java)
                    .newInstance(msg) as Component
            } catch (_: Exception) {
                Component.nullToEmpty(msg)
            }
        }
    }

    private fun sendSuccessCompat(source: CommandSourceStack, msg: String) {
        val text = createText(msg)
        // 1.20+ uses Supplier<Component>, older uses Component directly
        try {
            val method = source.javaClass.getMethod(
                "sendSuccess",
                java.util.function.Supplier::class.java,
                Boolean::class.javaPrimitiveType
            )
            method.invoke(source, java.util.function.Supplier { text }, false)
        } catch (_: NoSuchMethodException) {
            try {
                val method = source.javaClass.getMethod(
                    "sendSuccess",
                    Component::class.java,
                    Boolean::class.javaPrimitiveType
                )
                method.invoke(source, text, false)
            } catch (_: Exception) {}
        }
    }
}
