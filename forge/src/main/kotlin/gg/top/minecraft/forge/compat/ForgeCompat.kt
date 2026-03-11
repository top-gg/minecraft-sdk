package gg.top.minecraft.forge.compat

import net.minecraft.commands.CommandSourceStack

interface ForgeCompat {
    fun sendSuccess(source: CommandSourceStack, msg: String)
}
