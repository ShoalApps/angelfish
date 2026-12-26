package io.github.shoalapps.swordfish.data

import io.github.shoalapps.swordfish.ui.screens.ShortsLaunch
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.schabi.newpipe.extractor.linkhandler.ListLinkHandler
import org.schabi.newpipe.extractor.playlist.PlaylistInfoItem

class ChannelPagesTest {
    private fun handler(filter: String) = ListLinkHandler("u", "u", "id", listOf(filter), "")
    private fun short(id: String) = VideoItem(url = "https://www.youtube.com/shorts/$id", id = id, title = id, channelName = "x", isShort = true)
    private fun List<VideoItem>.ids() = joinToString("") { it.id }

    @Test fun tabsKeepTheirOrderAndLeaveOutTheUnknown() {
        val tabs = ChannelTab.of(listOf("playlists", "albums", "shorts", "videos").map(::handler))
        assertEquals(listOf(ChannelTab.VIDEOS, ChannelTab.SHORTS, ChannelTab.PLAYLISTS), tabs.keys.toList())
    }

    @Test fun playlistsAreKnownByTheirId() {
        val id = "PLbpi6ZahtOH6Ar_3GPy3workDXoJFPDXR"
        assertEquals(id, playlistIdOf("https://www.youtube.com/playlist?list=$id&si=x"))
        assertNull("Watch later is private", playlistIdOf("https://www.youtube.com/playlist?list=WL"))
        val item = PlaylistInfoItem(0, "https://www.youtube.com/playlist?list=$id", "Otters").apply { streamCount = 12 }
        assertEquals(PlaylistItem(id, "Otters", null, 12), item.toPlaylist())
        assertNull(PlaylistInfoItem(0, "https://www.youtube.com/show/x", "A show").toPlaylist())
    }

    @Test fun aChannelsShortsFollowTheOneThatWasOpened() {
        val feed = listOf("a", "b", "c", "d").map(::short)
        val (list, at) = ShortsLaunch.place(feed, "b", short("x"), listOf(short("y"), short("a"), short("d")))
        assertEquals("bxyadc", list.ids())
        assertEquals("x", list[at].id)
    }

    @Test fun oneShortAloneGoesNextOrToWhereItAlreadyIs() {
        val feed = listOf("a", "b", "c").map(::short)
        assertEquals("abxc" to 2, ShortsLaunch.place(feed, "b", short("x"), emptyList()).let { it.first.ids() to it.second })
        assertEquals("abc" to 2, ShortsLaunch.place(feed, "a", short("c"), emptyList()).let { it.first.ids() to it.second })
    }

    @Test fun openingTheCurrentShortFromItsChannelKeepsItInPlace() {
        val (list, at) = ShortsLaunch.place(listOf("a", "b", "c").map(::short), "b", short("b"), listOf(short("y")))
        assertEquals("abyc", list.ids())
        assertEquals(1, at)
    }
}
