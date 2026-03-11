package gg.top.minecraft.forge

import net.minecraft.commands.CommandSourceStack
import net.minecraft.network.chat.Component

object ForgeCommandBridge {

    fun sendSuccessCompat(source: CommandSourceStack, msg: String) {
        // Use direct call for text creation (gets properly reobfuscated)
        val text = Component.nullToEmpty(msg)

        // Find sendSuccess by parameter types, not name (names are SRG-obfuscated at runtime)
        val methods = source.javaClass.methods

        // 1.20+: sendSuccess(Supplier<Component>, boolean)
        val supplierMethod = methods.find {
            it.parameterCount == 2 &&
                it.parameterTypes[0] == java.util.function.Supplier::class.java &&
                it.parameterTypes[1] == Boolean::class.javaPrimitiveType
        }
        if (supplierMethod != null) {
            supplierMethod.invoke(source, java.util.function.Supplier { text }, false)
            return
        }

        // Pre-1.20: sendSuccess(Component, boolean)
        val componentMethod = methods.find {
            it.parameterCount == 2 &&
                Component::class.java.isAssignableFrom(it.parameterTypes[0]) &&
                it.parameterTypes[1] == Boolean::class.javaPrimitiveType
        }
        componentMethod?.invoke(source, text, false)
    }
}
