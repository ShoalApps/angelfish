package io.github.shoalapps.swordfish.data

import java.time.LocalDate

/** Milliseconds watched on each day, by its date. Only totals: nothing says which videos they were. */
typealias WatchTime = Map<String, Long>

/** Enough for the week on screen, with a little to spare. */
private const val DAYS_KEPT = 14L

fun WatchTime.adding(ms: Long, day: LocalDate): WatchTime {
    if (ms <= 0) return this
    val oldest = day.minusDays(DAYS_KEPT - 1).toString()
    // ISO dates sort as text.
    return filterKeys { it >= oldest } + (day.toString() to (this[day.toString()] ?: 0L) + ms)
}

/** The last seven days, today last, with nothing for days without videos. */
fun WatchTime.week(today: LocalDate): List<Pair<LocalDate, Long>> =
    (6L downTo 0L).map { today.minusDays(it) }.map { it to (this[it.toString()] ?: 0L) }

/** Adds up one long sitting, and says when it's time for a break. A real pause starts it afresh. */
class Sitting {
    private var watchedMs = 0L
    private var lastMs = 0L

    /** [ms] more were watched, up to [nowMs]. True once each time [limitMinutes] is reached; 0 means never. */
    fun watched(ms: Long, nowMs: Long, limitMinutes: Int): Boolean {
        if (nowMs - lastMs > PAUSE_MS) watchedMs = 0
        lastMs = nowMs
        watchedMs += ms
        if (limitMinutes <= 0 || watchedMs < limitMinutes * 60_000L) return false
        watchedMs = 0
        return true
    }

    fun restart() { watchedMs = 0 }

    private companion object {
        const val PAUSE_MS = 5 * 60_000L
    }
}
