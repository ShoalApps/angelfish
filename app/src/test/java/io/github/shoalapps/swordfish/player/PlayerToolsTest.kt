package io.github.shoalapps.swordfish.player

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PlayerToolsTest {
    @Test fun speedSnapsToSteps() {
        assertEquals(1.15f, snapSpeed(1.1500001f), 0f)
        assertEquals(1.15f, snapSpeed(1.13f), 0f)
        assertEquals(0.25f, snapSpeed(0f), 0f)
        assertEquals(3f, snapSpeed(9f), 0f)
    }

    @Test fun speedIsFormattedShortly() {
        assertEquals("1.15x", formatSpeed(1.1500001f))
        assertEquals("1.5x", formatSpeed(1.5f))
        assertEquals("2x", formatSpeed(2f))
        assertEquals("0.25x", formatSpeed(0.25f))
        // Every slider position reads as at most two decimals.
        (5..60).forEach { assert(formatSpeed(snapSpeed(it * 0.05f)).length <= 5) }
    }

    @Test fun timestampIsAddedOnce() {
        assertEquals("https://youtu.be/abc?t=222", withTimestamp("https://youtu.be/abc", 222))
        assertEquals("https://youtu.be/abc?t=222", withTimestamp("https://youtu.be/abc?t=222", 222))
        assertEquals("https://www.youtube.com/watch?v=abc&t=9", withTimestamp("https://www.youtube.com/watch?v=abc&t=4s", 9))
        assertEquals("https://youtu.be/abc?t=9#x", withTimestamp("https://youtu.be/abc#x", 9))
        assertEquals("https://youtu.be/abc", withTimestamp("https://youtu.be/abc", 0))
    }

    @Test fun sleepTimer() {
        assertEquals(700_000L, extendSleep(sleepAtMs = 100_000, nowMs = 50_000))
        assertEquals(800_000L, extendSleep(sleepAtMs = 100_000, nowMs = 200_000))
        assertEquals(2L, secondsLeft(sleepAtMs = 1_001, nowMs = 0))
        assertEquals(0L, secondsLeft(sleepAtMs = 0, nowMs = 5_000))
    }

    private val section = SectionRepeat().withStart(10_000).withEnd(20_000)!!

    @Test fun endMustFollowStart() {
        assertNull(SectionRepeat().withEnd(5_000))
        assertNull(SectionRepeat().withStart(10_000).withEnd(9_000))
        assertNull(SectionRepeat().withStart(10_000).withEnd(10_999))
        assertEquals(11_000L, SectionRepeat().withStart(10_000).withEnd(11_000)?.endMs)
    }

    @Test fun movingTheStartPastTheEndDropsTheEnd() {
        assertNull(section.withStart(19_500).endMs)
        assertEquals(20_000L, section.withStart(5_000).endMs)
    }

    @Test fun loopsOnReachingTheEnd() {
        assertNull(section.loopFrom(19_999))
        assertEquals(10_000L, section.loopFrom(20_000))
        assertEquals(10_000L, section.loopAtVideoEnd())
        assertNull(SectionRepeat().withStart(10_000).loopFrom(99_000))
        assertNull(SectionRepeat().loopAtVideoEnd())
    }

    @Test fun seekingPastTheEndCarriesOnUntilYouGoBack() {
        val gone = section.seekedTo(30_000)
        assertNull(gone.loopFrom(30_000))
        assertNull(gone.loopAtVideoEnd())
        assertNull(gone.at(25_000).loopFrom(25_000))
        assertEquals(10_000L, gone.at(15_000).loopFrom(20_000))
        assertEquals(10_000L, section.seekedTo(2_000).loopFrom(20_000))
    }
}
