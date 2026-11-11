package gg.top.minecraft

import com.google.gson.JsonObject
import com.google.gson.JsonParseException

/** The member as a string, null when missing, JSON null or not a primitive. Numbers keep their exact digits. */
internal fun JsonObject.string(name: String): String? = get(name)?.takeIf { it.isJsonPrimitive }?.asString

internal fun JsonObject.requireString(name: String): String = string(name) ?: throw JsonParseException("Missing $name")
