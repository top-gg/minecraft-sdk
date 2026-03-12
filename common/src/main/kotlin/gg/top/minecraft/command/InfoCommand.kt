package gg.top.minecraft.command

import gg.top.minecraft.Text
import gg.top.minecraft.platform.CommandContext
import gg.top.minecraft.platform.CommandHandler
import gg.top.minecraft.platform.PlatformAdapter

class InfoCommand(private val platformAdapter: PlatformAdapter) : CommandHandler {

    override fun execute(context: CommandContext): Boolean {
        context.sendMessage(buildString {
            appendLine(Text.success("Server Information"))
            appendLine(Text.label("Platform", platformAdapter.platformName))
            append(Text.label("Version", platformAdapter.serverVersion))
        })

        return true
    }
}
