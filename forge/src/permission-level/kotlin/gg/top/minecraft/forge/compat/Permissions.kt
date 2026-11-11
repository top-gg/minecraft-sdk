package gg.top.minecraft.forge.compat

import net.minecraft.commands.CommandSourceStack

internal fun CommandSourceStack.isAdmin() = hasPermission(3)
