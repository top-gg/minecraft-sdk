package gg.top.minecraft.neoforge

import com.mojang.brigadier.CommandDispatcher
import com.mojang.brigadier.arguments.StringArgumentType
import gg.top.minecraft.Text
import gg.top.minecraft.TopggPlugin
import gg.top.minecraft.platform.CommandContext
import gg.top.minecraft.platform.CommandHandler
import net.minecraft.commands.CommandSourceStack
import net.minecraft.commands.Commands
import net.minecraft.commands.SharedSuggestionProvider
import net.minecraft.network.chat.Component

/** Registers `/topgg [args...]` and hands the words to [CommandHandler]. */
internal fun registerTopggCommand(dispatcher: CommandDispatcher<CommandSourceStack>, handler: CommandHandler) {
    dispatcher.register(
        Commands.literal(TopggPlugin.COMMAND_NAME)
            .requires(isAdmin)
            .executes { execute(it.source, handler, "") }
            .then(
                Commands.argument("args", StringArgumentType.greedyString())
                    .suggests { _, builder -> SharedSuggestionProvider.suggest(handler.subcommands, builder) }
                    .executes { execute(it.source, handler, StringArgumentType.getString(it, "args")) },
            ),
    )
}

private fun execute(source: CommandSourceStack, handler: CommandHandler, args: String): Int {
    val isPlayer = source.player != null
    val context = CommandContext(
        senderName = source.textName,
        args = args.split(' ').filter(String::isNotEmpty),
        isPlayer = isPlayer,
        sendMessage = { message ->
            source.sendSuccess({ Component.literal(if (isPlayer) message else Text.strip(message)) }, false)
        },
    )
    return if (handler.execute(context)) 1 else 0
}
