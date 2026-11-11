package gg.top.minecraft.api;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

class TopggVotesTest {
    private static final Instant CREATED_AT = Instant.parse("2026-11-09T12:00:00Z");
    private static final Instant EXPIRES_AT = Instant.parse("2026-11-10T00:00:00Z");

    private final List<TopggVoteListener> registered = new ArrayList<TopggVoteListener>();

    @AfterEach
    void removeListeners() {
        for (TopggVoteListener listener : registered) {
            TopggVotes.removeListener(listener);
        }
    }

    private void register(TopggVoteListener listener) {
        registered.add(listener);
        TopggVotes.addListener(listener);
    }

    private static TopggVote vote(Map<String, String> query) {
        return new TopggVote("808499215864008704", "803190510032756736", "1234567890123456789",
                "069a79f4-44e9-4726-a5be-fca90e38aaf5", "Notch", 2, CREATED_AT, EXPIRES_AT, query);
    }

    @Test
    void publishReachesEveryListenerWhenEarlierOnesThrow() {
        final RuntimeException boom = new RuntimeException("boom");
        final NoClassDefFoundError missing = new NoClassDefFoundError("missing");
        final List<TopggVote> received = new ArrayList<TopggVote>();
        register(v -> {
            throw boom;
        });
        register(v -> {
            throw missing;
        });
        register(received::add);
        List<Throwable> errors = new ArrayList<Throwable>();
        TopggVote vote = vote(null);

        TopggVotes.publish(vote, errors::add);

        assertEquals(1, received.size());
        assertSame(vote, received.get(0));
        assertEquals(Arrays.<Throwable>asList(boom, missing), errors);
    }

    @Test
    void removedListenerIsNotCalled() {
        final List<TopggVote> received = new ArrayList<TopggVote>();
        TopggVoteListener listener = received::add;
        register(listener);

        TopggVotes.removeListener(listener);
        TopggVotes.publish(vote(null), error -> {
            throw new AssertionError(error);
        });

        assertTrue(received.isEmpty());
    }

    @Test
    void queryIsAnUnmodifiableCopyAndNeverNull() {
        Map<String, String> source = new HashMap<String, String>();
        source.put("source", "spawn");
        final TopggVote vote = vote(source);
        source.put("added", "later");

        assertEquals(Collections.singletonMap("source", "spawn"), vote.getQuery());
        assertThrows(UnsupportedOperationException.class, () -> vote.getQuery().put("x", "y"));

        Map<String, String> none = vote(null).getQuery();
        assertNotNull(none);
        assertTrue(none.isEmpty());
    }

    @Test
    void gettersReturnConstructorValues() {
        Map<String, String> query = Collections.singletonMap("ref", "abc");
        TopggVote vote = vote(query);

        assertEquals("808499215864008704", vote.getId());
        assertEquals("803190510032756736", vote.getProjectId());
        assertEquals("1234567890123456789", vote.getUserId());
        assertEquals("069a79f4-44e9-4726-a5be-fca90e38aaf5", vote.getUserPlatformId());
        assertEquals("Notch", vote.getUserName());
        assertEquals(2, vote.getWeight());
        assertEquals(CREATED_AT, vote.getCreatedAt());
        assertEquals(EXPIRES_AT, vote.getExpiresAt());
        assertEquals(query, vote.getQuery());

        TopggVote anonymous = new TopggVote("1", "2", "3", null, null, 1, CREATED_AT, EXPIRES_AT, query);
        assertNull(anonymous.getUserPlatformId());
        assertNull(anonymous.getUserName());
    }
}
