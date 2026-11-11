package gg.top.minecraft.topgg

import gg.top.minecraft.FakeTopgg
import gg.top.minecraft.metrics.ServerMetrics
import gg.top.minecraft.parseJson
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import java.io.IOException

private const val CLIENT_ID = "907616700175613952"
private const val USER_AGENT = "topgg-minecraft/1.2.3 (Test; 1.21.11)"
private const val CODE = "setup_code-ABCDEFGHIJ0123456789"
private const val ACCESS_TOKEN = "access-token-SECRET"
private const val REFRESH_TOKEN = "refresh-token-SECRET"
private const val PROJECT_ID = "1234567890123456789"
private const val SCOPES = "user.projects.write project.information.write project.metrics.write"
private const val TOKEN_JSON =
    """{"access_token":"at-1","refresh_token":"rt-1","expires_in":3600,"scope":"$SCOPES","token_type":"Bearer"}"""

class TopggClientTest {
    private val fake = FakeTopgg()
    private val client = TopggClient(fake.apiUrl, CLIENT_ID, USER_AGENT)

    @AfterEach
    fun close() = fake.close()

    @Test
    fun exchangeSetupCodePostsSetupCodeGrant() {
        fake.reply(200, TOKEN_JSON)

        assertEquals(TokenResponse("at-1", "rt-1", 3600, SCOPES), client.exchangeSetupCode(CODE))

        val request = fake.requests.single()
        assertEquals("POST /api/v1/oauth2/token", request.line)
        assertEquals("application/x-www-form-urlencoded", request.contentType)
        assertEquals(
            mapOf("grant_type" to "urn:topgg:params:oauth:grant-type:setup_code", "client_id" to CLIENT_ID, "code" to CODE),
            request.form(),
        )
    }

    @Test
    fun refreshTokenPostsRefreshGrant() {
        fake.reply(200, TOKEN_JSON)

        assertEquals(TokenResponse("at-1", "rt-1", 3600, SCOPES), client.refreshToken(REFRESH_TOKEN))

        val request = fake.requests.single()
        assertEquals("POST /api/v1/oauth2/token", request.line)
        assertEquals("application/x-www-form-urlencoded", request.contentType)
        assertEquals(
            mapOf("grant_type" to "refresh_token", "client_id" to CLIENT_ID, "refresh_token" to REFRESH_TOKEN),
            request.form(),
        )
    }

    @Test
    fun revokeTokenPostsRevocation() {
        fake.reply(200)

        client.revokeToken(REFRESH_TOKEN)

        val request = fake.requests.single()
        assertEquals("POST /api/v1/oauth2/revoke", request.line)
        assertEquals("application/x-www-form-urlencoded", request.contentType)
        assertEquals(
            mapOf("token" to REFRESH_TOKEN, "token_type_hint" to "refresh_token", "client_id" to CLIENT_ID),
            request.form(),
        )
    }

    @Test
    fun createProjectPostsDraftAndReturnsIdOn201() {
        fake.reply(201, """{"id":"$PROJECT_ID","name":"My Server"}""")

        assertEquals(PROJECT_ID, client.createProject(ACCESS_TOKEN, "0f8fad5b-d9cb-469f-a165-70867728950e", "My Server"))

        val request = fake.requests.single()
        assertEquals("POST /api/v1/users/@me/projects", request.line)
        assertEquals("application/json", request.contentType)
        assertEquals("Bearer $ACCESS_TOKEN", request.header("Authorization"))
        assertEquals(
            parseJson("""{"platform":"minecraft","type":"game_server","platform_id":"0f8fad5b-d9cb-469f-a165-70867728950e","name":"My Server"}"""),
            request.json(),
        )
    }

    @Test
    fun createProjectReturnsIdOn200WithoutNumberConversion() {
        // A 19-digit id does not fit a double; an unquoted id proves it is never read through a number.
        fake.reply(200, """{"id":$PROJECT_ID}""")

        assertEquals(PROJECT_ID, client.createProject(ACCESS_TOKEN, "installation", "My Server"))
    }

    @Test
    fun createProjectRejectsNonNumericOrEmptyId() {
        fake.reply(201, """{"id":"1/metrics"}""")
        fake.reply(201, """{"id":""}""")

        repeat(2) {
            val error = assertThrows<IOException> { client.createProject(ACCESS_TOKEN, "installation", "My Server") }
            assertEquals("Unexpected response from top.gg", error.message)
        }
    }

