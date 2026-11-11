package gg.top.minecraft.forge.compat

import net.minecraft.commands.CommandSourceStack
import net.minecraft.server.permissions.Permissions

internal fun CommandSourceStack.isAdmin() = permissions().hasPermission(Permissions.COMMANDS_ADMIN)
