package gg.top.minecraft.auth

import gg.top.minecraft.FakeTopgg
import gg.top.minecraft.RecordingLogger
import gg.top.minecraft.parseJson
import gg.top.minecraft.topgg.TopggApiException
import gg.top.minecraft.topgg.TopggClient
import java.io.IOException
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNotEquals
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import org.junit.jupiter.api.fail
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Path
import java.util.UUID
import java.util.concurrent.atomic.AtomicReference
import kotlin.io.path.exists

private const val CLIENT_ID = "907616700175613952"
private const val CODE = "abcdefghijKLMNOP_1234-xyz"
private const val PROJECT_ID = "1234567890123456789"
private const val INSTALLATION_ID = "0f8fad5b-d9cb-469f-a165-70867728950e"
private const val ALL_SCOPES = "user.projects.write project.information.write project.metrics.write"

private fun token(access: String, refresh: String, scope: String = ALL_SCOPES) =
    """{"access_token":"$access","refresh_token":"$refresh","expires_in":3600,"scope":"$scope","token_type":"Bearer"}"""

class TopggSessionTest {
    @TempDir
    lateinit var dir: Path

    private val fake = FakeTopgg()
    private val client = TopggClient(fake.apiUrl, CLIENT_ID, "topgg-minecraft/test")
    private var now = 1_000_000L
    private val address = ServerAddress("play.example.com", 25570)

    private val file get() = dir.resolve(CredentialStore.FILE_NAME)

    private fun store() = CredentialStore(file)

    private fun session() = TopggSession(client, store(), RecordingLogger()) { now }

    private fun linked(expiresIn: Long = 3600) = Credentials(INSTALLATION_ID, "p1", "at-1", now + expiresIn, "rt-1", ALL_SCOPES)

    @AfterEach
    fun close() = fake.close()

    @Test
    fun linkExchangesThenCreatesThenPatchesAddress() {
        val onDiskAtCreate = AtomicReference<Credentials?>()
        val onDiskAtPatch = AtomicReference<Credentials?>()
        fake.reply(200, token("at-1", "rt-1"))
        fake.reply(201, """{"id":"$PROJECT_ID"}""") { onDiskAtCreate.set(store().load()) }
        fake.reply(200, "{}") { onDiskAtPatch.set(store().load()) }
        val session = session()

        val result = session.link(CODE, "My Server", address)

        assertEquals(LinkResult(PROJECT_ID, address, null), result)
        assertEquals(
            listOf("POST /api/v1/oauth2/token", "POST /api/v1/users/@me/projects", "PATCH /api/v1/projects/$PROJECT_ID"),
            fake.requests.map { it.line },
        )
        assertEquals(
            mapOf("grant_type" to "urn:topgg:params:oauth:grant-type:setup_code", "client_id" to CLIENT_ID, "code" to CODE),
            fake.requests[0].form(),
        )
        val saved = onDiskAtCreate.get() ?: fail("credentials were not on disk when createProject was served")
        assertEquals(Credentials(saved.installationId, null, "at-1", now + 3600, "rt-1", ALL_SCOPES), saved)
        assertEquals(saved.installationId, UUID.fromString(saved.installationId).toString())
        assertEquals("Bearer at-1", fake.requests[1].header("Authorization"))
        assertEquals(
            parseJson("""{"platform":"minecraft","type":"game_server","platform_id":"${saved.installationId}","name":"My Server"}"""),
            fake.requests[1].json(),
        )
        assertEquals("Bearer at-1", fake.requests[2].header("Authorization"))
        assertEquals(parseJson("""{"additional_data":{"minecraft_server":{"host":"play.example.com","port":25570}}}"""), fake.requests[2].json())
        assertEquals(PROJECT_ID, onDiskAtPatch.get()?.projectId, "projectId was not on disk when the PATCH was served")
        assertEquals(saved.copy(projectId = PROJECT_ID), store().load())
        assertTrue(session.isLinked)
    }

