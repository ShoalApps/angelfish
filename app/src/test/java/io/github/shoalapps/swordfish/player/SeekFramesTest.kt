package io.github.shoalapps.swordfish.player

import org.junit.Assert.*
import org.junit.Test

class SeekFramesTest {
    // A 100-second video: a picture every 2 seconds, five across and four down.
    private val set = SeekFrameSet(listOf("a", "b", "c"), 160, 90, 50, 2000, columns = 5, rows = 4)

    @Test fun picksTheSheetRowAndColumn() {
        assertEquals(SeekFrame("a", 0, 0, 160, 90), set.at(0))
        assertEquals(SeekFrame("a", 160, 0, 160, 90), set.at(3_999))
        assertEquals(SeekFrame("a", 640, 270, 160, 90), set.at(38_000))
        assertEquals(SeekFrame("b", 0, 0, 160, 90), set.at(40_000))
        assertEquals(SeekFrame("b", 320, 90, 160, 90), set.at(54_000))
    }

    @Test fun staysInsideTheVideo() {
        assertEquals(set.at(98_000), set.at(100_000))
        assertEquals(set.at(98_000), set.at(Long.MAX_VALUE))
        assertEquals(set.at(0), set.at(-5))
        // Fewer sheets than promised must not run off the end.
        assertEquals("a", set.copy(sheets = listOf("a")).at(90_000).sheet)
    }

    @Test fun smallPicturesFirstThenTheClearestTheNetworkAllows() {
        val small = set.copy(width = 80, height = 45)
        val large = set.copy(width = 320, height = 180)
        val all = listOf(large, small, set)
        assertEquals(SeekFrames(small, large), SeekFrames.of(all, metered = false))
        assertEquals(SeekFrames(small, set), SeekFrames.of(all, metered = true))
        assertEquals(SeekFrames(large, large), SeekFrames.of(listOf(large), metered = true))
    }

    @Test fun ignoresSetsThatCannotBeDrawn() {
        assertNull(SeekFrames.of(emptyList(), false))
        assertNull(SeekFrames.of(listOf(set.copy(everyMs = 0), set.copy(columns = 0), set.copy(sheets = emptyList())), false))
    }
}
