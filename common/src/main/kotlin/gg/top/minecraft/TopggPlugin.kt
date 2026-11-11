package gg.top.minecraft

import gg.top.minecraft.api.TopggVote
import gg.top.minecraft.api.TopggVotes
import gg.top.minecraft.auth.CredentialStore
import gg.top.minecraft.auth.NotLinkedException
import gg.top.minecraft.auth.TopggSession
import gg.top.minecraft.command.TopggCommand
import gg.top.minecraft.config.TopggConfig
import gg.top.minecraft.metrics.ServerMetrics
import gg.top.minecraft.metrics.TickTracker
import gg.top.minecraft.platform.CommandHandler
import gg.top.minecraft.platform.PlatformAdapter
import gg.top.minecraft.topgg.TopggClient
import gg.top.minecraft.webhook.WebhookServer
import java.io.IOException
import java.util.concurrent.RejectedExecutionException
import java.util.concurrent.ScheduledThreadPoolExecutor
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean

/**
 * The platform-independent plugin. Call [enable] and [disable] on the main thread; network and disk work runs on
 * one background thread that never waits for the main thread.
 */
class TopggPlugin(private val platform: PlatformAdapter) {
    companion object {
        const val COMMAND_NAME = "topgg"
    }

    internal class Running(
        val config: TopggConfig,
        val client: TopggClient,
        val session: TopggSession,
        val executor: ScheduledThreadPoolExecutor,
    ) {
        /** True while a metrics snapshot is being collected or sent. */
        val reportPending = AtomicBoolean()
    }

    internal class Report(val atMillis: Long, val error: String?)

    val tickTracker = TickTracker()
    val command: CommandHandler = TopggCommand(this, platform)

    /** Null before [enable], after a failed [enable] and after [disable]. */
    @Volatile
    internal var running: Running? = null
        private set

    @Volatile
    internal var failed = false
        private set

    @Volatile
    internal var stopped = false
        private set

    @Volatile
    internal var lastReport: Report? = null
        private set

    private var webhook: WebhookServer? = null

    // Touched only on the executor thread.
    private var reportsFailing = false

    private val foreignVoteLogged = AtomicBoolean()

    private val logger get() = platform.logger

    fun enable() {
        stopped = false
        val configFile = platform.configDir.resolve(TopggConfig.FILE_NAME)
        val config: TopggConfig
        val client: TopggClient
        try {
            config = TopggConfig.load(platform.configDir)
            client = TopggClient(
                config.apiUrl,
                config.clientId,
                "topgg-minecraft/${platform.pluginVersion} (${platform.platformName}; ${platform.serverVersion})",
            )
        } catch (e: Exception) {
            return fail("Could not load $configFile (${e.message}). Fix it and restart the server.")
        }
        if (!config.apiUrl.startsWith("https://", ignoreCase = true)) {
            logger.warn("api-url ${config.apiUrl} does not use https, so tokens are sent unencrypted.")
        }

        val credentialsFile = platform.dataDir.resolve(CredentialStore.FILE_NAME)
        val session = try {
            TopggSession(client, CredentialStore(credentialsFile), logger)
        } catch (e: IOException) {
            client.shutdown()
            return fail("Could not read $credentialsFile (${e.message}). Fix or delete it and restart the server.")
        }

        val executor = ScheduledThreadPoolExecutor(1) { Thread(it, "Topgg").apply { isDaemon = true } }
        val running = Running(config, client, session, executor)
        this.running = running
        executor.scheduleWithFixedDelay(
            { reportMetrics(running) },
            config.metricsIntervalSeconds,
            config.metricsIntervalSeconds,
            TimeUnit.SECONDS,
        )
        startWebhook(running)

        logger.info(
            if (session.isLinked) {
                "Linked to top.gg project ${session.credentials?.projectId}."
            } else {
                "Not linked to top.gg. Run /topgg auth <code> with a setup code from top.gg."
            },
        )
    }

