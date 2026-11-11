package gg.top.minecraft.config

import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.attribute.PosixFilePermissions
import java.util.Properties

data class TopggConfig(
    val apiUrl: String,
    val clientId: String,
    val metricsIntervalSeconds: Long,
    val serverAddress: String?,
    val webhook: WebhookConfig,
) {
    companion object {
        const val FILE_NAME = "config.properties"

        /** Reads [FILE_NAME] from [configDir], writing the commented template first when it is missing. */
        fun load(configDir: Path): TopggConfig {
            Files.createDirectories(configDir)
            val file = configDir.resolve(FILE_NAME)
            if (Files.notExists(file)) {
                val template = TopggConfig::class.java.getResourceAsStream("/gg/top/minecraft/config.properties")!!.use { it.readBytes() }
                // The file holds webhook-secret, so only the owner may read it.
                val ownerOnly = if ("posix" in file.fileSystem.supportedFileAttributeViews()) {
                    arrayOf(PosixFilePermissions.asFileAttribute(PosixFilePermissions.fromString("rw-------")))
                } else {
                    emptyArray()
                }
                Files.write(Files.createFile(file, *ownerOnly), template)
            }
            val properties = Properties()
            Files.newBufferedReader(file, Charsets.UTF_8).use { properties.load(it) }

            fun value(key: String): String? = properties.getProperty(key)?.trim()?.ifEmpty { null }
            fun <T : Any> parsed(key: String, parse: (String) -> T?): T? =
                value(key)?.let { parse(it) ?: throw IllegalArgumentException("invalid $key '$it'") }

            return TopggConfig(
                apiUrl = value("api-url") ?: "https://top.gg/api/v1",
                clientId = value("client-id") ?: "907616700175613952",
                metricsIntervalSeconds = maxOf(30L, parsed("metrics-interval", String::toLongOrNull) ?: 60L),
                serverAddress = value("server-address"),
                webhook = WebhookConfig(
                    enabled = parsed("webhook-enabled") { it.lowercase().toBooleanStrictOrNull() } ?: false,
                    host = value("webhook-host") ?: "127.0.0.1",
                    port = parsed("webhook-port", String::toIntOrNull) ?: 8080,
                    path = value("webhook-path")?.let { if (it.startsWith("/")) it else "/$it" } ?: "/webhook",
                    secret = value("webhook-secret"),
                ),
            )
        }
    }
}
