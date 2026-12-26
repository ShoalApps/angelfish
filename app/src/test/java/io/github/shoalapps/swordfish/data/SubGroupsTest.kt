package io.github.shoalapps.swordfish.data

import org.junit.Assert.*
import org.junit.Test

class SubGroupsTest {
    private val a = "https://www.youtube.com/channel/UCaaaaaaaaaaaaaaaaaaaaaa"
    private val b = "https://www.youtube.com/channel/UCbbbbbbbbbbbbbbbbbbbbbb"
    private val music = SubGroup("1", "Music", setOf(channelKey(a)!!))
    private fun video(id: String, channel: String?, at: Long? = null, seconds: Long = 0) =
        VideoItem(url = "https://www.youtube.com/watch?v=$id", id = id, title = id, channelName = "x", channelUrl = channel, uploadedEpoch = at, durationSec = seconds)

    @Test fun aChannelIsFoundHoweverItIsLinked() {
        assertTrue(music.has("$a/videos"))
        assertTrue(music.has("http://m.youtube.com/channel/UCaaaaaaaaaaaaaaaaaaaaaa"))
        assertFalse(music.has(b))
        assertFalse(music.has(null))
        assertEquals(listOf("A"), music.members(listOf(Sub(a, "A"), Sub(b, "B"))).map { it.name })
    }

    @Test fun withoutUploadsTheFeedIsFilteredInItsOwnOrder() {
        val feed = listOf(video("2", a), video("3", b), video("1", a))
        assertEquals(listOf("2", "1"), music.videos(feed, emptyList()).map { it.id })
    }

    @Test fun uploadsReachFurtherBackWithoutRepeatsOrLosingDetails() {
        val feed = listOf(video("live", a), video("new", a, seconds = 90), video("other", b))
        val uploads = listOf(video("old", a, 10), video("new", a, 50), video("old", a, 10))
        val shown = music.videos(feed, uploads)
        assertEquals(listOf("live", "new", "old"), shown.map { it.id })
        assertEquals(90L, shown[1].durationSec)
        assertEquals(50L, shown[1].uploadedEpoch)
    }

    @Test fun savingAddsOrReplaces() {
        val study = SubGroup("2", "Study", emptySet())
        val both = listOf(music).with(study)
        assertEquals(listOf(music, study), both)
        assertEquals(listOf("Songs", "Study"), both.with(music.copy(name = "Songs")).map { it.name })
    }
}
