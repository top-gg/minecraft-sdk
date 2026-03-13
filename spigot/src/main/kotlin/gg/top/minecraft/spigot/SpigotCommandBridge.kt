package gg.top.minecraft.spigot

import gg.top.minecraft.platform.CommandContext
import gg.top.minecraft.platform.CommandHandler
import org.bukkit.command.Command
import org.bukkit.command.CommandExecutor
import org.bukkit.command.CommandSender
import org.bukkit.command.TabCompleter
import org.bukkit.entity.Player

class SpigotCommandBridge(private val handler: CommandHandler) : CommandExecutor, TabCompleter {

    override fun onCommand(sender: CommandSender, command: Command, label: String, args: Array<out String>): Boolean {
        val context = CommandContext(
            senderName = sender.name,
            args = args.toList(),
            isPlayer = sender is Player,
            sendMessage = { sender.sendMessage(it) },
        )
        return handler.execute(context)
    }

    override fun onTabComplete(sender: CommandSender, command: Command, label: String, args: Array<out String>): List<String> {
        if (args.size == 1) {
            return handler.subcommands.filter { it.startsWith(args[0], ignoreCase = true) }
        }
        return emptyList()
    }
}
