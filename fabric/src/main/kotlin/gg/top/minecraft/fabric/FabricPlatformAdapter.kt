package gg.top.minecraft.fabric

import gg.top.minecraft.api.models.ServerMetrics
import gg.top.minecraft.platform.CommandHandler
import gg.top.minecraft.platform.PlatformAdapter
import net.minecraft.server.MinecraftServer
import org.slf4j.Logger
import org.slf4j.LoggerFactory
import java.io.File
import java.nio.file.Path

class FabricPlatformAdapter(private val server: MinecraftServer) : PlatformAdapter {

    private val startTime = System.currentTimeMillis()

    override val metrics: ServerMetrics
        get() {
            val tickTimes = getTickTimes()
            val mspt = if (tickTimes.isNotEmpty()) (tickTimes.average() / 1_000_000.0).toLong() else 50L
            val tps = if (mspt > 0) (1000L / mspt).coerceAtMost(20L) else 20L
            return ServerMetrics(
                onlinePlayers = server.currentPlayerCount,
                maxPlayers = server.maxPlayerCount,
                uptime = System.currentTimeMillis() - startTime,
                tps = tps,
                mspt = mspt,
                currentWorldSize = server.worlds.sumOf { it.chunkManager.loadedChunkCount.toLong() },
            )
        }

    override val serverVersion: String
        get() = server.version

    override val platformName: String
        get() = "Fabric"

    override val configDir: Path
        get() = getRunDirectory().resolve("config").resolve("topgg")

    override val logger: Logger
        get() = LoggerFactory.getLogger("Topgg")

    override fun registerCommand(name: String, handler: CommandHandler) {
        FabricCommandBridge.register(server, name, handler)
    }

    override fun scheduleRepeating(task: () -> Unit, intervalTicks: Long) {
        val thread = Thread({
            while (!Thread.currentThread().isInterrupted) {
                try {
                    Thread.sleep(intervalTicks * 50)
                    task()
                } catch (_: InterruptedException) {
                    break
                }
            }
        }, "Topgg-Reporter")
        thread.isDaemon = true
        thread.start()
    }

    override fun shutdown() {
        // Daemon threads will stop on server shutdown
    }

    private fun getTickTimes(): LongArray {
        // Yarn mapping name varies across versions: tickTimes, averageTickTimes, etc.
        return try {
            val field = server.javaClass.fields.firstOrNull { it.type == LongArray::class.java }
                ?: server.javaClass.declaredFields.firstOrNull { it.type == LongArray::class.java }
            field?.isAccessible = true
            field?.get(server) as? LongArray ?: LongArray(0)
        } catch (_: Exception) {
            LongArray(0)
        }
    }

    private fun getRunDirectory(): Path {
        // runDirectory returns Path in 1.21.4+ but File in older versions
        return try {
            val method = server.javaClass.methods.first { it.name == "getRunDirectory" || it.name == "method_24307" }
            when (val result = method.invoke(server)) {
                is Path -> result
                is File -> result.toPath()
                else -> Path.of(".")
            }
        } catch (_: Exception) {
            Path.of(".")
        }
    }
}
