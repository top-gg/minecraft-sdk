package gg.top.minecraft.topgg

import com.google.gson.JsonObject
import com.google.gson.JsonParseException
import com.google.gson.JsonParser
import gg.top.minecraft.metrics.ServerMetrics
import gg.top.minecraft.requireString
import gg.top.minecraft.string
import okhttp3.FormBody
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.IOException
import java.util.concurrent.TimeUnit

private val JSON = "application/json".toMediaType()

/** Blocking top.gg API client. Every non-2xx answer throws [TopggApiException]. */
class TopggClient(apiUrl: String, val clientId: String, private val userAgent: String) {
    private val baseUrl = apiUrl.toHttpUrl()
    private val http = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .writeTimeout(20, TimeUnit.SECONDS)
        // Below the 25 s TopggPlugin.disable waits, so an in-flight refresh ends before the plugin gives up on it.
        .callTimeout(20, TimeUnit.SECONDS)
        // A sent request must never be replayed silently: refresh tokens rotate on use. A redirect would also resend the
        // setup code or refresh token to another URL, so a 3xx is an error.
        .retryOnConnectionFailure(false)
        .followRedirects(false)
        .followSslRedirects(false)
        // OkHttp replays a request answered by 503 with Retry-After: 0.
        .addNetworkInterceptor { chain ->
            val response = chain.proceed(chain.request())
            if (response.code == 503) response.newBuilder().removeHeader("Retry-After").build() else response
        }
        .build()

    fun exchangeSetupCode(code: String): TokenResponse = token(
        FormBody.Builder()
            .add("grant_type", "urn:topgg:params:oauth:grant-type:setup_code")
            .add("client_id", clientId)
            .add("code", code)
            .build(),
    )

    fun refreshToken(refreshToken: String): TokenResponse = token(
        FormBody.Builder()
            .add("grant_type", "refresh_token")
            .add("client_id", clientId)
            .add("refresh_token", refreshToken)
            .build(),
    )

    fun revokeToken(refreshToken: String) {
        val form = FormBody.Builder()
            .add("token", refreshToken)
            .add("token_type_hint", "refresh_token")
            .add("client_id", clientId)
            .build()
        call(request("oauth2", "revoke").post(form))
    }

    /** Creates the draft project and returns its id. */
    fun createProject(accessToken: String, platformId: String, name: String): String {
        val body = JsonObject().apply {
            addProperty("platform", "minecraft")
            addProperty("type", "game_server")
            addProperty("platform_id", platformId)
            addProperty("name", name)
        }
        // The id becomes a URL path segment, so only accept the numeric snowflakes top.gg issues.
        return parse(call(api(accessToken, "users", "@me", "projects").post(json(body)))) { json ->
            json.requireString("id").also { id -> if (id.isEmpty() || !id.all { it in '0'..'9' }) throw JsonParseException("Bad id") }
        }
    }

    fun updateServerAddress(accessToken: String, projectId: String, host: String, port: Int) {
        val server = JsonObject().apply {
            addProperty("host", host)
            addProperty("port", port)
        }
        val data = JsonObject().apply { add("minecraft_server", server) }
        val body = JsonObject().apply { add("additional_data", data) }
        call(api(accessToken, "projects", projectId).patch(json(body)))
    }

    fun postMetrics(accessToken: String, projectId: String, metrics: ServerMetrics) {
        val online = metrics.playersOnline
        val fields = listOf(
            "players_online" to online,
            "players_max" to metrics.playersMax?.let { if (online != null) maxOf(it, online) else it },
            "uptime_seconds" to metrics.uptimeSeconds,
            "tick_rate" to metrics.tickRate?.let(::round2),
            "tick_duration_avg" to metrics.tickDurationAvg?.let(::round2),
            "world_size_x" to metrics.worldSizeX,
            "world_size_y" to metrics.worldSizeY,
        )
        val body = JsonObject()
        for ((name, value) in fields) if (value != null) body.addProperty(name, value)
        call(api(accessToken, "projects", projectId, "metrics").patch(json(body)))
    }

    /** Stops OkHttp's dispatcher threads and closes pooled connections. */
    fun shutdown() {
        http.dispatcher.executorService.shutdown()
        http.connectionPool.evictAll()
    }

    // A refresh may omit scope (unchanged) and expires_in; throwing here would drop tokens the server already rotated.
    private fun token(form: FormBody): TokenResponse = parse(call(request("oauth2", "token").post(form))) {
        TokenResponse(it.requireString("access_token"), it.requireString("refresh_token"), it.string("expires_in")?.toLongOrNull() ?: 0, it.string("scope"))
    }

    private fun request(vararg segments: String): Request.Builder {
        val url = baseUrl.newBuilder()
        for (segment in segments) url.addPathSegment(segment)
        return Request.Builder().url(url.build()).header("User-Agent", userAgent)
    }

    private fun api(accessToken: String, vararg segments: String): Request.Builder =
        request(*segments).header("Authorization", "Bearer $accessToken")

    private fun json(body: JsonObject): RequestBody = body.toString().toRequestBody(JSON)

    private fun call(request: Request.Builder): String = http.newCall(request.build()).execute().use { response ->
        val body = response.body!!.string()
        if (!response.isSuccessful) throw apiError(response.code, body)
        body
    }

    // The message comes only from the documented fields, so echoed secrets in other parts of the body never leak.
    private fun apiError(status: Int, body: String): TopggApiException {
        val json = try {
            JsonParser.parseString(body) as? JsonObject
        } catch (e: JsonParseException) {
            null
        }
        val code = json?.string("code") ?: json?.string("error")
        val message = json?.string("detail") ?: json?.string("title") ?: json?.string("error_description") ?: "HTTP $status"
        return TopggApiException(status, code, message)
    }

    private fun <T> parse(body: String, read: (JsonObject) -> T): T = try {
        read(JsonParser.parseString(body).asJsonObject)
    } catch (e: RuntimeException) {
        // No cause: Gson messages may quote the body, which can hold tokens.
        throw IOException("Unexpected response from top.gg")
    }
}

private fun round2(value: Double): Double = Math.round(value * 100) / 100.0