    @Test
    fun updateServerAddressPatchesHostAndPort() {
        fake.reply(200, "{}")

        client.updateServerAddress(ACCESS_TOKEN, PROJECT_ID, "play.example.com", 25570)

        val request = fake.requests.single()
        assertEquals("PATCH /api/v1/projects/$PROJECT_ID", request.line)
        assertEquals("application/json", request.contentType)
        assertEquals("Bearer $ACCESS_TOKEN", request.header("Authorization"))
        assertEquals(parseJson("""{"additional_data":{"minecraft_server":{"host":"play.example.com","port":25570}}}"""), request.json())
    }

    @Test
    fun postMetricsPatchesSnakeCaseMetrics() {
        fake.reply(204)

        client.postMetrics(
            ACCESS_TOKEN,
            PROJECT_ID,
            ServerMetrics(
                playersOnline = 12,
                playersMax = 100,
                uptimeSeconds = 3600,
                tickRate = 19.5,
                tickDurationAvg = 12.25,
                worldSizeX = 60_000,
                worldSizeY = 59_999,
            ),
        )

        val request = fake.requests.single()
        assertEquals("PATCH /api/v1/projects/$PROJECT_ID/metrics", request.line)
        assertEquals("application/json", request.contentType)
        assertEquals("Bearer $ACCESS_TOKEN", request.header("Authorization"))
        assertEquals(
            parseJson(
                """{"players_online":12,"players_max":100,"uptime_seconds":3600,"tick_rate":19.5,""" +
                    """"tick_duration_avg":12.25,"world_size_x":60000,"world_size_y":59999}""",
            ),
            request.json(),
        )
    }

    @Test
    fun postMetricsOmitsNulls() {
        fake.reply(204)

        client.postMetrics(ACCESS_TOKEN, PROJECT_ID, ServerMetrics(playersOnline = 3, playersMax = 20, uptimeSeconds = 10))

        assertEquals(parseJson("""{"players_online":3,"players_max":20,"uptime_seconds":10}"""), fake.requests.single().json())
    }

    @Test
    fun postMetricsRaisesPlayersMaxToPlayersOnline() {
        fake.reply(204)

        client.postMetrics(ACCESS_TOKEN, PROJECT_ID, ServerMetrics(playersOnline = 25, playersMax = 20))

        assertEquals(parseJson("""{"players_online":25,"players_max":25}"""), fake.requests.single().json())
    }

    @Test
    fun postMetricsRoundsDoublesToTwoDecimals() {
        fake.reply(204)

        client.postMetrics(ACCESS_TOKEN, PROJECT_ID, ServerMetrics(tickRate = 19.98765, tickDurationAvg = 12.344))

        assertEquals(parseJson("""{"tick_rate":19.99,"tick_duration_avg":12.34}"""), fake.requests.single().json())
    }

    @Test
    fun everyRequestSendsUserAgent() {
        fake.reply(200, TOKEN_JSON)
        fake.reply(200, TOKEN_JSON)
        fake.reply(200)
        fake.reply(201, """{"id":"$PROJECT_ID"}""")
        fake.reply(200, "{}")
        fake.reply(204)

        client.exchangeSetupCode(CODE)
        client.refreshToken(REFRESH_TOKEN)
        client.revokeToken(REFRESH_TOKEN)
        client.createProject(ACCESS_TOKEN, "installation", "My Server")
        client.updateServerAddress(ACCESS_TOKEN, PROJECT_ID, "play.example.com", 25570)
        client.postMetrics(ACCESS_TOKEN, PROJECT_ID, ServerMetrics(playersOnline = 1, playersMax = 20))

        assertEquals(List(6) { USER_AGENT }, fake.requests.map { it.header("User-Agent") })
    }

    @Test
    fun problemJsonMapsToApiException() {
        fake.reply(
            409,
            """{"title":"Conflict","detail":"This server is already listed on top.gg.","code":"PROJECT_ALREADY_LISTED"}""",
            "application/problem+json",
        )

        val error = assertThrows<TopggApiException> { client.createProject(ACCESS_TOKEN, "installation", "My Server") }

        assertEquals(409, error.status)
        assertEquals("PROJECT_ALREADY_LISTED", error.code)
        assertEquals("This server is already listed on top.gg.", error.message)
    }

