package io.github.shoalapps.swordfish

import android.app.Activity
import android.app.Instrumentation
import android.content.Intent
import android.content.IntentFilter
import android.speech.RecognizerIntent
import android.view.KeyEvent
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsNotFocused
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextInput
import androidx.test.platform.app.InstrumentationRegistry
import io.github.shoalapps.swordfish.ui.components.VoiceSearch
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/** The search bar: its microphone, with a stand-in for the phone's voice app, and its keyboard. */
class VoiceSearchTest : TubeTest() {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private var voiceApp: Instrumentation.ActivityMonitor? = null

    @Before fun pretendThereIsAVoiceApp() { VoiceSearch.pretendAvailable = true }

    @After fun putThingsBack() {
        VoiceSearch.pretendAvailable = false
        voiceApp?.let(instrumentation::removeMonitor)
    }

    private fun answer(code: Int, vararg words: String) {
        voiceApp?.let(instrumentation::removeMonitor)
        val data = Intent().putStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS, arrayListOf(*words))
        voiceApp = instrumentation.addMonitor(
            IntentFilter(RecognizerIntent.ACTION_RECOGNIZE_SPEECH), Instrumentation.ActivityResult(code, data), true)
    }

    @Test fun whatYouSayIsSearchedFor() {
        compose.onNodeWithContentDescription("Search").performClick()

        answer(Activity.RESULT_CANCELED, "not this")
        compose.onNodeWithContentDescription("Search by voice").performClick()
        compose.waitForIdle()
        assertFalse("closing the voice app searches for nothing", "not this" in AppGraph.store.searches.value)

        answer(Activity.RESULT_OK, " cuttlefish colours ", "cuttlefish collars")
        compose.onNodeWithContentDescription("Search by voice").performClick()
        compose.waitUntil(10_000) { AppGraph.store.searches.value.isNotEmpty() }
        assertEquals("cuttlefish colours", AppGraph.store.searches.value.first())
        compose.onNodeWithContentDescription("Clear").assertExists()
    }

    private fun focused(node: SemanticsNodeInteraction) =
        node.fetchSemanticsNode().config.getOrElse(SemanticsProperties.Focused) { false }

    @Test fun theKeyboardStaysAwayFromTheResults() {
        compose.onNodeWithContentDescription("Search").performClick()
        val bar = compose.onNode(hasSetTextAction())
        bar.performTextInput("otters")
        bar.assertIsFocused()
        // A real key, which is where the search bar used to take the focus back. Android gives keys to the window
        // that has the focus, and that can come a moment after the window is drawn.
        fun windowFocused() = compose.runOnUiThread { compose.activity.hasWindowFocus() }
        assertTrue("The app's window never got the keys", runCatching { compose.waitUntil(10_000) { windowFocused() } }.isSuccess)
        instrumentation.sendKeyDownUpSync(KeyEvent.KEYCODE_ENTER)
        val searched = runCatching { waitForText("Filters") }.isSuccess
        assertTrue("Enter didn't search. Window has the keys: ${windowFocused()}, bar has them: ${focused(bar)}, searched: ${AppGraph.store.searches.value}", searched)
        compose.waitForIdle()
        bar.assertIsNotFocused()

        // The keyboard can also turn up late. Unless someone taps the search bar, the results keep it closed.
        bar.performSemanticsAction(SemanticsActions.RequestFocus)
        compose.waitUntil(5_000) { !focused(bar) }
        bar.performClick()
        compose.mainClock.advanceTimeBy(4_000)
        compose.waitForIdle()
        bar.assertIsFocused()

        compose.onNodeWithText("Filters").performClick()
        waitForText("Upload date")
        compose.onNodeWithText("This week").performClick()
        compose.onNodeWithText("Show results").performClick()
        compose.waitUntil(10_000) { gone(hasText("Upload date")) }
        compose.waitForIdle()
        bar.assertIsNotFocused()
    }
}
