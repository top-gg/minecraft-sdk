package gg.top.minecraft.webhook

import java.security.MessageDigest
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec

/** Verifies `t=<unix>,v1=<hex>[,v1=<hex>...]` signatures: HMAC-SHA256 of "<t>." + body, keyed with the secret. */
object WebhookSignature {
    fun verify(secret: String, header: String?, body: ByteArray, nowSeconds: Long, toleranceSeconds: Long = 300): Boolean {
        if (header == null) return false
        var timestamp: String? = null
        val signatures = mutableListOf<String>()
        for (part in header.split(',')) {
            val value = part.substringAfter('=', "").trim()
            when (part.substringBefore('=').trim()) {
                "t" -> timestamp = value
                "v1" -> signatures.add(value.lowercase())
            }
        }
        val t = timestamp ?: return false
        val seconds = t.toLongOrNull() ?: return false
        if (seconds !in nowSeconds - toleranceSeconds..nowSeconds + toleranceSeconds) return false

        val mac = Mac.getInstance("HmacSHA256")
        mac.init(SecretKeySpec(secret.toByteArray(Charsets.UTF_8), "HmacSHA256"))
        mac.update("$t.".toByteArray(Charsets.UTF_8))
        val expected = mac.doFinal(body).joinToString("") { String.format("%02x", it.toInt() and 0xff) }.toByteArray(Charsets.US_ASCII)
        return signatures.any { MessageDigest.isEqual(expected, it.toByteArray(Charsets.US_ASCII)) }
    }
}
