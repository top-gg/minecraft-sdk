package gg.top.minecraft.fabric

import net.minecraft.commands.CommandSourceStack
import net.minecraft.server.permissions.Permissions

internal fun CommandSourceStack.isAdmin() = permissions().hasPermission(Permissions.COMMANDS_ADMIN)