    private fun draftNameFor(motd: String): String {
        fake.reply(200, token("at-1", "rt-1"))
        fake.reply(201, """{"id":"$PROJECT_ID"}""")
        session().link(CODE, motd, ServerAddress(null, 25565))
        return fake.requests[1].json().get("name").asString
    }

    @Test
    fun draftNameStripsSectionSignCodesAndCollapsesWhitespace() {
        assertEquals("Top Server Name", draftNameFor("  §6§lTop§r   §aServer\t §x§f§f§0§0§0§0Name  "))
    }

    @Test
    fun draftNameUsesFirstLineOnly() {
        assertEquals("Line One", draftNameFor("§6  Line One  \n§7Line Two"))
    }

    @Test
    fun draftNameIsAtMost100Chars() {
        assertEquals("A".repeat(100), draftNameFor("A".repeat(150)))
    }

    @Test
    fun blankDraftNameBecomesMinecraftServer() {
        assertEquals("Minecraft Server", draftNameFor("  §a§l  "))
    }

    @Test
    fun linkSkipsPatchWithoutHost() {
        fake.reply(200, token("at-1", "rt-1"))
        fake.reply(201, """{"id":"$PROJECT_ID"}""")
        val noHost = ServerAddress(null, 25565)

        assertEquals(LinkResult(PROJECT_ID, noHost, null), session().link(CODE, "My Server", noHost))

        assertEquals(2, fake.requests.size)
        assertEquals(PROJECT_ID, store().load()?.projectId)
    }

    @Test
    fun linkSkipsPatchWithAddressErrorWithoutInformationScope() {
        fake.reply(200, token("at-1", "rt-1", "user.projects.write project.metrics.write"))
        fake.reply(201, """{"id":"$PROJECT_ID"}""")

        val result = session().link(CODE, "My Server", address)

        assertEquals(PROJECT_ID, result.projectId)
        assertNotNull(result.addressError)
        assertEquals(2, fake.requests.size)
        assertEquals(PROJECT_ID, store().load()?.projectId)
    }

    @Test
    fun patchFailureBecomesAddressError() {
        fake.reply(200, token("at-1", "rt-1"))
        fake.reply(201, """{"id":"$PROJECT_ID"}""")
        fake.reply(422, """{"title":"Unprocessable","detail":"host is not allowed","code":"INVALID_HOST"}""", "application/problem+json")
        val session = session()

        val result = session.link(CODE, "My Server", address)

        assertEquals(PROJECT_ID, result.projectId)
        assertNotNull(result.addressError)
        assertTrue(session.isLinked)
        assertEquals(PROJECT_ID, store().load()?.projectId)
    }

    @Test
    fun alreadyLinkedIsRejected() {
        store().save(linked())

        val error = assertThrows<LinkException> { session().link(CODE, "My Server", address) }

        assertEquals("This server is already linked to top.gg project p1. Run /topgg unlink first.", error.message)
        assertTrue(fake.requests.isEmpty())
    }

    @Test
    fun badCodeFormatIsRejectedWithoutRequest() {
        val session = session()

        for (code in listOf("", "short", "a".repeat(15), "a".repeat(257), "abcdefghijklmnop!", "abcdefgh ijklmnop", "abcdefghijklmnop§")) {
            assertThrows<LinkException>("'$code'") { session.link(code, "My Server", address) }
        }

        assertTrue(fake.requests.isEmpty())
    }

    @Test
    fun invalidGrantHasExactMessage() {
        fake.reply(400, """{"error":"invalid_grant","error_description":"Setup code expired."}""")

        val error = assertThrows<LinkException> { session().link(CODE, "My Server", address) }

        assertEquals("This code is invalid, expired or already used. Get a new one on top.gg.", error.message)
    }

    @Test
    fun invalidClientNamesClientId() {
        fake.reply(401, """{"error":"invalid_client"}""")

        val error = assertThrows<LinkException> { session().link(CODE, "My Server", address) }

        assertTrue(error.message!!.contains(CLIENT_ID), error.message)
    }

