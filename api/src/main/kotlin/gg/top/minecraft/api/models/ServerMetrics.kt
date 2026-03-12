package gg.top.minecraft.api.models

data class ServerMetrics(
    val onlinePlayers: Int,
    val maxPlayers: Int,
    val uptime: Long,
    val tps: Long,
    val mspt: Long,
    val currentWorldSize: Long
)