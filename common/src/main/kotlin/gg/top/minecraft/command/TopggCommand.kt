package gg.top.minecraft.command

import gg.top.minecraft.Text
import gg.top.minecraft.TopggPlugin
import gg.top.minecraft.auth.LinkException
import gg.top.minecraft.auth.resolveServerAddress
import gg.top.minecraft.platform.CommandContext
import gg.top.minecraft.platform.CommandHandler
import gg.top.minecraft.platform.PlatformAdapter
import java.io.IOException
import java.util.Locale

/** `/topgg [auth <code>|unlink|info|stats]`, executed on the main thread. */
class TopggCommand internal constructor(
    private val plugin: TopggPlugin,
    private val platform: PlatformAdapter,
) : CommandHandler {
    override val subcommands: List<String> = listOf("auth", "unlink", "info", "stats")

    override fun execute(context: CommandContext): Boolean {
        val running = plugin.running
        if (running == null) {
            val message = when {
                plugin.stopped -> "Top.gg is stopping."
                plugin.failed -> "Top.gg failed to start. Check the server log."
                else -> "Top.gg is still starting."
            }
            context.sendMessage(Text.error(message))
            return true
        }
        when (val sub = context.args.firstOrNull() ?: "info") {
            "auth" -> auth(context, running)
            "unlink" -> async(context, running) {
                if (running.session.unlink()) "Unlinked this server from top.gg." else "This server is not linked to top.gg."
            }
            "info" -> info(context, running)
            "stats" -> stats(context)
            else -> {
                context.sendMessage(Text.error("Unknown subcommand: $sub. Use ${subcommands.joinToString(", ")}."))
                return false
            }
        }
        return true
    }

    private fun auth(context: CommandContext, running: TopggPlugin.Running) {
        val code = context.args.getOrNull(1)
        if (code == null) {
            context.sendMessage(Text.error("Usage: /topgg auth <code>"))
            return
        }
        val server = platform.serverInfo()
        val address = resolveServerAddress(running.config.serverAddress, server.ip, server.port)
        context.sendMessage(Text.info("Linking this server to top.gg..."))
        async(context, running) {
            val result = running.session.link(code, server.motd, address)
            val host = result.address.host
            "Linked this server to top.gg project ${result.projectId}. " + when {
                result.addressError != null -> result.addressError
                host != null -> "Server address: $host:${result.address.port}."
                else -> "No public server address was found, so set it on top.gg."
            }
        }
    }

    /** Runs [action] on the plugin thread, logs its outcome and replies on the main thread. */
    private fun async(context: CommandContext, running: TopggPlugin.Running, action: () -> String) {
        plugin.submit(running) {
            val reply = try {
                val message = action()
                platform.logger.info(message)
                Text.success(message)
            } catch (e: Throwable) {
                val message = if (e is LinkException) e.message!! else "top.gg request failed: ${e.message ?: e.javaClass.simpleName}"
                platform.logger.warn(message, e.takeUnless { it is LinkException || it is IOException })
                Text.error(message)
            }
            platform.runOnMainThread { context.sendMessage(reply) }
        }
    }

    private fun info(context: CommandContext, running: TopggPlugin.Running) {
        val session = running.session
        val report = plugin.lastReport
        val lastReport = when {
            report == null -> "never"
            else -> {
                val ago = formatUptime((System.currentTimeMillis() - report.atMillis) / 1000)
                if (report.error == null) "$ago ago" else "failed $ago ago: ${report.error}"
            }
        }
        context.sendMessage(buildString {
            appendLine(Text.success("Server Information"))
            appendLine(Text.label("Platform", platform.platformName))
            appendLine(Text.label("Server version", platform.serverVersion))
            appendLine(Text.label("Plugin version", platform.pluginVersion))
            appendLine(Text.label("Status", if (session.isLinked) "linked" else "not linked, run /topgg auth <code>"))
            appendLine(Text.label("Project", session.credentials?.projectId ?: "none"))
            append(Text.label("Last report", lastReport))
        })
    }

    private fun stats(context: CommandContext) {
        val metrics = platform.collectMetrics()
        fun decimal(value: Double?) = value?.let { String.format(Locale.ROOT, "%.2f", it) } ?: "n/a"
        context.sendMessage(buildString {
            appendLine(Text.success("Server Metrics"))
            appendLine(Text.label("Players", "${metrics.playersOnline ?: "n/a"}/${metrics.playersMax ?: "n/a"}"))
            appendLine(Text.label("TPS", decimal(metrics.tickRate)))
            appendLine(Text.label("MSPT", decimal(metrics.tickDurationAvg)))
            appendLine(Text.label("Uptime", metrics.uptimeSeconds?.let(::formatUptime) ?: "n/a"))
            append(Text.label("World size", metrics.worldSizeX?.let { "$it x ${metrics.worldSizeY ?: "n/a"}" } ?: "n/a"))
        })
    }

    private fun formatUptime(seconds: Long): String {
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
