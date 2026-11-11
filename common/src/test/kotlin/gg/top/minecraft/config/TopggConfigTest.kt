package gg.top.minecraft.config

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Assumptions.assumeTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.nio.file.FileSystems
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.attribute.PosixFilePermissions
import java.util.Properties
import kotlin.io.path.isRegularFile
import kotlin.io.path.readLines
import kotlin.io.path.writeText

class TopggConfigTest {
    @TempDir
    lateinit var dir: Path

    private val defaults = TopggConfig(
        apiUrl = "https://top.gg/api/v1",
        clientId = "907616700175613952",
        metricsIntervalSeconds = 60,
        serverAddress = null,
        webhook = WebhookConfig(enabled = false, host = "127.0.0.1", port = 8080, path = "/webhook", secret = null),
    )

    private fun write(vararg lines: String) = dir.resolve(TopggConfig.FILE_NAME).writeText(lines.joinToString("\n"))

    @Test
    fun firstLoadWritesCommentedTemplateAndReturnsDefaults() {
        val configDir = dir.resolve("config").resolve("topgg")

        assertEquals(defaults, TopggConfig.load(configDir))

        val file = configDir.resolve(TopggConfig.FILE_NAME)
        assertTrue(file.isRegularFile())
        val active = Properties().apply { Files.newBufferedReader(file, Charsets.UTF_8).use { load(it) } }
        assertTrue(active.isEmpty, "template must not set any key: $active")
        val commented = file.readLines().map { it.trim() }
            .filter { it.startsWith("#") || it.startsWith("!") }
            .map { it.trimStart('#', '!', ' ') }
        val documented = mapOf(
            "api-url" to "https://top.gg/api/v1",
            "client-id" to "907616700175613952",
            "metrics-interval" to "60",
            "server-address" to "",
            "webhook-enabled" to "false",
            "webhook-host" to "127.0.0.1",
            "webhook-port" to "8080",
            "webhook-path" to "/webhook",
            "webhook-secret" to "",
        )
        for ((key, default) in documented) {
            assertTrue(commented.any { it.startsWith(key) && it.contains(default) }, "commented $key with default '$default'")
        }
    }

    @Test
    fun overridesApply() {
        write(
            "api-url=http://127.0.0.1:9000/api/v1",
            "client-id=123456789012345678",
            "metrics-interval=120",
            "server-address=play.example.com:25570",
            "webhook-enabled=true",
            "webhook-host=127.0.0.1",
            "webhook-port=9090",
            "webhook-path=/votes",
            "webhook-secret=s3cret",
        )

        assertEquals(
            TopggConfig(
                apiUrl = "http://127.0.0.1:9000/api/v1",
                clientId = "123456789012345678",
                metricsIntervalSeconds = 120,
                serverAddress = "play.example.com:25570",
                webhook = WebhookConfig(enabled = true, host = "127.0.0.1", port = 9090, path = "/votes", secret = "s3cret"),
            ),
            TopggConfig.load(dir),
        )
    }

    @Test
    fun blankValuesFallBackToDefaults() {
        //   survives Properties parsing, so these values are whitespace rather than empty.
        write(
            "api-url=\\u0020\\u0020",
            "client-id=",
            "metrics-interval=\\u0020",
            "server-address=",
            "webhook-enabled=",
            "webhook-host=\\u0020",
            "webhook-port=",
            "webhook-path=",
            "webhook-secret=\\u0020",
        )

        assertEquals(defaults, TopggConfig.load(dir))
    }

    @Test
    fun metricsIntervalIsClampedTo30Seconds() {
        write("metrics-interval=5")

        assertEquals(30L, TopggConfig.load(dir).metricsIntervalSeconds)
    }

    @Test
    fun templateIsOwnerOnlyOnPosix() {
        assumeTrue(FileSystems.getDefault().supportedFileAttributeViews().contains("posix"))

        TopggConfig.load(dir)

        assertEquals(PosixFilePermissions.fromString("rw-------"), Files.getPosixFilePermissions(dir.resolve(TopggConfig.FILE_NAME)))
    }

    @Test
    fun booleansIgnoreCase() {
        write("webhook-enabled=TRUE")
        assertTrue(TopggConfig.load(dir).webhook.enabled)

        write("webhook-enabled=False")
        assertFalse(TopggConfig.load(dir).webhook.enabled)
    }

    @Test
    fun webhookPathGetsLeadingSlash() {
        write("webhook-path=votes")

        assertEquals("/votes", TopggConfig.load(dir).webhook.path)
    }
}
