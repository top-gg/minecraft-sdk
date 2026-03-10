package gg.top.minecraft.spigot

import gg.top.minecraft.TopggPlugin
import org.bukkit.plugin.java.JavaPlugin

class TopggSpigotPlugin : JavaPlugin() {

    private lateinit var plugin: TopggPlugin

    override fun onEnable() {
        val adapter = SpigotPlatformAdapter(this)
        plugin = TopggPlugin(adapter)
        plugin.enable()
    }

    override fun onDisable() {
        plugin.disable()
    }
}
