package gg.top.minecraft.api

/** Receives top.gg votes. Register it with [TopggVotes.addListener]. */
public fun interface TopggVoteListener {
    /** Called on the server main thread for each vote. */
    public fun onVote(vote: TopggVote)
}
