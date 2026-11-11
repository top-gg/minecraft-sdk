package gg.top.minecraft.topgg

import java.io.IOException

/**
 * A non-2xx answer from top.gg. [code] is the problem+json `code` or the OAuth `error`; the message never contains
 * tokens, codes or request bodies.
 */
class TopggApiException(val status: Int, val code: String?, message: String) : IOException(message)
