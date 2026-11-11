package gg.top.minecraft.bukkit

import gg.top.minecraft.TopggPlugin
import gg.top.minecraft.platform.CommandContext
import org.bukkit.command.Command
import org.bukkit.command.CommandSender
import org.bukkit.entity.Player
import org.bukkit.plugin.java.JavaPlugin

class TopggBukkit : JavaPlugin() {
    internal val topgg = TopggPlugin(BukkitPlatform(this))

    override fun onEnable() {
        server.scheduler.runTaskTimer(this, Runnable { topgg.tickTracker.tickStart() }, 1, 1)
        topgg.enable()
    }

    override fun onDisable() {
        topgg.disable()
    }

    override fun onCommand(sender: CommandSender, command: Command, label: String, args: Array<String>): Boolean {
        topgg.command.execute(CommandContext(sender.name, args.toList(), sender is Player, sender::sendMessage))
        return true
    }

    override fun onTabComplete(sender: CommandSender, command: Command, alias: String, args: Array<String>): List<String> =
        if (args.size == 1) topgg.command.subcommands.filter { it.startsWith(args[0], ignoreCase = true) } else emptyList()
}
