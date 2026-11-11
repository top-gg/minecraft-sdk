package gg.top.minecraft.webhook

import gg.top.minecraft.signWebhook
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

private const val SECRET = "whsec_test_secret"
private const val NOW = 1_800_000_000L

class WebhookSignatureTest {
    private val body = """{"type":"vote.create","data":{"id":"808499215864008704"}}""".toByteArray(Charsets.UTF_8)

    private fun header(timestamp: Long = NOW, secret: String = SECRET) = "t=$timestamp,v1=${signWebhook(secret, timestamp, body)}"

    @Test
    fun validSignatureVerifies() {
        assertTrue(WebhookSignature.verify(SECRET, header(), body, NOW))
    }

    @Test
    fun anyOfSeveralV1EntriesMayMatch() {
        val wrong = signWebhook("other-secret", NOW, body)
        val right = signWebhook(SECRET, NOW, body)

        assertTrue(WebhookSignature.verify(SECRET, "t=$NOW,v1=$wrong,v1=$right", body, NOW))
    }

    @Test
    fun tamperedBodyFails() {
        val tampered = """{"type":"vote.create","data":{"id":"808499215864008705"}}""".toByteArray(Charsets.UTF_8)

        assertFalse(WebhookSignature.verify(SECRET, header(), tampered, NOW))
    }

    @Test
    fun wrongSecretFails() {
        assertFalse(WebhookSignature.verify(SECRET, header(secret = "other-secret"), body, NOW))
    }

    @Test
    fun timestampsWithin300SecondsVerify() {
        assertTrue(WebhookSignature.verify(SECRET, header(NOW - 300), body, NOW))
        assertTrue(WebhookSignature.verify(SECRET, header(NOW + 300), body, NOW))
    }

    @Test
    fun timestamp301SecondsOldFails() {
        assertFalse(WebhookSignature.verify(SECRET, header(NOW - 301), body, NOW))
    }

    @Test
    fun timestamp301SecondsInTheFutureFails() {
        assertFalse(WebhookSignature.verify(SECRET, header(NOW + 301), body, NOW))
    }

    @Test
    fun headerWithoutTimestampFails() {
        assertFalse(WebhookSignature.verify(SECRET, "v1=${signWebhook(SECRET, NOW, body)}", body, NOW))
    }

    @Test
    fun headerWithoutV1Fails() {
        assertFalse(WebhookSignature.verify(SECRET, "t=$NOW", body, NOW))
    }

    @Test
    fun nonHexV1Fails() {
        assertFalse(WebhookSignature.verify(SECRET, "t=$NOW,v1=${"z".repeat(64)}", body, NOW))
    }

    @Test
    fun missingOrGarbageHeaderFails() {
        for (header in listOf(null, "", "garbage", "t=abc,v1=${signWebhook(SECRET, NOW, body)}")) {
            assertFalse(WebhookSignature.verify(SECRET, header, body, NOW), "'$header'")
        }
    }
}
