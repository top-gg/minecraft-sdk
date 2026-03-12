package gg.top.minecraft.command

import gg.top.minecraft.Text
import gg.top.minecraft.platform.CommandContext
import gg.top.minecraft.platform.CommandHandler
import gg.top.minecraft.platform.PlatformAdapter

class TopggCommand(platform: PlatformAdapter) : CommandHandler {

    private val subcommands = mapOf(
        "stats" to StatsCommand(platform),
        "info" to InfoCommand(platform),
    )

    override fun execute(context: CommandContext): Boolean {
        val sub = context.args.firstOrNull()
        if (sub != null) {
            val handler = subcommands[sub]
            if (handler != null) {
                return handler.execute(context.copy(args = context.args.drop(1)))
            }
            context.sendMessage(Text.error("Unknown subcommand: $sub"))
            return false
        }

        // Default: show info
        return subcommands["info"]!!.execute(context)
    }
}