    @Test
    fun problemJsonWithoutDetailUsesTitle() {
        fake.reply(403, """{"title":"Missing scope","code":"MISSING_SCOPE"}""", "application/problem+json")

        val error = assertThrows<TopggApiException> { client.updateServerAddress(ACCESS_TOKEN, PROJECT_ID, "play.example.com", 25565) }

        assertEquals(403, error.status)
        assertEquals("MISSING_SCOPE", error.code)
        assertEquals("Missing scope", error.message)
    }

    @Test
    fun oauthErrorMapsToApiException() {
        fake.reply(400, """{"error":"invalid_grant"}""")

        val error = assertThrows<TopggApiException> { client.exchangeSetupCode(CODE) }

        assertEquals(400, error.status)
        assertEquals("invalid_grant", error.code)
        assertEquals("HTTP 400", error.message)
    }

    @Test
    fun oauthErrorDescriptionBecomesMessage() {
        fake.reply(401, """{"error":"invalid_client","error_description":"Unknown client."}""")

        val error = assertThrows<TopggApiException> { client.refreshToken(REFRESH_TOKEN) }

        assertEquals(401, error.status)
        assertEquals("invalid_client", error.code)
        assertEquals("Unknown client.", error.message)
    }

    @Test
    fun errorMessagesNeverContainSecrets() {
        // The bodies echo the secrets; only the documented fields may reach the message, so a plain-text body gives "HTTP <status>".
        fake.reply(500, "rejected $CODE", "text/plain")
        fake.reply(502, "rejected $REFRESH_TOKEN", "text/plain")
        fake.reply(500, "rejected $ACCESS_TOKEN", "text/plain")

        val errors = listOf(
            assertThrows<TopggApiException> { client.exchangeSetupCode(CODE) },
            assertThrows<TopggApiException> { client.refreshToken(REFRESH_TOKEN) },
            assertThrows<TopggApiException> { client.createProject(ACCESS_TOKEN, "installation", "My Server") },
        )

        assertEquals(listOf("HTTP 500", "HTTP 502", "HTTP 500"), errors.map { it.message })
        for (error in errors) {
            assertNull(error.code)
            for (secret in listOf(CODE, REFRESH_TOKEN, ACCESS_TOKEN)) {
                assertFalse(error.toString().contains(secret), "$error leaks $secret")
            }
        }
    }

    @Test
    fun refreshResponseWithoutScopeOrExpiryParses() {
        fake.reply(200, """{"access_token":"at-1","refresh_token":"rt-1","token_type":"Bearer"}""")

        assertEquals(TokenResponse("at-1", "rt-1", 0, null), client.refreshToken(REFRESH_TOKEN))
    }

    @Test
    fun redirectIsAnErrorAndNotFollowed() {
        fake.reply(307, headers = mapOf("Location" to "${fake.apiUrl}/elsewhere"))

        val error = assertThrows<TopggApiException> { client.refreshToken(REFRESH_TOKEN) }

        assertEquals(307, error.status)
        assertEquals(1, fake.requests.size)
    }

    @Test
    fun unavailableWithRetryAfterZeroIsNotReplayed() {
        fake.reply(503, headers = mapOf("Retry-After" to "0"))

        val error = assertThrows<TopggApiException> { client.refreshToken(REFRESH_TOKEN) }

        assertEquals(503, error.status)
        assertEquals(1, fake.requests.size)
    }

    @Test
    fun projectIdIsOnePathSegment() {
        fake.reply(200, "{}")

        client.updateServerAddress(ACCESS_TOKEN, "1/metrics", "play.example.com", 25570)

        assertEquals("PATCH /api/v1/projects/1%2Fmetrics", fake.requests.single().line)
    }

    @Test
    fun droppedConnectionIsAttemptedOnce() {
        // The first call leaves a pooled connection; OkHttp replays requests that fail on a reused connection unless retries are off.
        fake.reply(200, TOKEN_JSON)
        fake.dropConnection()
        client.exchangeSetupCode(CODE)

        assertThrows<IOException> { client.exchangeSetupCode(CODE) }

        assertEquals(2, fake.requests.size)
    }
}