    @Test
    fun missingMetricsScopeRevokesAndFails() {
        fake.reply(200, token("at-1", "rt-1", "user.projects.write project.information.write"))
        fake.reply(200)

        val error = assertThrows<LinkException> { session().link(CODE, "My Server", address) }

        assertTrue(error.message!!.contains("project.metrics.write"), error.message)
        assertEquals(listOf("POST /api/v1/oauth2/token", "POST /api/v1/oauth2/revoke"), fake.requests.map { it.line })
        assertEquals(
            mapOf("token" to "rt-1", "token_type_hint" to "refresh_token", "client_id" to CLIENT_ID),
            fake.requests[1].form(),
        )
    }

    @Test
    fun alreadyListedRevokesAndDeletesCredentials() {
        fake.reply(200, token("at-1", "rt-1"))
        fake.reply(
            409,
            """{"title":"Conflict","detail":"This server is already listed.","code":"PROJECT_ALREADY_LISTED"}""",
            "application/problem+json",
        )
        fake.reply(200)
        val session = session()

        val error = assertThrows<LinkException> { session.link(CODE, "My Server", address) }

        assertEquals("This server is already listed on top.gg. Get a new code on top.gg and run /topgg auth <code> again.", error.message)
        assertEquals(
            listOf("POST /api/v1/oauth2/token", "POST /api/v1/users/@me/projects", "POST /api/v1/oauth2/revoke"),
            fake.requests.map { it.line },
        )
        assertEquals("rt-1", fake.requests[2].form()["token"])
        assertFalse(file.exists())
        assertFalse(session.isLinked)
    }

    @Test
    fun linkResumesStoredGrantWithoutExchange() {
        store().save(Credentials(INSTALLATION_ID, null, "at-old", now + 3600, "rt-old", ALL_SCOPES))
        fake.reply(200, """{"id":"$PROJECT_ID"}""")
        fake.reply(200, "{}")

        assertEquals(LinkResult(PROJECT_ID, address, null), session().link(CODE, "My Server", address))

        assertEquals(
            listOf("POST /api/v1/users/@me/projects", "PATCH /api/v1/projects/$PROJECT_ID"),
            fake.requests.map { it.line },
        )
        assertEquals("Bearer at-old", fake.requests[0].header("Authorization"))
        assertEquals(INSTALLATION_ID, fake.requests[0].json().get("platform_id").asString)
        assertEquals(Credentials(INSTALLATION_ID, PROJECT_ID, "at-old", now + 3600, "rt-old", ALL_SCOPES), store().load())
    }

    private fun assertFreshExchangeUsedNewInstallationId(exchangeIndex: Int) {
        assertEquals("urn:topgg:params:oauth:grant-type:setup_code", fake.requests[exchangeIndex].form()["grant_type"])
        assertEquals(CODE, fake.requests[exchangeIndex].form()["code"])
        val platformId = fake.requests[exchangeIndex + 1].json().get("platform_id").asString
        assertNotEquals(INSTALLATION_ID, platformId)
        assertEquals(platformId, UUID.fromString(platformId).toString())
        assertEquals(Credentials(platformId, PROJECT_ID, "at-2", now + 3600, "rt-2", ALL_SCOPES), store().load())
    }

    @Test
    fun deadStoredGrantFallsBackToExchangeWithNewInstallationId() {
        store().save(Credentials(INSTALLATION_ID, null, "at-old", now + 30, "rt-old", ALL_SCOPES))
        fake.reply(400, """{"error":"invalid_grant"}""")
        fake.reply(200, token("at-2", "rt-2"))
        fake.reply(201, """{"id":"$PROJECT_ID"}""")
        fake.reply(200, "{}")

        assertEquals(LinkResult(PROJECT_ID, address, null), session().link(CODE, "My Server", address))

        assertEquals(
            listOf(
                "POST /api/v1/oauth2/token",
                "POST /api/v1/oauth2/token",
                "POST /api/v1/users/@me/projects",
                "PATCH /api/v1/projects/$PROJECT_ID",
            ),
            fake.requests.map { it.line },
        )
        assertEquals("rt-old", fake.requests[0].form()["refresh_token"])
        assertFreshExchangeUsedNewInstallationId(1)
    }

