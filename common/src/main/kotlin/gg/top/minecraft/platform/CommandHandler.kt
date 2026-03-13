package gg.top.minecraft.platform

interface CommandHandler {
    val subcommands: List<String> get() = emptyList()
    fun execute(context: CommandContext): Boolean
}

data class CommandContext(
    val senderName: String,
    val args: List<String>,
    val isPlayer: Boolean,
    val sendMessage: (String) -> Unit,
)
