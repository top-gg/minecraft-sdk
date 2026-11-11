package gg.top.minecraft.auth

data class Credentials(
    val installationId: String,
    val projectId: String? = null,
    val accessToken: String? = null,
    /** Epoch seconds. */
    val accessTokenExpiresAt: Long = 0,
    val refreshToken: String? = null,
    val scope: String? = null,
)
