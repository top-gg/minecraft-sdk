package gg.top.minecraft.platform

import java.nio.file.Path
import java.util.logging.Logger

interface PlatformAdapter {
    val onlinePlayerCount: Int
    val maxPlayerCount: Int
    val tps: Double
    val motd: String
    val serverVersion: String
    val platformName: String
    val configDir: Path
    val logger: Logger

    fun registerCommand(name: String, handler: CommandHandler)
    fun scheduleRepeating(task: () -> Unit, intervalTicks: Long)
    fun shutdown()
}
