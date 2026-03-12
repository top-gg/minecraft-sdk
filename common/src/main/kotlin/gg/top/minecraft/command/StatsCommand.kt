package gg.top.minecraft.command

import gg.top.minecraft.Text
import gg.top.minecraft.platform.CommandContext
import gg.top.minecraft.platform.CommandHandler
import gg.top.minecraft.platform.PlatformAdapter

class StatsCommand(private val platformAdapter: PlatformAdapter) : CommandHandler {

    override fun execute(context: CommandContext): Boolean {
        val metrics = platformAdapter.metrics
        val uptimeFormatted = formatUptime(metrics.uptime)

        context.sendMessage(buildString {
            appendLine(Text.success("Server Metrics"))
            appendLine(Text.label("Players", "${metrics.onlinePlayers}/${metrics.maxPlayers}"))
            appendLine(Text.label("TPS", metrics.tps.toString()))
            appendLine(Text.label("MSPT", "${metrics.mspt}ms"))
            appendLine(Text.label("Uptime", uptimeFormatted))
            append(Text.label("World Size", "${metrics.currentWorldSize} chunks"))
        })

        return true
    }

    private fun formatUptime(ms: Long): String {
        val seconds = ms / 1000
        val days = seconds / 86400
        val hours = (seconds % 86400) / 3600
        val minutes = (seconds % 3600) / 60
        return buildString {
            if (days > 0) append("${days}d ")
            if (hours > 0) append("${hours}h ")
            append("${minutes}m")
        }
    }
}
