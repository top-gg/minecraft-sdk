package gg.top.minecraft.forge

import gg.top.minecraft.TopggPlugin
import net.minecraft.server.MinecraftServer
import net.minecraftforge.common.MinecraftForge
import net.minecraftforge.eventbus.api.Event
import net.minecraftforge.eventbus.api.EventPriority
import net.minecraftforge.fml.common.Mod
import java.util.function.Consumer

@Mod("topgg")
class TopggForgeMod {

    private var plugin: TopggPlugin? = null

    init {
        registerEventListeners()
    }

    private fun registerEventListeners() {
        val bus = MinecraftForge.EVENT_BUS

        // Find ServerStartedEvent class (different package in 1.16.5 vs 1.18+)
        val startedClass = tryLoadClass(
            "net.minecraftforge.event.server.ServerStartedEvent",
            "net.minecraftforge.fml.event.server.FMLServerStartedEvent"
        )

        val stoppingClass = tryLoadClass(
            "net.minecraftforge.event.server.ServerStoppingEvent",
            "net.minecraftforge.fml.event.server.FMLServerStoppingEvent"
        )

        if (startedClass != null) {
            // Use reflection to call addListener with the right overload
            val addListenerMethod = bus.javaClass.methods.first { m ->
                m.name == "addListener" && m.parameterCount == 4
            }
            val consumer = Consumer<Event> { event ->
                val server = getServerFromEvent(event)
                if (server != null) {
                    val adapter = ForgePlatformAdapter(server)
                    plugin = TopggPlugin(adapter).also { it.enable() }
                }
            }
            addListenerMethod.invoke(bus, EventPriority.NORMAL, false, startedClass, consumer)
        }

        if (stoppingClass != null) {
            val addListenerMethod = bus.javaClass.methods.first { m ->
                m.name == "addListener" && m.parameterCount == 4
            }
            val consumer = Consumer<Event> { _ ->
                plugin?.disable()
            }
            addListenerMethod.invoke(bus, EventPriority.NORMAL, false, stoppingClass, consumer)
        }
    }

    private fun tryLoadClass(vararg classNames: String): Class<*>? {
        for (name in classNames) {
            try {
                return Class.forName(name)
            } catch (_: ClassNotFoundException) {}
        }
        return null
    }

    private fun getServerFromEvent(event: Any): MinecraftServer? {
        return try {
            val method = event.javaClass.getMethod("getServer")
            method.invoke(event) as? MinecraftServer
        } catch (_: Exception) {
            null
        }
    }
}
