package gg.top.minecraft.config

data class WebhookConfig(
    val enabled: Boolean,
    val host: String,
    val port: Int,
    val path: String,
    val secret: String?,
)
