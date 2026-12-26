package io.github.shoalapps.swordfish

import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performImeAction
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.shoalapps.swordfish.data.ChannelDetails
import io.github.shoalapps.swordfish.data.ChannelPage
import io.github.shoalapps.swordfish.data.ChannelSource
import io.github.shoalapps.swordfish.data.ChannelTab
import io.github.shoalapps.swordfish.data.PlaylistItem
import io.github.shoalapps.swordfish.data.PlaylistPage
import io.github.shoalapps.swordfish.data.Settings
import io.github.shoalapps.swordfish.data.Sub
import io.github.shoalapps.swordfish.data.VideoItem
import io.github.shoalapps.swordfish.data.has
import io.github.shoalapps.swordfish.ui.screens.ChannelScreen
import io.github.shoalapps.swordfish.ui.screens.ChannelViewModel
import io.github.shoalapps.swordfish.ui.screens.PublicPlaylistScreen
import io.github.shoalapps.swordfish.ui.screens.PublicPlaylistViewModel
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.schabi.newpipe.extractor.Page
import org.schabi.newpipe.extractor.linkhandler.ListLinkHandler

/** A made-up channel, so its tabs and playlists can be tried without YouTube. */
@RunWith(AndroidJUnit4::class)
class ChannelScreenTest {
    @get:Rule val compose = createComposeRule()
    private val url = "https://www.youtube.com/channel/UCaaaaaaaaaaaaaaaaaaaaaa"

    private fun video(name: String, short: Boolean = false) =
        VideoItem(url = "https://www.youtube.com/watch?v=$name", id = name, title = name, channelName = "Otter Channel", isShort = short)

    private val source = object : ChannelSource {
        override suspend fun channel(url: String) = ChannelDetails(
            url, "Otter Channel", null, null, 1_200, "Otters.\n\nNew swims\non Fridays",
            listOf(ChannelTab.VIDEOS, ChannelTab.SHORTS, ChannelTab.PLAYLISTS)
                .associateWith { ListLinkHandler(url, url, "id", listOf(it.name), "") },
        )

        override suspend fun channelTab(channel: ChannelDetails, tab: ChannelTab, page: Page?) = when (tab) {
            ChannelTab.SHORTS -> ChannelPage(List(3) { video("Short $it", short = true) })
            ChannelTab.PLAYLISTS -> ChannelPage(playlists = listOf(PlaylistItem("PLotters123", "Best otters", null, 4)))
            else -> ChannelPage(listOf(video("Long swim")))
        }

        override suspend fun channelSearch(channel: ChannelDetails, query: String, page: Page?) =
            if (query == "nap") ChannelPage(listOf(video("Afternoon nap"))) else ChannelPage()

        override suspend fun publicPlaylist(id: String, page: Page?) =
            if (page == null) PlaylistPage("Best otters", "Otter Channel", 4, listOf(video("One"), video("Two")), Page("next"))
            else PlaylistPage("", "", -1, listOf(video("Three"), video("Four")), null)
    }

    @Before @After fun clear() {
        AppGraph.store.updateSettings { Settings() }
        AppGraph.store.subGroups.value.forEach { AppGraph.store.deleteSubGroup(it.id) }
        AppGraph.store.replaceSubs(emptyList())
        AppGraph.store.replaceQueue(emptyList())
        AppGraph.store.playlists.value.forEach { AppGraph.store.deletePlaylist(it.id) }
    }

    private fun waitForText(text: String) =
        compose.waitUntil(10_000) { compose.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty() }

    private fun tab(name: String) = compose.onNode(hasText(name) and hasAnyAncestor(hasTestTag("channelTabs")))
    private fun scrollTo(text: String) = compose.onAllNodes(hasScrollToNodeAction())[0].performScrollToNode(hasText(text))

    @Test fun eachTabShowsItsOwnAndShortsCarryOn() {
        var opened: Pair<VideoItem, List<VideoItem>>? = null
        var playlist: String? = null
        val vm = ChannelViewModel(url, source)
        compose.setContent { MaterialTheme { ChannelScreen(url, {}, {}, { s, rest -> opened = s to rest }, { playlist = it }, vm) } }
        waitForText("Videos")
        scrollTo("Long swim")
        tab("Live").assertDoesNotExist()

        tab("Shorts").performClick()
        waitForText("Short 1")
        scrollTo("Short 1")
        compose.onNodeWithText("Short 1").performClick()
        assertEquals("Short 1", opened?.first?.id)
        assertEquals(listOf("Short 2"), opened?.second?.map { it.id })

        tab("Playlists").performClick()
        waitForText("Best otters")
        scrollTo("Best otters")
        compose.onNodeWithText("Best otters").performClick()
        assertEquals("PLotters123", playlist)
    }

