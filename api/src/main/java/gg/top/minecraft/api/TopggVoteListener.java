package gg.top.minecraft.api;

/** Receives top.gg votes. Register it with {@link TopggVotes#addListener(TopggVoteListener)}. */
@FunctionalInterface
public interface TopggVoteListener {
    /** Called on the server main thread for each vote. */
    void onVote(TopggVote vote);
}
