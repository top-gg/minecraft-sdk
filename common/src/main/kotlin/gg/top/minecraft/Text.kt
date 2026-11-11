package gg.top.minecraft

object Text {
    const val PREFIX = "§6§l[Top.gg]§r "
    private val CODES = Regex("§.?")

    fun label(key: String, value: Any) = "§7$key: §f$value"

    fun success(msg: String) = "${PREFIX}§a$msg"
    fun error(msg: String) = "${PREFIX}§c$msg"
    fun info(msg: String) = "${PREFIX}§f$msg"

    /** Removes section-sign formatting codes. */
    fun strip(text: String) = CODES.replace(text, "")
}