    @Test
    fun alreadyListedResumeFallsBackToExchangeWithNewInstallationId() {
        store().save(Credentials(INSTALLATION_ID, null, "at-old", now + 3600, "rt-old", ALL_SCOPES))
        fake.reply(
            409,
            """{"title":"Conflict","detail":"This server is already listed.","code":"PROJECT_ALREADY_LISTED"}""",
            "application/problem+json",
        )
        fake.reply(200)
        fake.reply(200, token("at-2", "rt-2"))
        fake.reply(201, """{"id":"$PROJECT_ID"}""")
        fake.reply(200, "{}")

        assertEquals(LinkResult(PROJECT_ID, address, null), session().link(CODE, "My Server", address))

        assertEquals(
            listOf(
                "POST /api/v1/users/@me/projects",
                "POST /api/v1/oauth2/revoke",
                "POST /api/v1/oauth2/token",
                "POST /api/v1/users/@me/projects",
                "PATCH /api/v1/projects/$PROJECT_ID",
            ),
            fake.requests.map { it.line },
        )
        assertEquals(INSTALLATION_ID, fake.requests[0].json().get("platform_id").asString)
        assertEquals("rt-old", fake.requests[1].form()["token"])
        assertFreshExchangeUsedNewInstallationId(2)
    }

    @Test
    fun transientResumeFailureKeepsHalfGrant() {
        val half = Credentials(INSTALLATION_ID, null, "at-old", now + 3600, "rt-old", ALL_SCOPES)
        for (status in listOf(408, 429, 503)) {
            store().save(half)
            fake.reply(status)

            assertEquals(status, assertThrows<TopggApiException> { session().link(CODE, "My Server", address) }.status)
            assertEquals(half, store().load())
        }
        assertEquals(List(3) { "POST /api/v1/users/@me/projects" }, fake.requests.map { it.line })
    }

    @Test
    fun stoppingSessionStartsNoTokenCallAndKeepsCredentials() {
        val half = Credentials(INSTALLATION_ID, null, "at-old", now + 30, "rt-old", ALL_SCOPES)
        store().save(half)

        val resume = assertThrows<IOException> { session().apply { stopping = true }.link(CODE, "My Server", address) }
        assertEquals("Top.gg is stopping.", resume.message)
        assertEquals(half, store().load())

        store().delete()
        val exchange = assertThrows<IOException> { session().apply { stopping = true }.link(CODE, "My Server", address) }
        assertEquals("Top.gg is stopping.", exchange.message)
        assertTrue(fake.requests.isEmpty())
    }

    @Test
    fun revokedGrantDuringAddressPatchAsksForRelink() {
        fake.reply(200, token("at-1", "rt-1"))
        fake.reply(201, """{"id":"$PROJECT_ID"}""")
        fake.reply(401, """{"title":"Unauthorized"}""", "application/problem+json")
        fake.reply(400, """{"error":"invalid_grant"}""")
        val session = session()

        val error = assertThrows<LinkException> { session.link(CODE, "My Server", address) }

        assertEquals("top.gg authorization was revoked. Run /topgg auth <code> to link this server again.", error.message)
        assertFalse(session.isLinked)
        assertFalse(file.exists())
    }

    @Test
    fun refreshWithoutScopeOrExpiryKeepsScopeAndRefreshesNextTime() {
        store().save(linked(expiresIn = 30))
        fake.reply(200, """{"access_token":"at-2","refresh_token":"rt-2","token_type":"Bearer"}""")

        assertEquals("at-2", session().authorized { accessToken, _ -> accessToken })

        assertEquals(Credentials(INSTALLATION_ID, "p1", "at-2", now, "rt-2", ALL_SCOPES), store().load())
    }

    @Test
    fun unlinkRevokesAndDeletesCredentials() {
        store().save(linked())
        fake.reply(200)
        val session = session()

        assertTrue(session.unlink())

        assertEquals(listOf("POST /api/v1/oauth2/revoke"), fake.requests.map { it.line })
        assertEquals(
            mapOf("token" to "rt-1", "token_type_hint" to "refresh_token", "client_id" to CLIENT_ID),
            fake.requests[0].form(),
        )
        assertFalse(file.exists())
        assertFalse(session.isLinked)
    }

