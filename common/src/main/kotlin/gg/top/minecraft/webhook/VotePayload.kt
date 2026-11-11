package gg.top.minecraft.webhook

import com.google.gson.JsonObject
import com.google.gson.JsonParser
import gg.top.minecraft.api.TopggVote
import gg.top.minecraft.requireString
import gg.top.minecraft.string
import java.time.Instant
import java.time.OffsetDateTime

object VotePayload {
    /** Returns the vote of a `vote.create` delivery, null for any other type. Malformed bodies throw. */
    fun parse(body: String): TopggVote? = parse(JsonParser.parseString(body).asJsonObject)

    internal fun parse(json: JsonObject): TopggVote? {
        if (json.string("type") != "vote.create") return null
        val data = json.getAsJsonObject("data")
        val user = data.getAsJsonObject("user")
        val query = data.get("query")?.takeIf { it.isJsonObject }?.asJsonObject?.entrySet()
            ?.filter { it.value.isJsonPrimitive && it.value.asJsonPrimitive.isString }
            ?.associate { it.key to it.value.asString }
        return TopggVote(
            data.requireString("id"),
            data.getAsJsonObject("project").requireString("id"),
            user.requireString("id"),
            user.string("platform_id"),
            user.string("name"),
            data.get("weight").asInt,
            instant(data.requireString("created_at")),
            instant(data.requireString("expires_at")),
            query,
        )
    }

    private fun instant(text: String): Instant = OffsetDateTime.parse(text).toInstant()
}
