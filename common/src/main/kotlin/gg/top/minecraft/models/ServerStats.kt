package gg.top.minecraft.models

import com.google.gson.annotations.SerializedName

data class ServerStats(
    @SerializedName("online_players") val onlinePlayers: Int,
    @SerializedName("max_players") val maxPlayers: Int,
    val tps: Double,
    val motd: String,
    @SerializedName("server_version") val serverVersion: String,
    val platform: String,
)