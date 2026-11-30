package gg.top.minecraft.api

import java.util.concurrent.CopyOnWriteArrayList
import java.util.function.Consumer

/**
 * Registry of top.gg vote listeners.
 *
 * Listeners run on the server main thread. Only the top.gg plugin calls [publish]. A plugin that adds a listener
 * must remove it when it disables, or the listener keeps receiving votes.
 *
 * The platform jars relocate the Kotlin stdlib, so public signatures here use Java types only. A Kotlin function
 * type would be renamed inside the shipped jar and break every plugin compiled against this api.
 */
public object TopggVotes {
    private val listeners = CopyOnWriteArrayList<TopggVoteListener>()

    @JvmStatic
    public fun addListener(listener: TopggVoteListener) {
        listeners.add(listener)
    }

    @JvmStatic
    public fun removeListener(listener: TopggVoteListener) {
        listeners.remove(listener)
    }

    /**
     * Delivers [vote] to every listener. Called only by the top.gg plugin, on the server main thread. A listener
     * that throws is reported to [onError] and the remaining listeners still run.
     */
    @JvmStatic
    public fun publish(vote: TopggVote, onError: Consumer<Throwable>) {
        for (listener in listeners) {
            try {
                listener.onVote(vote)
            } catch (error: Throwable) {
                onError.accept(error)
            }
        }
    }
}
