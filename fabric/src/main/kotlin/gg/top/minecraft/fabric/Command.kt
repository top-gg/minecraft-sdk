package gg.top.minecraft.fabric

import com.mojang.brigadier.CommandDispatcher
import com.mojang.brigadier.arguments.StringArgumentType
import gg.top.minecraft.Text
import gg.top.minecraft.TopggPlugin
import gg.top.minecraft.platform.CommandContext
import gg.top.minecraft.platform.CommandHandler
import net.minecraft.commands.CommandSourceStack
import net.minecraft.commands.Commands
import net.minecraft.commands.SharedSuggestionProvider
import net.minecraft.server.level.ServerPlayer

/** `/topgg [args...]`, where the greedy args are split on spaces and passed to [handler]. */
internal fun registerTopggCommand(dispatcher: CommandDispatcher<CommandSourceStack>, handler: CommandHandler) {
    dispatcher.register(
        Commands.literal(TopggPlugin.COMMAND_NAME)
            .requires { it.isAdmin() }
            .executes { execute(it.source, handler, "") }
            .then(
                Commands.argument("args", StringArgumentType.greedyString())
                    .suggests { _, builder -> SharedSuggestionProvider.suggest(handler.subcommands, builder) }
                    .executes { execute(it.source, handler, StringArgumentType.getString(it, "args")) },
            ),
    )
}

private fun execute(source: CommandSourceStack, handler: CommandHandler, args: String): Int {
    val isPlayer = source.entity is ServerPlayer
    val context = CommandContext(source.textName, args.split(' ').filter(String::isNotEmpty), isPlayer) {
        source.reply(if (isPlayer) it else Text.strip(it))
    }
    return if (handler.execute(context)) 1 else 0
}
