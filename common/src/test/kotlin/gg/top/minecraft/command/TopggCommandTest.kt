package gg.top.minecraft.command

import gg.top.minecraft.FakePlatform
import gg.top.minecraft.Text
import gg.top.minecraft.TopggPlugin
import gg.top.minecraft.metrics.ServerMetrics
import gg.top.minecraft.platform.CommandContext
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Path

class TopggCommandTest {
    @TempDir
    lateinit var dir: Path

    private val platform by lazy { FakePlatform(dir) }
    private val plugin by lazy { TopggPlugin(platform) }
    private val replies = mutableListOf<String>()

    @AfterEach
    fun close() = plugin.disable()

    private fun execute(vararg args: String): Boolean =
        plugin.command.execute(CommandContext("console", args.toList(), false) { replies.add(it) })

    @Test
    fun beforeEnableRepliesStillStarting() {
        assertTrue(execute("info"))

        assertEquals(listOf(Text.error("Top.gg is still starting.")), replies)
    }

    @Test
    fun authWithoutCodeRepliesUsage() {
        plugin.enable()

        assertTrue(execute("auth"))

        assertEquals(listOf(Text.error("Usage: /topgg auth <code>")), replies)
        assertTrue(platform.mainThread.isEmpty())
    }

    @Test
    fun unknownSubcommandRepliesWithSubcommands() {
        plugin.enable()

        assertFalse(execute("nope"))

        assertEquals(listOf(Text.error("Unknown subcommand: nope. Use auth, unlink, info, stats.")), replies)
    }

    @Test
    fun authFailureReplyArrivesOnMainThreadAndIsLogged() {
        plugin.enable()

        execute("auth", "not-a-valid-code!")

        assertEquals(listOf(Text.info("Linking this server to top.gg...")), replies)
        platform.runMainThread()
        val message = "That is not a valid setup code. Copy the code from top.gg and try again."
        assertEquals(listOf(Text.info("Linking this server to top.gg..."), Text.error(message)), replies)
        assertTrue(platform.logger.messages.contains(message), platform.logger.messages.toString())
    }

    @Test
    fun statsShowsMissingWorldHeightAsNa() {
        platform.metrics = ServerMetrics(playersOnline = 3, playersMax = 20, worldSizeX = 60_000)
        plugin.enable()

        execute("stats")

        assertTrue(replies.single().endsWith(Text.label("World size", "60000 x n/a")), replies.toString())
    }
}
