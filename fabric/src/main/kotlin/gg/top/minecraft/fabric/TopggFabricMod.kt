package gg.top.minecraft.fabric

import gg.top.minecraft.TopggPlugin
import net.fabricmc.api.DedicatedServerModInitializer
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents

class TopggFabricMod : DedicatedServerModInitializer {

    private var plugin: TopggPlugin? = null

    override fun onInitializeServer() {
        ServerLifecycleEvents.SERVER_STARTED.register { server ->
            val adapter = FabricPlatformAdapter(server)
            plugin = TopggPlugin(adapter).also { it.enable() }
        }

        ServerLifecycleEvents.SERVER_STOPPING.register {
            plugin?.disable()
        }
    }
}
