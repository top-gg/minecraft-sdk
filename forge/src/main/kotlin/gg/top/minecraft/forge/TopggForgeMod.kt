package gg.top.minecraft.forge

import gg.top.minecraft.TopggPlugin
import gg.top.minecraft.platform.CommandContext
import gg.top.minecraft.platform.CommandHandler
import net.minecraft.network.chat.Component
import net.minecraft.server.level.ServerPlayer
import net.minecraftforge.common.MinecraftForge
import net.minecraftforge.event.RegisterCommandsEvent
import net.minecraftforge.event.server.ServerStartedEvent
import net.minecraftforge.event.server.ServerStoppingEvent
import net.minecraftforge.eventbus.api.SubscribeEvent
import net.minecraftforge.fml.common.Mod

@Mod("topgg")
class TopggForgeMod {

    private var plugin: TopggPlugin? = null
    internal val commandHandlers = mutableMapOf<String, CommandHandler>()

    init {
        MinecraftForge.EVENT_BUS.register(this)
    }

    @SubscribeEvent
    fun onRegisterCommands(event: RegisterCommandsEvent) {
        listOf("topgg", "topgglink").forEach { name ->
            event.dispatcher.register(
                net.minecraft.commands.Commands.literal(name).executes { ctx ->
                    val handler = commandHandlers[name] ?: return@executes 0
                    val source = ctx.source
                    val isPlayer = try {
                        source.entity is ServerPlayer
                    } catch (_: Exception) {
                        false
                    }
                    val context = CommandContext(
                        senderName = source.textName,
                        args = emptyList(),
                        isPlayer = isPlayer,
                        sendMessage = { msg ->
                            ForgeCommandBridge.sendSuccessCompat(source, msg)
                        },
                    )
                    if (handler.execute(context)) 1 else 0
                }
            )
        }
    }

    @SubscribeEvent
    fun onServerStarted(event: ServerStartedEvent) {
        val adapter = ForgePlatformAdapter(event.server, this)
        plugin = TopggPlugin(adapter).also { it.enable() }
    }

    @SubscribeEvent
    fun onServerStopping(event: ServerStoppingEvent) {
        plugin?.disable()
    }
}
