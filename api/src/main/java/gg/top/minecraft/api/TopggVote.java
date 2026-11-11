package gg.top.minecraft.api;

import java.time.Instant;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

/** A vote for this server's top.gg project. Instances are immutable. */
public final class TopggVote {
    private final String id;
    private final String projectId;
    private final String userId;
    private final String userPlatformId;
    private final String userName;
    private final int weight;
    private final Instant createdAt;
    private final Instant expiresAt;
    private final Map<String, String> query;

    public TopggVote(String id, String projectId, String userId, String userPlatformId, String userName, int weight,
            Instant createdAt, Instant expiresAt, Map<String, String> query) {
        this.id = id;
        this.projectId = projectId;
        this.userId = userId;
        this.userPlatformId = userPlatformId;
        this.userName = userName;
        this.weight = weight;
        this.createdAt = createdAt;
        this.expiresAt = expiresAt;
        this.query = query == null
                ? Collections.<String, String>emptyMap()
                : Collections.unmodifiableMap(new LinkedHashMap<String, String>(query));
    }

    /** The top.gg vote id. */
    public String getId() {
        return id;
    }

    /** The top.gg project id of this server. */
    public String getProjectId() {
        return projectId;
    }

    /** The voter's top.gg user id. */
    public String getUserId() {
        return userId;
    }

    /** The voter's Minecraft UUID when their top.gg account is linked to one, else {@code null}. */
    public String getUserPlatformId() {
        return userPlatformId;
    }

    /**
     * The voter's name, or {@code null} when top.gg did not send one. The voter controls it, so treat it as untrusted
     * input and validate it before using it in a command, selector or message.
     */
    public String getUserName() {
        return userName;
    }

    /** How many votes this vote counts as. */
    public int getWeight() {
        return weight;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    /** When the voter may vote again. */
    public Instant getExpiresAt() {
        return expiresAt;
    }

    /**
     * Query parameters of the vote page URL; unmodifiable and never {@code null}. The voter controls them, so treat
     * them as untrusted input and validate them before using them in a command, selector or message.
     */
    public Map<String, String> getQuery() {
        return query;
    }
}
