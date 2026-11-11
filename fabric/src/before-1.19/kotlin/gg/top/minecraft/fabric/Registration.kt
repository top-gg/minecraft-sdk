package gg.top.minecraft.fabric

import com.mojang.brigadier.CommandDispatcher
import net.fabricmc.fabric.api.command.v1.CommandRegistrationCallback
import net.minecraft.commands.CommandSourceStack
import net.minecraft.network.chat.Component
import net.minecraft.network.chat.TextComponent

internal fun onRegisterCommands(register: (CommandDispatcher<CommandSourceStack>) -> Unit) =
    CommandRegistrationCallback.EVENT.register { dispatcher, _ -> register(dispatcher) }

internal fun literal(text: String): Component = TextComponent(text)
