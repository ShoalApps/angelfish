package io.github.shoalapps.swordfish

import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextReplacement
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** A setting can be found by name and changed right there. */
class SettingsSearchTest : TubeTest() {
    private fun type(words: String) {
        compose.onNodeWithTag("settingsSearch").performTextReplacement(words)
        compose.waitForIdle()
    }

    @Test fun findsASettingAndChangesIt() {
        tab("You").performClick()
        compose.onNodeWithContentDescription("Settings").performClick()
        waitForText("Appearance")
        compose.onNodeWithContentDescription("Search settings").performClick()

        type("next video")
        assertTrue("others are out of the way", gone(hasText("Pitch black")) && gone(hasText("Theme")))
        compose.onNodeWithText("Autoplay").performClick()
        compose.waitForIdle()
        assertFalse(AppGraph.store.settings.value.autoplayNext)

        type("zzzz")
        waitForText("No matches")

        compose.onNodeWithContentDescription("Back").performClick()
        waitForText("Appearance")
        assertTrue("the whole list is back", gone(hasText("No matches")))
    }
}
