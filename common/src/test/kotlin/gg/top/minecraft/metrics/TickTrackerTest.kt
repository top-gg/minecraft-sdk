package gg.top.minecraft.metrics

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test

private const val BASE = 1_000_000_000_000L
private const val MS = 1_000_000L

class TickTrackerTest {
    /** Starts [count] ticks [spacingMs] apart from [from] and returns the time of the last start. */
    private fun TickTracker.starts(count: Int, spacingMs: Long, from: Long = BASE): Long {
        for (i in 0 until count) tickStart(from + i * spacingMs * MS)
        return from + (count - 1) * spacingMs * MS
    }

    @Test
    fun twentyStartsSpaced50MsGiveTickRate20() {
        val tracker = TickTracker()
        val last = tracker.starts(20, 50)

        assertEquals(20.0, tracker.tickRate(last)!!, 1e-9)
    }

    @Test
    fun tenPairsOf12MsGiveTickDurationAvg12() {
        val tracker = TickTracker()
        for (i in 0 until 10) {
            val start = BASE + i * 50 * MS
            tracker.tickStart(start)
            tracker.tickEnd(start + 12 * MS)
        }
        tracker.tickStart(BASE + 10 * 50 * MS)

        assertEquals(12.0, tracker.tickDurationAvg()!!, 1e-9)
    }

    @Test
    fun onlyTheLastWindowStartsCount() {
        val tracker = TickTracker(window = 10)
        val slow = tracker.starts(20, 100)
        val last = tracker.starts(10, 50, from = slow + 50 * MS)

        assertEquals(20.0, tracker.tickRate(last)!!, 1e-9)
    }

    @Test
    fun onlyTheLastWindowDurationsCount() {
        val tracker = TickTracker(window = 10)
        for (i in 0 until 20) {
            val start = BASE + i * 100 * MS
            tracker.tickStart(start)
            tracker.tickEnd(start + (if (i < 10) 50 else 12) * MS)
        }

        assertEquals(12.0, tracker.tickDurationAvg()!!, 1e-9)
    }

    @Test
    fun emptyTrackerReturnsNull() {
        val tracker = TickTracker()

        assertNull(tracker.tickRate(BASE))
        assertNull(tracker.tickDurationAvg())

        tracker.tickStart(BASE)
        assertNull(tracker.tickRate(BASE))
    }

    @Test
    fun staleTrackerReturnsNull() {
        val tracker = TickTracker()
        val last = tracker.starts(20, 50)

        assertEquals(20.0, tracker.tickRate(last + 4_900 * MS)!!, 1e-9)
        assertNull(tracker.tickRate(last + 5_001 * MS))
    }
}