    fun disable() {
        stopped = true
        val running = running
        // First, so queued tasks make no request and the running one starts no token call.
        running?.session?.stopping = true
        webhook?.stop()
        webhook = null
        if (running == null) return
        this.running = null
        running.executor.queue.clear()
        running.executor.shutdown()
        // Never interrupted: a token call cut off after top.gg rotated the refresh token loses it. The wait outlasts
        // TopggClient's 20 s call timeout, so the running call ends and persists what it got.
        val finished = try {
            running.executor.awaitTermination(25, TimeUnit.SECONDS)
        } catch (e: InterruptedException) {
            Thread.currentThread().interrupt()
            false
        }
        if (!finished) logger.warn("top.gg tasks did not finish within 25 seconds.")
        running.client.shutdown()
    }

    /** Runs [task] on the plugin thread; ignored once the plugin is stopping. */
    internal fun submit(running: Running, task: () -> Unit) {
        try {
            running.executor.execute { if (!running.session.stopping) task() }
        } catch (e: RejectedExecutionException) {
            // Disabled.
        }
    }

    private fun fail(message: String) {
        failed = true
        logger.warn(message)
    }

    private fun startWebhook(running: Running) {
        val webhookConfig = running.config.webhook
        if (!webhookConfig.enabled) return
        if (webhookConfig.secret == null) {
            logger.warn("webhook-enabled is true but webhook-secret is not set, so the vote webhook stays off.")
            return
        }
        try {
            val server = WebhookServer(webhookConfig, logger) { onVote(running, it) }
            server.start()
            webhook = server
            logger.info("Receiving top.gg votes on ${webhookConfig.host}:${server.boundPort}${webhookConfig.path}.")
        } catch (e: Throwable) {
            // A LinkageError means the Java runtime lacks the jdk.httpserver module.
            if (e !is Exception && e !is LinkageError) throw e
            logger.warn("Could not start the vote webhook on ${webhookConfig.host}:${webhookConfig.port}: ${e.message}")
        }
    }

    internal fun onVote(running: Running, vote: TopggVote) {
        val linkedProject = running.session.credentials?.projectId
        if (linkedProject != null && vote.projectId != linkedProject) {
            if (foreignVoteLogged.compareAndSet(false, true)) {
                logger.info("Ignoring top.gg votes for project ${vote.projectId} because this server is linked to project $linkedProject.")
            }
            return
        }
        // Voters choose their name: control characters in it could forge log lines, and '$' could start a log4j lookup
        // on old Bukkit servers.
        val voter = Text.strip(vote.userName ?: "top.gg user ${vote.userId}").filterNot { it.isISOControl() || it == '$' }
        logger.info("$voter voted on top.gg.")
        platform.runOnMainThread {
            TopggVotes.publish(vote) { logger.warn("A top.gg vote listener failed.", it) }
        }
    }

    /**
     * Runs on the executor: the snapshot is taken on the main thread, which hands it to the executor without anyone
     * waiting. A tick is skipped while the previous report is collected or sent, so a slow send or a busy main thread
     * never queues snapshots behind it.
     */
    internal fun reportMetrics(running: Running) {
        if (!running.session.isLinked) return
        if (!running.reportPending.compareAndSet(false, true)) return
        try {
            platform.runOnMainThread {
                val metrics = runCatching { platform.collectMetrics() }
                submit(running) { sendMetrics(running, metrics) }
            }
        } catch (e: Throwable) {
            running.reportPending.set(false)
            recordReport(e)
        }
    }

    private fun sendMetrics(running: Running, metrics: Result<ServerMetrics>) {
        try {
            // An unlink may have run while the snapshot was taken.
            if (!running.session.isLinked) return
            val snapshot = metrics.getOrThrow()
            running.session.authorized { accessToken, projectId -> running.client.postMetrics(accessToken, projectId, snapshot) }
        } catch (e: Throwable) {
            return recordReport(e)
        } finally {
            running.reportPending.set(false)
        }
        recordReport(null)
    }

    private fun recordReport(error: Throwable?) {
        lastReport = Report(System.currentTimeMillis(), error?.let { it.message ?: it.javaClass.simpleName })
        if (error == null) {
            if (reportsFailing) logger.info("Reporting metrics to top.gg works again.")
            reportsFailing = false
        } else if (!reportsFailing) {
            reportsFailing = true
            val expected = error is IOException || error is NotLinkedException
            logger.warn("Could not report metrics to top.gg: ${lastReport?.error}", error.takeUnless { expected })
        }
    }
}
