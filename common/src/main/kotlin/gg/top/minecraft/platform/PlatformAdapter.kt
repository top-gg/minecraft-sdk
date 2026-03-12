package gg.top.minecraft.platform

import gg.top.minecraft.api.models.ServerMetrics
import org.slf4j.Logger
import java.nio.file.Path

interface PlatformAdapter {
    val metrics: ServerMetrics
    val serverVersion: String
    val platformName: String
    val configDir: Path
    val logger: Logger

    fun registerCommand(name: String, handler: CommandHandler)
    fun scheduleRepeating(task: () -> Unit, intervalTicks: Long)
    fun shutdown()
}
