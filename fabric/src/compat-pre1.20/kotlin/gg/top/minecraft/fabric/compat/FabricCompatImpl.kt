package gg.top.minecraft.fabric.compat

import net.minecraft.server.command.ServerCommandSource
import net.minecraft.text.Text

object FabricCompatImpl : FabricCompat {
    override fun sendFeedback(source: ServerCommandSource, msg: String) {
        @Suppress("DEPRECATION")
        source.sendFeedback(Text.of(msg), false)
    }
}
