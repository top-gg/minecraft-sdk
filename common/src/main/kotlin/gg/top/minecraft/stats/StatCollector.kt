package gg.top.minecraft.stats

import gg.top.minecraft.api.models.ServerStats
import gg.top.minecraft.platform.PlatformAdapter

class StatCollector(private val platform: PlatformAdapter) {

    fun collect(): ServerStats {
        return ServerStats(
            onlinePlayers = platform.onlinePlayerCount,
            maxPlayers = platform.maxPlayerCount,
            tps = platform.tps,
            motd = platform.motd,
            serverVersion = platform.serverVersion,
            platform = platform.platformName,
        )
    }
}
