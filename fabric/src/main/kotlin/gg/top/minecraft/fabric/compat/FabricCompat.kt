package gg.top.minecraft.fabric.compat

import net.minecraft.server.command.ServerCommandSource

interface FabricCompat {
    fun sendFeedback(source: ServerCommandSource, msg: String)
}
