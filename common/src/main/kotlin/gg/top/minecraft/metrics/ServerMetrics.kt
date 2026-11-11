package gg.top.minecraft.metrics

data class ServerMetrics(
    val playersOnline: Int? = null,
    val playersMax: Int? = null,
    val uptimeSeconds: Long? = null,
    val tickRate: Double? = null,
    val tickDurationAvg: Double? = null,
    val worldSizeX: Int? = null,
    val worldSizeY: Int? = null,
)
