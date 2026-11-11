package gg.top.minecraft.platform

import gg.top.minecraft.metrics.ServerMetrics
import java.nio.file.Path

/** What a loader module provides to [gg.top.minecraft.TopggPlugin]. */
interface PlatformAdapter {
    val platformName: String
    val serverVersion: String
    val pluginVersion: String
    val configDir: Path
    val dataDir: Path
    val logger: PlatformLogger

    /** Main thread only. */
    fun serverInfo(): ServerInfo

    /** Main thread only. */
    fun collectMetrics(): ServerMetrics

    /** Queues [task] on the server main thread; callable from any thread and never waits for the task. */
    fun runOnMainThread(task: Runnable)
}

interface PlatformLogger {
    fun info(message: String)
    fun warn(message: String, error: Throwable? = null)
}

/** [ip] is the configured server-ip, null or blank when unset. */
data class ServerInfo(val motd: String, val ip: String?, val port: Int)
