package gg.top.minecraft.fabric

import net.minecraft.commands.CommandSourceStack

internal fun CommandSourceStack.isAdmin() = hasPermission(3)
