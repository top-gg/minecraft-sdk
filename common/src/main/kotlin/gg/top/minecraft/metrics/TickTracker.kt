package gg.top.minecraft.metrics

private const val STALE_NANOS = 5_000_000_000L

/** Tick rate and duration over the last [window] ticks. Main thread only. */
class TickTracker(private val window: Int = 100) {
    private val starts = LongArray(window)
    private var startCount = 0
    private var nextStart = 0
    private val durations = LongArray(window)
    private var durationCount = 0
    private var nextDuration = 0
    private var openStart = 0L
    private var open = false

    fun tickStart(nanoTime: Long = System.nanoTime()) {
        starts[nextStart] = nanoTime
        nextStart = (nextStart + 1) % window
        if (startCount < window) startCount++
        openStart = nanoTime
        open = true
    }

    fun tickEnd(nanoTime: Long = System.nanoTime()) {
        if (!open) return
        open = false
        durations[nextDuration] = nanoTime - openStart
        nextDuration = (nextDuration + 1) % window
        if (durationCount < window) durationCount++
    }

    /** Ticks per second, or null below two starts or when the last start is over 5 s old (a paused server). */
    fun tickRate(nowNanos: Long = System.nanoTime()): Double? {
        if (startCount < 2) return null
        val last = starts[(nextStart - 1 + window) % window]
        val first = starts[(nextStart - startCount + window) % window]
        val elapsed = last - first
        if (nowNanos - last > STALE_NANOS || elapsed <= 0) return null
        return (startCount - 1) / (elapsed / 1e9)
    }

    /** Mean milliseconds of the completed ticks in the window, or null when there are none. */
    fun tickDurationAvg(): Double? {
        if (durationCount == 0) return null
        var total = 0L
        for (i in 0 until durationCount) total += durations[i]
        return total / 1e6 / durationCount
    }
}
