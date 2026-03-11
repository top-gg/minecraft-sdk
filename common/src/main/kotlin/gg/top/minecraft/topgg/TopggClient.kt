package gg.top.minecraft.topgg

import gg.top.minecraft.api.models.config.PluginConfig
import gg.top.minecraft.stats.StatCollector
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient

class TopggClient(private val config: PluginConfig, private val statsCollector: StatCollector) {
    private val httpClient = OkHttpClient()
    private val jsonMediaType = "application/json".toMediaType()

    fun register() {
        // TODO: implement once we have the spec
    }
}
