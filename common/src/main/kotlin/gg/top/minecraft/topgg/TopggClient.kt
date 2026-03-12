package gg.top.minecraft.topgg

import gg.top.minecraft.api.models.ServerMetrics
import gg.top.minecraft.api.models.config.PluginConfig
import gg.top.minecraft.gson
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.slf4j.LoggerFactory

class TopggClient(private val config: PluginConfig) {
    private val httpClient = OkHttpClient()
    private val jsonMediaType = "application/json".toMediaType()
    private val logger = LoggerFactory.getLogger("TopggClient")

    fun register() {
        // TODO: implement once we have the spec
    }

    fun updateMetrics(metrics: ServerMetrics) {
        val request = Request.Builder()
            .url("${config.api.baseUrl}/api/minecraft/metrics")
            .post(gson.toJson(metrics).toRequestBody(jsonMediaType))
            .build()

        httpClient.newCall(request).execute().use { response ->
            if (!response.isSuccessful) {
                logger.warn("Failed to update metrics: ${response.code} ${response.message}")
            }
        }
    }
}
