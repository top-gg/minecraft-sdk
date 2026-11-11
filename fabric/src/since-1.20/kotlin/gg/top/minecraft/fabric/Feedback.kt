package gg.top.minecraft.fabric

import net.minecraft.commands.CommandSourceStack

internal fun CommandSourceStack.reply(text: String) = sendSuccess({ literal(text) }, false)
