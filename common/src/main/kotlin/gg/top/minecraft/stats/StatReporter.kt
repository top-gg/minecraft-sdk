package gg.top.minecraft.stats

import com.google.gson.Gson
import gg.top.minecraft.config.PluginConfig
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody

class StatReporter(
    private val config: PluginConfig,
    private val collector: StatCollector,
) {
    private val httpClient = OkHttpClient()
    private val gson = Gson()
    private val jsonMediaType = "application/json".toMediaType()

    fun report() {
        val stats = collector.collect()
        val json = gson.toJson(stats)

        val request = Request.Builder()
            .url("${config.apiBaseUrl}/servers/${config.serverId}/stats")
            .header("Content-Type", "application/json")
            .header("Authorization", "Bearer ${config.apiKey}")
            .post(json.toRequestBody(jsonMediaType))
            .build()

        try {
            httpClient.newCall(request).execute().close()
        } catch (_: Exception) {
            // Silently fail — will retry on next interval
        }
    }
}
