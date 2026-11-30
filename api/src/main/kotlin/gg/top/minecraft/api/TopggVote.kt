package gg.top.minecraft.api

import java.time.Instant
import java.util.Collections

/** A vote for this server's top.gg project. Instances are immutable. */
public class TopggVote(
    /** The top.gg vote id. */
    public val id: String,
    /** The top.gg project id of this server. */
    public val projectId: String,
    /** The voter's top.gg user id. */
    public val userId: String,
    /** The voter's Minecraft UUID when their top.gg account is linked to one, else `null`. */
    public val userPlatformId: String?,
    /**
     * The voter's name, or `null` when top.gg did not send one. The voter controls it, so treat it as untrusted
     * input and validate it before using it in a command, selector or message.
     */
    public val userName: String?,
    /** How many votes this vote counts as. */
    public val weight: Int,
    public val createdAt: Instant,
    /** When the voter may vote again. */
    public val expiresAt: Instant,
    query: Map<String, String>?,
) {
    /**
     * Query parameters of the vote page URL; unmodifiable and never `null`. The voter controls them, so treat them
     * as untrusted input and validate them before using them in a command, selector or message.
     */
    public val query: Map<String, String> =
        if (query == null) Collections.emptyMap() else Collections.unmodifiableMap(LinkedHashMap(query))
}
