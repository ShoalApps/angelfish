package io.github.shoalapps.swordfish

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeDown
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.shoalapps.swordfish.player.CaptionTrack
import io.github.shoalapps.swordfish.player.Cue
import io.github.shoalapps.swordfish.ui.player.TranscriptPanel
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** The transcript keeps up with the video, lets you look elsewhere, and takes you to a line. */
@RunWith(AndroidJUnit4::class)
class TranscriptTest {
    @get:Rule val compose = createComposeRule()
    private val cues = List(60) { Cue(it * 10_000L, it * 10_000L + 2_000, "Spoken line $it.") }
    private val position = mutableLongStateOf(0)
    private var landed = -1L

    private fun open(load: suspend (CaptionTrack) -> List<Cue>) = compose.setContent {
        MaterialTheme {
            Column(Modifier.height(500.dp)) {
                TranscriptPanel(listOf(CaptionTrack("English", "x", false)), { position.longValue }, load, { landed = it }, Modifier.weight(1f)) {}
            }
        }
    }

    @Test fun followsTheVideoUntilYouScroll() {
        open { cues }
        compose.onNodeWithText("Spoken line 0.").assertIsDisplayed()
        position.longValue = 405_000
        compose.waitForIdle()
        compose.onNodeWithText("Spoken line 40.").assertIsDisplayed()
        compose.onNodeWithTag("transcript").performTouchInput { swipeDown() }
        compose.waitForIdle()
        position.longValue = 595_000
        compose.waitForIdle()
        compose.onNodeWithText("Spoken line 59.").assertDoesNotExist()
        compose.onNodeWithText("Follow the video").performClick()
        compose.waitForIdle()
        compose.onNodeWithText("Spoken line 59.").assertIsDisplayed()
    }

    @Test fun searchFindsALineAndTappingGoesThere() {
        open { cues }
        compose.onNode(hasSetTextAction()).performTextInput("line 33")
        compose.onNodeWithText("Spoken line 33.").performClick()
        compose.runOnIdle { assertEquals(330_000L, landed) }
    }

    @Test fun aFailureCanBeTriedAgain() {
        var tries = 0
        open { if (++tries == 1) error("no network") else cues }
        compose.onNodeWithText("Try again").performClick()
        compose.waitForIdle()
        compose.onNodeWithText("Spoken line 0.").assertIsDisplayed()
    }
}
