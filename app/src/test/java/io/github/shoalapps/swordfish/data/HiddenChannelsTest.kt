package io.github.shoalapps.swordfish.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class HiddenChannelsTest {
    private val id = "UCX6OQ3DkcsbYNE6H8uQQuVA"
    private val byId = listOf(HiddenChannel("https://www.youtube.com/channel/$id", "Some Channel"))
    private val byHandle = listOf(HiddenChannel("https://www.youtube.com/@SomeHandle", "Some Channel"))

    @Test fun idLinksMatchInAnyShape() {
        assertTrue(byId.hides("https://m.youtube.com/channel/$id/videos?view=0", ""))
        assertTrue(byId.hides("/channel/$id", "Renamed"))
    }

    @Test fun handlesIgnoreCapitalsHostAndTabs() {
        assertTrue(byHandle.hides("https://youtube.com/@somehandle/shorts", ""))
        assertTrue(byHandle.hides("/@SOMEHANDLE", ""))
        assertFalse(byHandle.hides("https://www.youtube.com/@somehandle2", ""))
    }

    @Test fun idsKeepTheirCapitals() {
        assertFalse(byId.hides("https://www.youtube.com/channel/${id.lowercase().replaceFirst("uc", "UC")}", ""))
    }

    @Test fun sameNameOnAnotherChannelStays() {
        assertFalse(byId.hides("https://www.youtube.com/channel/UCY1kMZp36IQSyNx_9h4mpCg", "Some Channel"))
    }

    @Test fun nameCountsOnlyWithoutALink() {
        assertTrue(byId.hides(null, " some channel "))
        assertTrue(byId.hides("", "Some Channel"))
        assertFalse(byId.hides(null, "Another"))
    }

    @Test fun blankNamesNeverMatch() {
        val unnamed = listOf(HiddenChannel("https://www.youtube.com/channel/$id", ""))
        assertFalse(unnamed.hides(null, ""))
        assertFalse(unnamed.hides(null, "   "))
    }

    @Test fun nothingHiddenMatchesNothing() {
        assertFalse(emptyList<HiddenChannel>().hides("https://www.youtube.com/channel/$id", "Some Channel"))
    }

    @Test fun keys() {
        assertEquals(id, channelKey("https://www.youtube.com/channel/$id"))
        assertEquals("c/name", channelKey("https://www.youtube.com/c/Name/about"))
        assertNull(channelKey(null))
        assertNull(channelKey("https://www.youtube.com/"))
    }
}
