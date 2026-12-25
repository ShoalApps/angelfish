package io.github.shoalapps.swordfish.player

import org.junit.Assert.*
import org.junit.Test

class TranscriptLinesTest {
    @Test fun fewWordsAtATimeBecomeOneLine() {
        val lines = Transcript.lines(listOf(Cue(1_000, 2_000, "Hello"), Cue(2_000, 3_000, "and\nwelcome"), Cue(3_100, 4_000, "back.")))
        assertEquals(listOf(TranscriptLine(1_000, "Hello and welcome back.")), lines)
    }

    @Test fun aPauseOrEnoughWordsStartsANewLine() {
        val paused = Transcript.lines(listOf(Cue(0, 1_000, "Before"), Cue(9_000, 10_000, "After")))
        assertEquals(listOf(0L, 9_000L), paused.map { it.startMs })
        val long = Transcript.lines(List(40) { Cue(it * 1_000L, it * 1_000L + 1_000, "word number $it") })
        assertTrue(long.size > 3)
        assertTrue(long.all { it.text.length <= 160 })
        assertEquals(List(40) { "word number $it" }.joinToString(" "), long.joinToString(" ") { it.text })
    }

    @Test fun findsTheLineBeingSaid() {
        val lines = listOf(TranscriptLine(1_000, "a"), TranscriptLine(5_000, "b"))
        assertEquals(-1, Transcript.indexAt(lines, 0))
        assertEquals(0, Transcript.indexAt(lines, 4_999))
        assertEquals(1, Transcript.indexAt(lines, 60_000))
    }

    @Test fun searchNeedsEveryWordInAnyOrder() {
        val lines = listOf(TranscriptLine(0, "The quick brown fox"), TranscriptLine(1, "A slow brown bear"))
        assertEquals(lines, Transcript.search(lines, "  "))
        assertEquals(listOf(lines[0]), Transcript.search(lines, "FOX quick"))
        assertTrue(Transcript.search(lines, "fox bear").isEmpty())
    }

    @Test fun yourLanguageFirst() {
        val tracks = listOf(CaptionTrack("Deutsch", "d", false), CaptionTrack("English (auto-generated)", "e", true))
        assertEquals("e", Transcript.preferred(tracks, "English")?.url)
        assertEquals("d", Transcript.preferred(tracks, "Français")?.url)
        assertNull(Transcript.preferred(emptyList(), "English"))
    }
}
