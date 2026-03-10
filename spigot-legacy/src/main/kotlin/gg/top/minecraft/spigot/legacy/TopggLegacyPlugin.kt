package gg.top.minecraft.spigot.legacy

import gg.top.minecraft.TopggPlugin
import org.bukkit.plugin.java.JavaPlugin

class TopggLegacyPlugin : JavaPlugin() {

    private lateinit var plugin: TopggPlugin

    override fun onEnable() {
        val adapter = LegacyPlatformAdapter(this)
        plugin = TopggPlugin(adapter)
        plugin.enable()
    }

    override fun onDisable() {
        plugin.disable()
    }
}
