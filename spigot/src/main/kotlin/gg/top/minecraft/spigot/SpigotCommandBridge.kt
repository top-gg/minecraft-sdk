package gg.top.minecraft.spigot

import gg.top.minecraft.platform.CommandContext
import gg.top.minecraft.platform.CommandHandler
import org.bukkit.command.Command
import org.bukkit.command.CommandExecutor
import org.bukkit.command.CommandSender
import org.bukkit.entity.Player

class SpigotCommandBridge(private val handler: CommandHandler) : CommandExecutor {

    override fun onCommand(sender: CommandSender, command: Command, label: String, args: Array<out String>): Boolean {
        val context = CommandContext(
            senderName = sender.name,
            args = args.toList(),
            isPlayer = sender is Player,
            sendMessage = { sender.sendMessage(it) },
        )
        return handler.execute(context)
    }
}
