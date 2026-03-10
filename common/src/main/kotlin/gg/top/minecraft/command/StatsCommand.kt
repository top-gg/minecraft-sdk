package gg.top.minecraft.command

import gg.top.minecraft.platform.CommandContext
import gg.top.minecraft.platform.CommandHandler
import gg.top.minecraft.stats.StatCollector

class StatsCommand(private val collector: StatCollector) : CommandHandler {

    override fun execute(context: CommandContext): Boolean {
        val stats = collector.collect()

        context.sendMessage("§6§l[Top.gg] §fServer Statistics:")
        context.sendMessage("§7Players: §f${stats.onlinePlayers}/${stats.maxPlayers}")
        context.sendMessage("§7TPS: §f${"%.2f".format(stats.tps)}")
        context.sendMessage("§7Version: §f${stats.serverVersion}")
        context.sendMessage("§7Platform: §f${stats.platform}")

        return true
    }
}
