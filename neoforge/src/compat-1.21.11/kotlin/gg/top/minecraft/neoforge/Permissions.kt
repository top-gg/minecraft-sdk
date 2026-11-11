package gg.top.minecraft.neoforge

import net.minecraft.commands.CommandSourceStack
import net.minecraft.commands.Commands
import java.util.function.Predicate

internal val isAdmin: Predicate<CommandSourceStack> = Commands.hasPermission(Commands.LEVEL_ADMINS)
