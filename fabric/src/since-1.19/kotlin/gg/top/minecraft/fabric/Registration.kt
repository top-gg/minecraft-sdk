package gg.top.minecraft.fabric

import com.mojang.brigadier.CommandDispatcher
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback
import net.minecraft.commands.CommandSourceStack
import net.minecraft.network.chat.Component

internal fun onRegisterCommands(register: (CommandDispatcher<CommandSourceStack>) -> Unit) =
    CommandRegistrationCallback.EVENT.register { dispatcher, _, _ -> register(dispatcher) }

internal fun literal(text: String): Component = Component.literal(text)
