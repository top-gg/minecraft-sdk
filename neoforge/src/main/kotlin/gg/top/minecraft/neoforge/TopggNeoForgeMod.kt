package gg.top.minecraft.neoforge

import gg.top.minecraft.TopggPlugin
import net.neoforged.bus.api.SubscribeEvent
import net.neoforged.fml.common.Mod
import net.neoforged.neoforge.event.server.ServerStartedEvent
import net.neoforged.neoforge.event.server.ServerStoppingEvent
import net.neoforged.neoforge.common.NeoForge

@Mod("topgg")
class TopggNeoForgeMod {

    private var plugin: TopggPlugin? = null

    init {
        NeoForge.EVENT_BUS.register(this)
    }

    @SubscribeEvent
    fun onServerStarted(event: ServerStartedEvent) {
        val adapter = NeoForgePlatformAdapter(event.server)
        plugin = TopggPlugin(adapter).also { it.enable() }
    }

    @SubscribeEvent
    fun onServerStopping(event: ServerStoppingEvent) {
        plugin?.disable()
    }
}
