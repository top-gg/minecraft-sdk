package gg.top.minecraft.webhook

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.fail
import java.time.Instant

class VotePayloadTest {
    private fun payload(
        type: String = "vote.create",
        createdAt: String = "2026-11-09T12:00:00+00:00",
        user: String = """{"id":"1234567890123456789","platform_id":"069a79f4-44e9-4726-a5be-fca90e38aaf5","name":"Notch","avatar_url":"https://example.com/a.png"}""",
    ) = """
        {"type":"$type","data":{
          "id":"808499215864008704","weight":2,
          "created_at":"$createdAt","expires_at":"2026-11-10T00:00:00+00:00",
          "project":{"id":"803190510032756736","type":"game_server","platform":"minecraft","platform_id":"0f8fad5b-d9cb-469f-a165-70867728950e"},
          "user":$user,
          "query":{"source":"spawn","ref":"abc"}
        }}
    """.trimIndent()

    @Test
    fun parsesEveryVoteCreateField() {
        val vote = VotePayload.parse(payload()) ?: fail("vote.create must parse")

        assertEquals("808499215864008704", vote.id)
        assertEquals("803190510032756736", vote.projectId)
        assertEquals("1234567890123456789", vote.userId)
        assertEquals("069a79f4-44e9-4726-a5be-fca90e38aaf5", vote.userPlatformId)
        assertEquals("Notch", vote.userName)
        assertEquals(2, vote.weight)
        assertEquals(Instant.parse("2026-11-09T12:00:00Z"), vote.createdAt)
        assertEquals(Instant.parse("2026-11-10T00:00:00Z"), vote.expiresAt)
        assertEquals(mapOf("source" to "spawn", "ref" to "abc"), vote.query)
    }

    @Test
    fun parsesZuluTimestamps() {
        val vote = VotePayload.parse(payload(createdAt = "2026-11-09T12:00:00Z")) ?: fail("vote.create must parse")

        assertEquals(Instant.parse("2026-11-09T12:00:00Z"), vote.createdAt)
    }

    @Test
    fun missingUserPlatformIdAndNameAreNull() {
        val vote = VotePayload.parse(payload(user = """{"id":"1234567890123456789","platform_id":null}""")) ?: fail("vote.create must parse")

        assertNull(vote.userPlatformId)
        assertNull(vote.userName)
    }

    @Test
    fun nullQueryIsEmpty() {
        val vote = VotePayload.parse(payload().replace(""""query":{"source":"spawn","ref":"abc"}""", """"query":null""")) ?: fail("vote.create must parse")

        assertEquals(emptyMap<String, String>(), vote.query)
    }

    @Test
    fun webhookTestIsNotAVote() {
        assertNull(VotePayload.parse(payload(type = "webhook.test")))
    }

    @Test
    fun unknownTypesAreNotVotes() {
        assertNull(VotePayload.parse(payload(type = "vote.delete")))
        assertNull(VotePayload.parse("""{"type":"some.future.event","data":{}}"""))
    }
}
