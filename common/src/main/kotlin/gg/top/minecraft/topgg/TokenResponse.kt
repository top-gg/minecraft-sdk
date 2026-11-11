package gg.top.minecraft.topgg

data class TokenResponse(
    val accessToken: String,
    val refreshToken: String,
    /** 0 when top.gg did not send it. */
    val expiresIn: Long,
    /** Null when top.gg did not send it; on a refresh that means the scope is unchanged. */
    val scope: String?,
)
