package gg.top.minecraft.forge

import com.mojang.brigadier.CommandDispatcher
import com.mojang.brigadier.arguments.StringArgumentType
import gg.top.minecraft.Text
import gg.top.minecraft.TopggPlugin
import gg.top.minecraft.forge.compat.isAdmin
import gg.top.minecraft.forge.compat.registerEvents
import gg.top.minecraft.forge.compat.reply
import gg.top.minecraft.platform.CommandContext
import net.minecraft.commands.CommandSourceStack
import net.minecraft.commands.Commands
import net.minecraft.commands.SharedSuggestionProvider
import net.minecraft.server.MinecraftServer
import net.minecraft.server.level.ServerPlayer
import net.minecraftforge.api.distmarker.Dist
import net.minecraftforge.fml.common.Mod
import net.minecraftforge.fml.loading.FMLEnvironment

@Mod(TopggForgeMod.MOD_ID)
class TopggForgeMod {
    companion object {
        const val MOD_ID = "topgg"
    }

    private val adapter = ForgePlatformAdapter()
    private val plugin = adapter.plugin

    init {
        // Single-player and LAN worlds run an integrated server on the client, which the mod does not serve.
        if (FMLEnvironment.dist == Dist.DEDICATED_SERVER) registerEvents(this)
    }

    internal fun serverStarted(server: MinecraftServer) {
        adapter.server = server
        plugin.enable()
    }

    internal fun serverStopping() {
        plugin.disable()
    }

    internal fun tickStart() {
        plugin.tickTracker.tickStart()
    }

    internal fun tickEnd() {
        plugin.tickTracker.tickEnd()
    }

    internal fun registerCommands(dispatcher: CommandDispatcher<CommandSourceStack>) {
        dispatcher.register(
            Commands.literal(TopggPlugin.COMMAND_NAME)
                .requires { it.isAdmin() }
                .executes { execute(it.source, "") }
                .then(
                    Commands.argument("args", StringArgumentType.greedyString())
                        .suggests { _, builder ->
                            SharedSuggestionProvider.suggest(plugin.command.subcommands, builder)
                        }
                        .executes { execute(it.source, StringArgumentType.getString(it, "args")) },
                ),
        )
    }

    private fun execute(source: CommandSourceStack, args: String): Int {
        val isPlayer = source.entity is ServerPlayer
        val context = CommandContext(
            senderName = source.textName,
            args = args.split(' ').filter { it.isNotEmpty() },
            isPlayer = isPlayer,
            sendMessage = { source.reply(if (isPlayer) it else Text.strip(it)) },
        )
        return if (plugin.command.execute(context)) 1 else 0
    }
}
