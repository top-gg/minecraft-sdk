package gg.top.minecraft

import gg.top.minecraft.api.TopggVote
import gg.top.minecraft.api.TopggVoteListener
import gg.top.minecraft.api.TopggVotes
import gg.top.minecraft.auth.CredentialStore
import gg.top.minecraft.auth.Credentials
import gg.top.minecraft.config.TopggConfig
import gg.top.minecraft.platform.CommandContext
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertArrayEquals
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.net.InetAddress
import java.net.ServerSocket
import java.nio.file.Files
import java.nio.file.Path
import java.time.Instant
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import kotlin.io.path.writeText

private const val ALL_SCOPES = "user.projects.write project.information.write project.metrics.write"

class TopggPluginTest {
    @TempDir
    lateinit var dir: Path

    private val fake = FakeTopgg()
    private val platform by lazy { FakePlatform(dir) }
    private val plugin by lazy { TopggPlugin(platform) }
    private val log get() = platform.logger.messages

    @AfterEach
    fun close() {
        plugin.disable()
        fake.close()
    }

    private fun config(vararg lines: String) {
        Files.createDirectories(platform.configDir)
        platform.configDir.resolve(TopggConfig.FILE_NAME).writeText((listOf("api-url=${fake.apiUrl}") + lines).joinToString("\n"))
    }

    private fun store() = CredentialStore(platform.dataDir.resolve(CredentialStore.FILE_NAME))

    private fun linked(expiresIn: Long = 3600) =
        store().save(Credentials("0f8fad5b-d9cb-469f-a165-70867728950e", "p1", "at-1", System.currentTimeMillis() / 1000 + expiresIn, "rt-1", ALL_SCOPES))

    private fun command(vararg args: String): List<String> {
        val replies = mutableListOf<String>()
        plugin.command.execute(CommandContext("console", args.toList(), false) { replies.add(it) })
        return replies
    }

    /** Waits until every task queued on the plugin thread so far has run. */
    private fun drain(running: TopggPlugin.Running) {
        val done = CountDownLatch(1)
        plugin.submit(running) { done.countDown() }
        assertTrue(done.await(10, TimeUnit.SECONDS), "plugin thread is stuck")
    }

    private fun report(running: TopggPlugin.Running) {
        plugin.reportMetrics(running)
        platform.runMainThread()
        drain(running)
    }

    private fun waitFor(condition: () -> Boolean) {
        val deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(10)
        while (!condition()) {
            assertTrue(System.nanoTime() < deadline, "condition not met within 10 s")
            Thread.sleep(1)
        }
    }

    private fun vote(projectId: String, userName: String?) =
        TopggVote("808499215864008704", projectId, "1234567890123456789", null, userName, 1, Instant.EPOCH, Instant.EPOCH, null)

    @Test
    fun enableSurvivesBadConfigValue() {
        config("webhook-port=abc")

        plugin.enable()

        assertNull(plugin.running)
        assertTrue(log.any { it.contains("invalid webhook-port 'abc'") }, log.toString())
        assertEquals(listOf(Text.error("Top.gg failed to start. Check the server log.")), command("info"))
    }

    @Test
    fun enableLeavesCorruptCredentialsFileUntouched() {
        config()
        val file = platform.dataDir.resolve(CredentialStore.FILE_NAME)
        val garbage = "\\uZZZZ".toByteArray(Charsets.ISO_8859_1) + byteArrayOf(0, -1, -2)
        Files.createDirectories(platform.dataDir)
        Files.write(file, garbage)

        plugin.enable()

        assertNull(plugin.running)
        assertArrayEquals(garbage, Files.readAllBytes(file))
        assertTrue(log.any { it.startsWith("Could not read $file") }, log.toString())
        assertEquals(listOf(Text.error("Top.gg failed to start. Check the server log.")), command("info"))
    }

    @Test
    fun enableSurvivesTakenWebhookPort() {
        ServerSocket(0, 50, InetAddress.getByName("127.0.0.1")).use { taken ->
            config("webhook-enabled=true", "webhook-host=127.0.0.1", "webhook-port=${taken.localPort}", "webhook-secret=whsec_test")

            plugin.enable()

            assertNotNull(plugin.running)
            assertTrue(log.any { it.startsWith("Could not start the vote webhook on 127.0.0.1:${taken.localPort}") }, log.toString())
            assertTrue(log.contains("Not linked to top.gg. Run /topgg auth <code> with a setup code from top.gg."), log.toString())
        }
    }

    @Test
    fun commandsAfterDisableReplyStopping() {
        config()
        plugin.enable()
        plugin.disable()

        assertEquals(listOf(Text.error("Top.gg is stopping.")), command("info"))
    }