    @Test fun searchingAChannelAndComingBack() {
        val vm = ChannelViewModel(url, source)
        compose.setContent { MaterialTheme { ChannelScreen(url, {}, {}, { _, _ -> }, {}, vm) } }
        compose.waitUntil(10_000) { compose.onAllNodes(hasContentDescription("Search this channel")).fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithContentDescription("Search this channel").performClick()
        compose.onNodeWithTag("channelSearch").performTextInput("nap")
        compose.onNodeWithTag("channelSearch").performImeAction()
        waitForText("Afternoon nap")
        compose.onNodeWithText("Long swim").assertDoesNotExist()

        compose.onNodeWithTag("channelSearch").performTextReplacement("otters on the moon")
        compose.onNodeWithTag("channelSearch").performImeAction()
        waitForText("No matches")

        compose.onNodeWithContentDescription("Back").performClick()
        waitForText("Videos")
        scrollTo("Long swim")
    }

    @Test fun aTapOpensAllOfTheDescription() {
        val vm = ChannelViewModel(url, source)
        compose.setContent { MaterialTheme { ChannelScreen(url, {}, {}, { _, _ -> }, {}, vm) } }
        waitForText("Otters. New swims on Fridays")
        compose.onNodeWithText("Otters. New swims on Fridays").performClick()
        waitForText("Otters.\n\nNew swims\non Fridays")
    }

    @Test fun aSubscribedChannelCanStartAGroup() {
        AppGraph.store.mergeSubs(listOf(Sub(url, "Otter Channel")))
        val vm = ChannelViewModel(url, source)
        compose.setContent { MaterialTheme { ChannelScreen(url, {}, {}, { _, _ -> }, {}, vm) } }
        waitForText("Add to group")
        compose.onNodeWithText("Add to group").performClick()
        compose.waitUntil(10_000) { compose.onAllNodes(hasTestTag("groupName")).fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithTag("groupName").performTextInput("Animals")
        compose.onNodeWithText("Save").performClick()
        compose.waitUntil(10_000) { AppGraph.store.subGroups.value.isNotEmpty() }
        assertTrue(AppGraph.store.subGroups.value.single().has(url))

        // Now that there's a group, the same button takes the channel out again.
        compose.waitUntil(10_000) { compose.onAllNodes(hasTestTag("groupName")).fetchSemanticsNodes().isEmpty() }
        compose.onNodeWithText("Add to group").performClick()
        waitForText("Animals")
        compose.onNodeWithText("Animals").performClick()
        compose.waitUntil(10_000) { !AppGraph.store.subGroups.value.single().has(url) }
    }

    @Test fun aWholePlaylistCanBeDownloadedAndStopped() {
        val ids = List(4) { "dlTest0000$it" }
        val long = object : ChannelSource by source {
            override suspend fun publicPlaylist(id: String, page: Page?) =
                if (page == null) PlaylistPage("Best otters", "Otter Channel", 4, ids.take(2).map { video(it) }, Page("next"))
                else PlaylistPage("", "", -1, ids.drop(2).map { video(it) }, null)
        }
        val ours = { AppGraph.offline.videos.value.filter { it.video.id in ids } }
        // Nothing is fetched: in offline mode the downloads only wait.
        AppGraph.store.updateSettings { it.copy(offlineMode = true) }
        try {
            val vm = PublicPlaylistViewModel("PLotters123", long)
            compose.setContent { MaterialTheme { PublicPlaylistScreen("PLotters123", {}, {}, vm) } }
            waitForText("Download all")
            compose.onNodeWithText("Download all").performScrollTo().performClick()
            waitForText("Download this playlist?")
            compose.onNodeWithText("Only the sound, which takes far less room").performClick()
            compose.onNodeWithText("Download").performClick()
            compose.waitUntil(10_000) { ours().size == 4 }
            assertEquals(ids, ours().map { it.video.id })
            assertTrue(ours().all { it.kept && it.audioOnly })

            waitForText("Stop downloading")
            compose.onNodeWithText("Stop downloading").performScrollTo().performClick()
            compose.waitUntil(10_000) { ours().isEmpty() }
            waitForText("Download all")
        } finally {
            AppGraph.offline.stopAll(ids)
        }
    }

    @Test fun playingAPlaylistTakesAllOfItAndACopyCanBeKept() {
        var played = emptyList<VideoItem>()
        val vm = PublicPlaylistViewModel("PLotters123", source)
        compose.setContent { MaterialTheme { PublicPlaylistScreen("PLotters123", {}, { played = it }, vm) } }
        waitForText("Play all")
        compose.onNodeWithText("Play all").assertIsDisplayed().performClick()
        compose.waitUntil(10_000) { played.size == 4 }
        assertEquals(listOf("One", "Two", "Three", "Four"), played.map { it.id })

        compose.onNodeWithText("Save to this phone").performClick()
        compose.waitUntil(10_000) { AppGraph.store.playlists.value.isNotEmpty() }
        val saved = AppGraph.store.playlists.value.single()
        assertEquals("Best otters", saved.name)
        assertEquals(4, saved.items.size)
    }
}
