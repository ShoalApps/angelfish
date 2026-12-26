package io.github.shoalapps.swordfish.data

import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class WatchTimeTest {
    private val today = LocalDate.of(2027, 1, 2)
    private val minute = 60_000L

    @Test fun aDayAddsUp() {
        val time = emptyMap<String, Long>().adding(5 * minute, today).adding(2 * minute, today)
        assertEquals(mapOf("2027-01-02" to 7 * minute), time)
    }

    @Test fun theWeekHasEveryDayAcrossANewYear() {
        val week = emptyMap<String, Long>().adding(minute, today.minusDays(3)).adding(2 * minute, today).week(today)
        assertEquals(7, week.size)
        assertEquals(LocalDate.of(2026, 12, 27), week.first().first)
        assertEquals(listOf(0L, 0L, 0L, minute, 0L, 0L, 2 * minute), week.map { it.second })
    }

    @Test fun oldDaysAreForgotten() {
        val time = emptyMap<String, Long>().adding(minute, today.minusDays(20)).adding(minute, today)
        assertEquals(setOf("2027-01-02"), time.keys)
    }

    @Test fun aLongSittingAsksForABreakOnceEachTime() {
        val sitting = Sitting()
        var now = 1_000_000L
        val asked = (1..60).filter { now += minute; sitting.watched(minute, now, 20) }
        assertEquals(listOf(20, 40, 60), asked)
    }

    @Test fun aRealPauseStartsAfresh() {
        val sitting = Sitting()
        repeat(19) { assertFalse(sitting.watched(minute, (it + 1) * minute, 20)) }
        assertFalse(sitting.watched(minute, 30 * minute, 20))
        assertFalse("off", Sitting().watched(500 * minute, minute, 0))
        assertTrue(Sitting().watched(20 * minute, minute, 20))
    }
}