    @Test
    fun failureStreakWarnsOnceAndLogsRecovery() {
        config()
        linked()
        fake.reply(500)
        fake.reply(500)
        fake.reply(204)
        plugin.enable()
        val running = plugin.running ?: error("not enabled")

        repeat(3) { report(running) }

        assertEquals(List(3) { "PATCH /api/v1/projects/p1/metrics" }, fake.requests.map { it.line })
        assertEquals(1, log.count { it == "Could not report metrics to top.gg: HTTP 500" }, log.toString())
        assertEquals(1, log.count { it == "Reporting metrics to top.gg works again." }, log.toString())
        assertNull(plugin.lastReport?.error)
    }

    @Test
    fun reportGoesThroughMainThreadAndIsSkippedWhileOneIsPending() {
        config()
        linked()
        fake.reply(204)
        fake.reply(204)
        plugin.enable()
        val running = plugin.running ?: error("not enabled")

        plugin.reportMetrics(running)
        plugin.reportMetrics(running)
        drain(running)

        assertTrue(fake.requests.isEmpty())
        assertEquals(1, platform.mainThread.size)
        platform.runMainThread()
        drain(running)
        assertEquals(1, fake.requests.size)
        report(running)
        assertEquals(List(2) { "PATCH /api/v1/projects/p1/metrics" }, fake.requests.map { it.line })
    }

    @Test
    fun refreshInFlightAtDisableCompletesAndPersists() {
        config()
        linked(expiresIn = 0)
        plugin.enable()
        val running = plugin.running ?: error("not enabled")
        val refreshing = CountDownLatch(1)
        fake.reply(200, """{"access_token":"at-2","refresh_token":"rt-2","expires_in":3600,"token_type":"Bearer"}""") {
            refreshing.countDown()
            waitFor { running.session.stopping }
        }
        fake.reply(204)
        plugin.reportMetrics(running)
        platform.runMainThread()
        assertTrue(refreshing.await(10, TimeUnit.SECONDS), "no refresh started")
        command("unlink")

        plugin.disable()

        assertEquals(listOf("POST /api/v1/oauth2/token", "PATCH /api/v1/projects/p1/metrics"), fake.requests.map { it.line })
        assertEquals("rt-2", store().load()?.refreshToken)
        assertEquals("p1", store().load()?.projectId)
        assertFalse(log.contains("top.gg tasks did not finish within 25 seconds."), log.toString())
    }

    @Test
    fun reportQueuedAtDisableMakesNoRequest() {
        config()
        linked()
        plugin.enable()
        val running = plugin.running ?: error("not enabled")
        // Holds the plugin thread until disable starts, so the send waits in the queue.
        plugin.submit(running) { waitFor { running.session.stopping } }
        plugin.reportMetrics(running)
        platform.runMainThread()

        plugin.disable()

        assertTrue(fake.requests.isEmpty(), fake.requests.map { it.line }.toString())
        assertNull(plugin.lastReport)
    }

    @Test
    fun snapshotTakenBeforeUnlinkIsNotSent() {
        config()
        linked()
        fake.reply(200)
        plugin.enable()
        val running = plugin.running ?: error("not enabled")

        plugin.reportMetrics(running)
        running.session.unlink()
        platform.runMainThread()
        drain(running)

        assertEquals(listOf("POST /api/v1/oauth2/revoke"), fake.requests.map { it.line })
        assertNull(plugin.lastReport)
    }

    @Test
    fun votesForAnotherProjectAreDroppedAndLoggedOnce() {
        config()
        linked()
        plugin.enable()
        val running = plugin.running ?: error("not enabled")

        plugin.onVote(running, vote("803190510032756736", "Notch"))
        plugin.onVote(running, vote("803190510032756736", "Notch"))

        assertTrue(platform.mainThread.isEmpty())
        assertEquals(
            listOf("Ignoring top.gg votes for project 803190510032756736 because this server is linked to project p1."),
            log.filter { it.startsWith("Ignoring") },
        )
        assertFalse(log.any { it.contains("voted on top.gg") }, log.toString())
    }

    @Test
    fun voteIsLoggedWithoutControlCharsOrFormattingAndPublishedOnMainThread() {
        config()
        linked()
        plugin.enable()
        val received = mutableListOf<TopggVote>()
        val listener = TopggVoteListener { received.add(it) }
        TopggVotes.addListener(listener)
        try {
            val vote = vote("p1", "Notch\r\n[Server] §cfake\u0007\${jndi:x}")

            plugin.onVote(plugin.running ?: error("not enabled"), vote)

            assertTrue(log.contains("Notch[Server] fake{jndi:x} voted on top.gg."), log.toString())
            assertTrue(received.isEmpty())
            platform.runMainThread()
            assertEquals(listOf(vote), received)
        } finally {
            TopggVotes.removeListener(listener)
        }
    }
}
