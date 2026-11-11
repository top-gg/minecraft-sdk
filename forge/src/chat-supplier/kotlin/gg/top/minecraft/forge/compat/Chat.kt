package gg.top.minecraft.forge.compat

import net.minecraft.commands.CommandSourceStack
import net.minecraft.network.chat.Component

internal fun CommandSourceStack.reply(message: String) = sendSuccess({ Component.nullToEmpty(message) }, false)
