package gg.top.minecraft.command

import gg.top.minecraft.config.PluginConfig
import gg.top.minecraft.platform.CommandContext
import gg.top.minecraft.platform.CommandHandler

class LinkCommand(private val config: PluginConfig) : CommandHandler {

    override fun execute(context: CommandContext): Boolean {
        if (config.serverId.isBlank()) {
            context.sendMessage("§c[Top.gg] Server ID is not configured.")
            return true
        }

        context.sendMessage("§6§l[Top.gg] §fVote for this server:")
        context.sendMessage("§a${config.apiBaseUrl}/servers/${config.serverId}/vote")

        return true
    }
}
