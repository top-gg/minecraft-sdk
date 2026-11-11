package gg.top.minecraft.forge.compat

import gg.top.minecraft.forge.TopggForgeMod
import net.minecraftforge.common.MinecraftForge
import net.minecraftforge.event.RegisterCommandsEvent
import net.minecraftforge.event.TickEvent
import net.minecraftforge.event.server.ServerStartedEvent
import net.minecraftforge.event.server.ServerStoppingEvent
import net.minecraftforge.eventbus.api.EventPriority

// EventBus 6 cannot infer the event type of a Kotlin lambda, so each listener names its class.
internal fun registerEvents(mod: TopggForgeMod) {
    val bus = MinecraftForge.EVENT_BUS
    bus.addListener(EventPriority.NORMAL, false, RegisterCommandsEvent::class.java) { mod.registerCommands(it.dispatcher) }
    bus.addListener(EventPriority.NORMAL, false, ServerStartedEvent::class.java) { mod.serverStarted(it.server) }
    bus.addListener(EventPriority.NORMAL, false, ServerStoppingEvent::class.java) { mod.serverStopping() }
    bus.addListener(EventPriority.NORMAL, false, TickEvent.ServerTickEvent::class.java) {
        if (it.phase == TickEvent.Phase.START) mod.tickStart() else mod.tickEnd()
    }
}
