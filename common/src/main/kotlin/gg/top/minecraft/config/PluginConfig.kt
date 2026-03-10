package gg.top.minecraft.config

import java.nio.file.Files
import java.nio.file.Path
import java.util.Properties

data class PluginConfig(
    val apiKey: String,
    val apiBaseUrl: String,
    val httpPort: Int,
    val reportIntervalTicks: Long,
    val serverId: String,
) {
    companion object {
        private const val CONFIG_FILE = "topgg.properties"

        fun load(configDir: Path): PluginConfig {
            val configFile = configDir.resolve(CONFIG_FILE)

            if (!Files.exists(configFile)) {
                Files.createDirectories(configDir)
                writeDefaults(configFile)
            }

            val props = Properties().apply {
                Files.newInputStream(configFile).use { load(it) }
            }

            return PluginConfig(
                apiKey = props.getProperty("api-key", ""),
                apiBaseUrl = props.getProperty("api-base-url", "https://top.gg/api"),
                httpPort = props.getProperty("http-port", "8080").toInt(),
                reportIntervalTicks = props.getProperty("report-interval-ticks", "1200").toLong(),
                serverId = props.getProperty("server-id", ""),
            )
        }

        private fun writeDefaults(path: Path) {
            val defaults = """
                # Top.gg Minecraft Plugin Configuration

                # Your Top.gg API key
                api-key=

                # API base URL
                api-base-url=https://top.gg/api

                # Port for the built-in HTTP server
                http-port=8080

                # How often to report stats (in ticks, 1200 = 60 seconds)
                report-interval-ticks=1200

                # Your server ID on Top.gg
                server-id=
            """.trimIndent()

            path.toFile().writeText(defaults)
        }
    }
}
