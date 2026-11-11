package gg.top.minecraft.auth

/** [addressError] says why the server address was not set on top.gg; linking still succeeded. */
data class LinkResult(val projectId: String, val address: ServerAddress, val addressError: String?)