    @Test
    fun linkAfterUnlinkUsesNewInstallationId() {
        store().save(linked())
        fake.reply(200)
        fake.reply(200, token("at-2", "rt-2"))
        fake.reply(201, """{"id":"$PROJECT_ID"}""")
        val session = session()

        session.unlink()
        session.link(CODE, "My Server", ServerAddress(null, 25565))

        val platformId = fake.requests[2].json().get("platform_id").asString
        assertNotEquals(INSTALLATION_ID, platformId)
        assertEquals(platformId, UUID.fromString(platformId).toString())
        assertEquals(platformId, store().load()?.installationId)
    }

    @Test
    fun authorizedUsesValidTokenWithoutRefresh() {
        store().save(linked(expiresIn = 120))

        assertEquals("at-1 p1", session().authorized { accessToken, projectId -> "$accessToken $projectId" })

        assertTrue(fake.requests.isEmpty())
    }

    @Test
    fun authorizedRefreshesTokenExpiringWithin60Seconds() {
        store().save(linked(expiresIn = 30))
        fake.reply(200, token("at-2", "rt-2"))

        assertEquals("at-2 p1", session().authorized { accessToken, projectId -> "$accessToken $projectId" })

        assertEquals(listOf("POST /api/v1/oauth2/token"), fake.requests.map { it.line })
        assertEquals(
            mapOf("grant_type" to "refresh_token", "client_id" to CLIENT_ID, "refresh_token" to "rt-1"),
            fake.requests[0].form(),
        )
        assertEquals(Credentials(INSTALLATION_ID, "p1", "at-2", now + 3600, "rt-2", ALL_SCOPES), store().load())
    }

    @Test
    fun authorizedRefreshesAndRetriesOnceAfter401() {
        store().save(linked())
        fake.reply(200, token("at-2", "rt-2"))
        val tokens = mutableListOf<String>()

        val result = session().authorized { accessToken, _ ->
            tokens.add(accessToken)
            if (tokens.size == 1) throw TopggApiException(401, null, "HTTP 401")
            "done"
        }

        assertEquals("done", result)
        assertEquals(listOf("at-1", "at-2"), tokens)
        assertEquals(1, fake.requests.size)
    }

    @Test
    fun authorizedRetriesOnlyOnce() {
        store().save(linked())
        fake.reply(200, token("at-2", "rt-2"))
        var calls = 0

        val error = assertThrows<TopggApiException> {
            session().authorized<Unit> { _, _ ->
                calls++
                throw TopggApiException(401, null, "HTTP 401")
            }
        }

        assertEquals(401, error.status)
        assertEquals(2, calls)
        assertEquals(1, fake.requests.size)
    }

    @Test
    fun authorizedPersistsRotatedTokensBeforeBlockRuns() {
        store().save(linked(expiresIn = 30))
        fake.reply(200, token("at-2", "rt-2"))

        val onDisk = session().authorized { _, _ -> store().load() }

        assertEquals("at-2", onDisk?.accessToken)
        assertEquals("rt-2", onDisk?.refreshToken)
    }

    @Test
    fun revokedRefreshDeletesCredentialsAndRequiresRelink() {
        store().save(linked(expiresIn = 30))
        fake.reply(400, """{"error":"invalid_grant"}""")
        val session = session()
        var blockRan = false

        val error = assertThrows<NotLinkedException> { session.authorized { _, _ -> blockRan = true } }

        assertEquals("top.gg authorization was revoked. Run /topgg auth <code> to link this server again.", error.message)
        assertFalse(blockRan)
        assertFalse(file.exists())
        assertFalse(session.isLinked)
    }

    @Test
    fun authorizedWithoutLinkThrowsNotLinked() {
        assertThrows<NotLinkedException> { session().authorized { _, _ -> Unit } }

        assertTrue(fake.requests.isEmpty())
    }
}
