package io.github.shoalapps.swordfish.ui.screens

import androidx.compose.runtime.mutableIntStateOf
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SettingsSearchWordsTest {
    private val spanish = mapOf("Autoplay" to "Reproducción automática", "Playback" to "Reproducción")
    private fun finds(query: String) = SettingsSearch(query, mutableIntStateOf(0), "Playback")
        .matches(listOf("Autoplay", "Play the next video when one ends")) { spanish[it] ?: it }

    @Test fun anyPartOfTheRowCounts() {
        assertTrue(finds("autoplay"))
        assertTrue(finds("next"))
        assertTrue(finds("  video   AUTO "))
    }

    @Test fun soDoItsHeadingAndYourLanguage() {
        assertTrue(finds("playback"))
        assertTrue(finds("automática"))
    }

    @Test fun everyWordHasToBeThere() {
        assertFalse(finds("autoplay shorts"))
        assertFalse(finds("captions"))
    }
}
