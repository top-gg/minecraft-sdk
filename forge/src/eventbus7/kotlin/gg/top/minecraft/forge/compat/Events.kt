package gg.top.minecraft.forge.compat

import gg.top.minecraft.forge.TopggForgeMod
import net.minecraftforge.event.RegisterCommandsEvent
import net.minecraftforge.event.TickEvent
import net.minecraftforge.event.server.ServerStartedEvent
import net.minecraftforge.event.server.ServerStoppingEvent

internal fun registerEvents(mod: TopggForgeMod) {
    RegisterCommandsEvent.BUS.addListener { mod.registerCommands(it.dispatcher) }
    ServerStartedEvent.BUS.addListener { mod.serverStarted(it.server) }
    ServerStoppingEvent.BUS.addListener { mod.serverStopping() }
    TickEvent.ServerTickEvent.Pre.BUS.addListener { mod.tickStart() }
    TickEvent.ServerTickEvent.Post.BUS.addListener { mod.tickEnd() }
}
