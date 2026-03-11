package gg.top.minecraft.api.models

data class ServerStats(
    val onlinePlayers: Int,
    val maxPlayers: Int,
    val tps: Double,
    val motd: String,
    val serverVersion: String,
    val platform: String,
)