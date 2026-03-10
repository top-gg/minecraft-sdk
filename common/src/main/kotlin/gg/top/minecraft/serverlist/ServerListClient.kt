package gg.top.minecraft.serverlist

import com.google.gson.Gson
import gg.top.minecraft.config.PluginConfig
import gg.top.minecraft.platform.PlatformAdapter
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody

class ServerListClient(private val config: PluginConfig) {

    private val httpClient = OkHttpClient()
    private val gson = Gson()
    private val jsonMediaType = "application/json".toMediaType()

    fun register(platform: PlatformAdapter) {
        if (config.apiKey.isBlank() || config.serverId.isBlank()) {
            platform.logger.warning("Top.gg API key or server ID not set — skipping server list registration")
            return
        }

        val payload = mapOf(
            "server_id" to config.serverId,
            "platform" to platform.platformName,
            "version" to platform.serverVersion,
            "motd" to platform.motd,
        )
        val json = gson.toJson(payload)

        val request = Request.Builder()
            .url("${config.apiBaseUrl}/servers/${config.serverId}")
            .header("Content-Type", "application/json")
            .header("Authorization", "Bearer ${config.apiKey}")
            .post(json.toRequestBody(jsonMediaType))
            .build()

        try {
            val response = httpClient.newCall(request).execute()
            response.use {
                if (it.code in 200..299) {
                    platform.logger.info("Registered on Top.gg server list")
                } else {
                    platform.logger.warning("Failed to register on Top.gg: ${it.code}")
                }
            }
        } catch (e: Exception) {
            platform.logger.warning("Failed to register on Top.gg: ${e.message}")
        }
    }
}
