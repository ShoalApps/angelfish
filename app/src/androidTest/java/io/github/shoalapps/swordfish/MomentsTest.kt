package io.github.shoalapps.swordfish

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.shoalapps.swordfish.data.VideoItem
import io.github.shoalapps.swordfish.ui.components.MomentsEditor
import io.github.shoalapps.swordfish.ui.screens.MomentsScreen
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class MomentsTest {
    @get:Rule val compose = createComposeRule()
    private val store get() = AppGraph.store
    private val video = VideoItem("https://www.youtube.com/watch?v=aaaaaaaaaaa", "aaaaaaaaaaa", "Long swim", "Otters")

    @Before @After fun clear() = store.moments.value.forEach { store.removeMoment(it.id) }

    @Test fun writingANoteHoldsTheTimeWhileTheVideoPlaysOn() {
        val position = mutableLongStateOf(65_000)
        compose.setContent {
            val moments by store.moments.collectAsState()
            MaterialTheme {
                Column(Modifier.height(500.dp)) {
                    MomentsEditor(moments, { position.longValue }, { at, note -> store.saveMoment(video, at, note) }, {}, {}, Modifier.weight(1f))
                }
            }
        }
        compose.onNodeWithText("Save 1:05").assertIsDisplayed()
        compose.onNodeWithTag("momentNote").performTextInput("The dive")
        position.longValue = 90_000
        compose.onNodeWithText("Save 1:05").performClick()
        assertEquals(65_000L, store.moments.value.single().positionMs)
        compose.onNodeWithText("The dive").assertIsDisplayed()
        // The next one is wherever the video has got to.
        compose.onNodeWithText("Save 1:30").assertIsDisplayed()
    }

    @Test fun theListOpensAVideoAtTheMomentAndForgetsOnesYouRemove() {
        store.saveMoment(video, 65_000, "The dive")
        var opened: Pair<String, Long>? = null
        compose.setContent { MaterialTheme { MomentsScreen({}, { v, at -> opened = v.id to at }) } }
        compose.onNodeWithText("Long swim").assertIsDisplayed()
        compose.onNodeWithText("The dive").performClick()
        assertEquals("aaaaaaaaaaa" to 65_000L, opened)
        compose.onNodeWithContentDescription("Remove moment").performClick()
        compose.waitForIdle()
        assertTrue(store.moments.value.isEmpty())
        compose.onNodeWithText("No moments yet").assertIsDisplayed()
    }
}
