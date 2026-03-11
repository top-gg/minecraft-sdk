package gg.top.minecraft.forge.compat

import net.minecraft.commands.CommandSourceStack
import net.minecraft.network.chat.Component

object ForgeCompatImpl : ForgeCompat {
    override fun sendSuccess(source: CommandSourceStack, msg: String) {
        source.sendSuccess({ Component.nullToEmpty(msg) }, false)
    }
}
