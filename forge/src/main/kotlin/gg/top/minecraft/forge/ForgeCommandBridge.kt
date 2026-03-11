package gg.top.minecraft.forge

import gg.top.minecraft.forge.compat.ForgeCompatImpl
import net.minecraft.commands.CommandSourceStack

object ForgeCommandBridge {

    fun sendSuccessCompat(source: CommandSourceStack, msg: String) {
        ForgeCompatImpl.sendSuccess(source, msg)
    }
}
