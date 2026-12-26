package io.github.shoalapps.swordfish

import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import io.github.shoalapps.swordfish.player.PlayerHolder
import io.github.shoalapps.swordfish.ui.screens.spokenTime
import java.util.Locale
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test

/** The week's totals can be found and read, and the break reminder comes and goes. */
class WatchTimeTest : TubeTest() {
    private val vm get() = PlayerHolder.viewModel

    /** The page itself, not a row on it. */
    private fun page() = compose.onAllNodes(hasScrollToNodeAction() and SemanticsMatcher.keyIsDefined(SemanticsProperties.VerticalScrollAxisRange))[0]

    @Before @After fun clear() = compose.runOnUiThread { vm.close(); AppGraph.store.clearWatchTime() }

    @Test fun theWeekShowsWhatYouWatchedAndTakesAReminder() {
        compose.runOnUiThread { AppGraph.store.addWatchTime(65 * 60_000L) }
        tab("You").performClick()
        compose.waitForIdle()
        page().performScrollToNode(hasText("Time watched"))
        compose.onNodeWithText("Time watched").performClick()
        compose.waitUntil(5_000) { compose.onAllNodesWithText(spokenTime(65 * 60_000L)).fetchSemanticsNodes().isNotEmpty() }
        page().performScrollToNode(hasText("30 minutes"))
        compose.onNodeWithText("30 minutes").performClick()
        compose.waitForIdle()
        assertEquals(30, AppGraph.store.settings.value.breakMinutes)
    }

    @Test fun aReminderCanBeAnswered() {
        compose.runOnUiThread { vm.openUrl("https://www.youtube.com/watch?v=aqz-KE-bpKQ"); vm.remindOfBreak(30) }
        compose.waitUntil(8_000) { compose.onAllNodesWithText("Time for a break").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithText("Take a break").performClick()
        compose.waitForIdle()
        assertNull(vm.breakAfter)
    }

    @Test fun timeIsWrittenTheWayPeopleSayIt() {
        assertEquals("0 min", spokenTime(20_000, Locale.UK).replace("mins", "min"))
        assertEquals(1, Regex("1").findAll(spokenTime(60 * 60_000L, Locale.UK)).count())
    }
}
