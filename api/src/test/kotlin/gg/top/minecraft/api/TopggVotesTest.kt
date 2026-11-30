package gg.top.minecraft.api

import java.lang.reflect.Modifier
import java.time.Instant
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertSame
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class TopggVotesTest {
    private val registered = mutableListOf<TopggVoteListener>()

    @AfterEach
    fun removeListeners() {
        registered.forEach(TopggVotes::removeListener)
    }

    private fun register(listener: TopggVoteListener) {
        registered += listener
        TopggVotes.addListener(listener)
    }

    @Test
    fun publishReachesEveryListenerWhenEarlierOnesThrow() {
        val boom = RuntimeException("boom")
        val missing = NoClassDefFoundError("missing")
        val received = mutableListOf<TopggVote>()
        register { throw boom }
        register { throw missing }
        register { received += it }
        val errors = mutableListOf<Throwable>()
        val vote = vote(null)

        TopggVotes.publish(vote) { errors += it }

        assertSame(vote, received.single())
        assertEquals(listOf(boom, missing), errors)
    }

    @Test
    fun removedListenerIsNotCalled() {
        val received = mutableListOf<TopggVote>()
        val listener = TopggVoteListener { received += it }
        register(listener)

        TopggVotes.removeListener(listener)
        TopggVotes.publish(vote(null)) { throw AssertionError(it) }

        assertTrue(received.isEmpty())
    }

    @Test
    fun queryIsAnUnmodifiableCopyAndNeverNull() {
        val source = hashMapOf("source" to "spawn")
        val vote = vote(source)
        source["added"] = "later"

        assertEquals(mapOf("source" to "spawn"), vote.query)
        assertThrows(UnsupportedOperationException::class.java) { (vote.query as MutableMap<String, String>)["x"] = "y" }
        assertTrue(vote(null).query.isEmpty())
    }

    @Test
    fun gettersReturnConstructorValues() {
        val query = mapOf("ref" to "abc")
        val vote = vote(query)

        assertEquals("808499215864008704", vote.id)
        assertEquals("803190510032756736", vote.projectId)
        assertEquals("1234567890123456789", vote.userId)
        assertEquals("069a79f4-44e9-4726-a5be-fca90e38aaf5", vote.userPlatformId)
        assertEquals("Notch", vote.userName)
        assertEquals(2, vote.weight)
        assertEquals(CREATED_AT, vote.createdAt)
        assertEquals(EXPIRES_AT, vote.expiresAt)
        assertEquals(query, vote.query)

        val anonymous = TopggVote("1", "2", "3", null, null, 1, CREATED_AT, EXPIRES_AT, query)
        assertNull(anonymous.userPlatformId)
        assertNull(anonymous.userName)
    }

    // The platform jars relocate kotlin.*, so a Kotlin type here would not match the shipped classes.
    @Test
    fun publicSignaturesUseOnlyJavaTypes() {
        val types = listOf(TopggVote::class.java, TopggVoteListener::class.java, TopggVotes::class.java).flatMap { type ->
            val constructors = type.constructors.flatMap { it.genericParameterTypes.toList() }
            val methods = type.declaredMethods.filter { Modifier.isPublic(it.modifiers) && !it.isSynthetic }
                .flatMap { it.genericParameterTypes.toList() + it.genericReturnType }
            val fields = type.declaredFields.filter { Modifier.isPublic(it.modifiers) }.map { it.genericType }
            constructors + methods + fields
        }

        assertEquals(emptyList<String>(), types.map { it.typeName }.filter { "kotlin." in it })
    }

    private companion object {
        val CREATED_AT: Instant = Instant.parse("2026-11-09T12:00:00Z")
        val EXPIRES_AT: Instant = Instant.parse("2026-11-10T00:00:00Z")

        fun vote(query: Map<String, String>?) = TopggVote(
            "808499215864008704", "803190510032756736", "1234567890123456789",
            "069a79f4-44e9-4726-a5be-fca90e38aaf5", "Notch", 2, CREATED_AT, EXPIRES_AT, query,
        )
    }
}
