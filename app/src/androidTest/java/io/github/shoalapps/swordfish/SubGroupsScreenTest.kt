package io.github.shoalapps.swordfish

import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasAnyDescendant
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isToggleable
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import io.github.shoalapps.swordfish.data.Sub
import io.github.shoalapps.swordfish.data.channelKey
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/** Making, opening, and deleting a group on the Subscriptions page. */
class SubGroupsScreenTest : TubeTest() {
    private val otters = Sub("https://www.youtube.com/channel/UCaaaaaaaaaaaaaaaaaaaaaa", "Otter Channel")
    private val bread = Sub("https://www.youtube.com/channel/UCbbbbbbbbbbbbbbbbbbbbbb", "Bread Channel")

    @Before fun subscribe() {
        clear()
        compose.runOnUiThread { AppGraph.store.mergeSubs(listOf(otters, bread)) }
    }

    @After fun clear() {
        compose.runOnUiThread {
            AppGraph.store.subGroups.value.forEach { AppGraph.store.deleteSubGroup(it.id) }
            AppGraph.store.replaceSubs(emptyList())
        }
    }

    private fun isChip(name: String) = hasText(name) and hasAnyAncestor(hasTestTag("subGroups"))
    private fun chip(name: String) = compose.onNode(isChip(name))

    @Test fun aGroupCanBeMadeOpenedAndDeleted() {
        tab("Subscriptions").performClick()
        waitForText("New group")
        chip("New group").performClick()
        waitFor(hasTestTag("groupName"))
        compose.onNodeWithTag("groupName").performTextInput("Animals")
        compose.onNode(isToggleable() and hasText("Otter Channel")).performClick()
        compose.onNodeWithText("Save").performClick()

        // The new group opens, with only its own channel in the row of pictures.
        // The name box says "Animals" too, until its sheet has gone.
        waitFor(isChip("Animals"))
        chip("Animals").assertIsSelected()
        waitForGone("Bread Channel")
        assertTrue(!gone(hasText("Otter Channel")))
        assertEquals(setOf(channelKey(otters.url)), AppGraph.store.subGroups.value.single().channels)

        chip("All").performClick()
        waitForText("Bread Channel")

        chip("Animals").performClick()
        waitForText("Edit group")
        chip("Edit group").performClick()
        waitForText("Delete")
        compose.onNodeWithText("Delete").performClick()
        waitForText("Delete this group?")
        // The sheet behind the question has a Delete button too.
        compose.onNode(hasText("Delete") and hasAnyAncestor(hasAnyDescendant(hasText("Delete this group?")))).performClick()
        waitForGone("Animals")
        waitForText("Bread Channel")
        assertTrue(AppGraph.store.subGroups.value.isEmpty())
    }

    private fun waitForGone(text: String) = compose.waitUntil(10_000) { gone(hasText(text)) }
}
