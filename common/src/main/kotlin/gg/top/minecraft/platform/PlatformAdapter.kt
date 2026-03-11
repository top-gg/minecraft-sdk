package gg.top.minecraft.platform

import org.slf4j.Logger
import java.nio.file.Path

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
