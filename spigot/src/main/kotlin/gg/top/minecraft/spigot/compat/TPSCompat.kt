package gg.top.minecraft.spigot.compat

import org.bukkit.Bukkit

object TPSCompat {

    fun getTps(): Double {
        // Paper exposes Bukkit.getTPS() — try it first
        return try {
            val method = Bukkit::class.java.getMethod("getTPS")
            val tps = method.invoke(null) as DoubleArray
            tps[0] // 1-minute average
        } catch (_: NoSuchMethodException) {
            // Fallback for pure Spigot: use reflection into MinecraftServer
            getSpigotTps()
        }
    }

    private fun getSpigotTps(): Double {
        return try {
            val server = Bukkit.getServer()
            val getServer = server.javaClass.getMethod("getServer")
            val mcServer = getServer.invoke(server)
            val tpsField = mcServer.javaClass.getField("recentTps")
            val tps = tpsField.get(mcServer) as DoubleArray
            tps[0]
        } catch (_: Exception) {
            20.0 // Unable to determine TPS, assume healthy
        }
    }
}
