package gg.top.minecraft.auth

import gg.top.minecraft.Text
import gg.top.minecraft.platform.PlatformLogger
import gg.top.minecraft.topgg.TokenResponse
import gg.top.minecraft.topgg.TopggApiException
import gg.top.minecraft.topgg.TopggClient
import java.io.IOException
import java.util.UUID

class LinkException(message: String, cause: Throwable? = null) : Exception(message, cause)

class NotLinkedException(message: String) : Exception(message)

private val SETUP_CODE = Regex("^[A-Za-z0-9_-]{16,256}$")
private val WHITESPACE = Regex("\\s+")
private val REQUIRED_SCOPES = listOf("user.projects.write", "project.metrics.write")
private const val INFORMATION_SCOPE = "project.information.write"
private const val NOT_LINKED = "This server is not linked to top.gg. Run /topgg auth <code> first."
private const val STOPPING = "Top.gg is stopping."

/** The server's top.gg grant: links with a setup code, refreshes tokens and keeps the credentials file current. */
class TopggSession(
    private val client: TopggClient,
    private val store: CredentialStore,
    private val logger: PlatformLogger,
    private val clock: () -> Long = { System.currentTimeMillis() / 1000 },
) {
    @Volatile
    var credentials: Credentials? = store.load()
        private set

    val isLinked: Boolean get() = credentials.let { it?.projectId != null && it.refreshToken != null }

    /**
     * Set when the plugin stops: the server may exit before a token call started now ends, and one cut off after
     * top.gg rotated the refresh token loses it. So no refresh or exchange starts once this is set.
     */
    @Volatile
    var stopping = false

    @Synchronized
    fun link(code: String, motd: String, address: ServerAddress): LinkResult {
        val stored = credentials
        if (isLinked) throw LinkException("This server is already linked to top.gg project ${stored?.projectId}. Run /topgg unlink first.")
        if (!SETUP_CODE.matches(code)) throw LinkException("That is not a valid setup code. Copy the code from top.gg and try again.")

        val name = draftName(motd)
        // A grant without a project means an earlier link stopped after the exchange; replaying createProject finishes it.
        val resumed = if (stored?.refreshToken == null) null else try {
            createDraft(stored.installationId, name)
        } catch (e: Exception) {
            if (e !is NotLinkedException && (e !is TopggApiException || e.status >= 500 || e.status == 408 || e.status == 429)) throw e
            // The half grant is dead or its draft cannot be finished. It may own a draft on top.gg, so the supplied
            // code starts over under a new installation id.
            unlink()
            null
        }
        val projectId = resumed ?: run {
            val token = exchange(code)
            val installationId = credentials?.installationId ?: UUID.randomUUID().toString()
            save(Credentials(installationId, null, token.accessToken, clock() + token.expiresIn, token.refreshToken, token.scope))
            try {
                createDraft(installationId, name)
            } catch (e: TopggApiException) {
                if (e.status != 409 || e.code != "PROJECT_ALREADY_LISTED") throw e
                unlink()
                throw LinkException("This server is already listed on top.gg. Get a new code on top.gg and run /topgg auth <code> again.", e)
            }
        }

        val host = address.host
        val addressError = when {
            host == null -> null
            INFORMATION_SCOPE !in scopes(credentials?.scope) ->
                "The setup code does not grant $INFORMATION_SCOPE, so the server address was not set."
            else -> try {
                authorized { accessToken, id -> client.updateServerAddress(accessToken, id, host, address.port) }
                null
            } catch (e: IOException) {
                "Could not set the server address: ${e.message}"
            } catch (e: NotLinkedException) {
                throw LinkException(e.message!!, e)
            }
        }
        return LinkResult(projectId, address, addressError)
    }

    /** Revokes the grant and deletes the credentials, so the next link uses a new installation id. */
    @Synchronized
    fun unlink(): Boolean {
        val current = credentials ?: return false
        val wasLinked = isLinked
        current.refreshToken?.let(::revokeQuietly)
        forget()
        return wasLinked
    }

    /** Runs [block] with a valid access token, refreshing it first when needed and once more after a 401. */
    @Synchronized
    fun <T> authorized(block: (accessToken: String, projectId: String) -> T): T {
        val projectId = credentials?.takeIf { isLinked }?.projectId ?: throw NotLinkedException(NOT_LINKED)
        return withAccessToken { block(it, projectId) }
    }

    private fun <T> withAccessToken(block: (String) -> T): T {
        val current = credentials ?: throw NotLinkedException(NOT_LINKED)
        val accessToken = current.accessToken?.takeIf { current.accessTokenExpiresAt - clock() > 60 }
            ?: return block(refresh(current))
        return try {
            block(accessToken)
        } catch (e: TopggApiException) {
            if (e.status != 401) throw e
            block(refresh(current))
        }
    }

    /** Returns the new access token. The rotated tokens are in memory and on disk before this returns. */
    private fun refresh(current: Credentials): String {
        if (stopping) throw IOException(STOPPING)
        val token = try {
            client.refreshToken(current.refreshToken ?: throw NotLinkedException(NOT_LINKED))
        } catch (e: TopggApiException) {
            if (e.code != "invalid_grant") throw e
            forget()
            throw NotLinkedException("top.gg authorization was revoked. Run /topgg auth <code> to link this server again.")
        }
        val rotated = current.copy(
            accessToken = token.accessToken,
            accessTokenExpiresAt = clock() + token.expiresIn,
            refreshToken = token.refreshToken,
            scope = token.scope ?: current.scope,
        )
        credentials = rotated
        try {
            store.save(rotated)
        } catch (e: IOException) {
            logger.warn("Could not save the refreshed top.gg tokens: ${e.message}. Linking breaks after a restart unless saving succeeds.")
        }
        return token.accessToken
    }

    private fun exchange(code: String): TokenResponse {
        if (stopping) throw IOException(STOPPING)
        val token = try {
            client.exchangeSetupCode(code)
        } catch (e: TopggApiException) {
            when (e.code) {
                "invalid_grant" -> throw LinkException("This code is invalid, expired or already used. Get a new one on top.gg.", e)
                "invalid_client" -> throw LinkException("top.gg does not accept client-id ${client.clientId}. Check client-id in the config.", e)
                else -> throw e
            }
        }
        val missing = REQUIRED_SCOPES - scopes(token.scope)
        if (missing.isNotEmpty()) {
            revokeQuietly(token.refreshToken)
            throw LinkException("The setup code is missing the scopes ${missing.joinToString(", ")}. Create a new code with them on top.gg.")
        }
        return token
    }

    private fun createDraft(installationId: String, name: String): String {
        val projectId = withAccessToken { client.createProject(it, installationId, name) }
        save(credentials!!.copy(projectId = projectId))
        return projectId
    }

    private fun save(new: Credentials) {
        credentials = new
        store.save(new)
    }

    private fun forget() {
        credentials = null
        store.delete()
    }

    private fun revokeQuietly(refreshToken: String) {
        try {
            client.revokeToken(refreshToken)
        } catch (e: IOException) {
            logger.warn("Could not revoke the top.gg grant: ${e.message}")
        }
    }
}

private fun scopes(scope: String?): Set<String> = scope.orEmpty().split(' ').filter { it.isNotEmpty() }.toSet()

private fun draftName(motd: String): String =
    Text.strip(motd.lineSequence().first()).replace(WHITESPACE, " ").trim().take(100).trimEnd().ifEmpty { "Minecraft Server" }
