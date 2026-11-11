package gg.top.minecraft.api;

import java.util.List;
import java.util.Objects;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Consumer;

/**
 * Registry of top.gg vote listeners.
 *
 * <p>Listeners run on the server main thread. Only the top.gg plugin calls {@link #publish}. A plugin that adds a
 * listener must remove it when it disables, or the listener keeps receiving votes.
 */
public final class TopggVotes {
    private static final List<TopggVoteListener> LISTENERS = new CopyOnWriteArrayList<TopggVoteListener>();

    private TopggVotes() {
    }

    public static void addListener(TopggVoteListener listener) {
        LISTENERS.add(Objects.requireNonNull(listener, "listener"));
    }

    public static void removeListener(TopggVoteListener listener) {
        LISTENERS.remove(listener);
    }

    /**
     * Delivers {@code vote} to every listener. Called only by the top.gg plugin, on the server main thread. A listener
     * that throws is reported to {@code onError} and the remaining listeners still run.
     */
    public static void publish(TopggVote vote, Consumer<Throwable> onError) {
        for (TopggVoteListener listener : LISTENERS) {
            try {
                listener.onVote(vote);
            } catch (Throwable error) {
                onError.accept(error);
            }
        }
    }
}
