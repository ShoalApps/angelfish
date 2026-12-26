package io.github.shoalapps.swordfish.data

import com.grack.nanojson.JsonParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.schabi.newpipe.extractor.ServiceList

class ChannelSearchTest {
    private fun video(id: String, title: String) =
        """{"itemSectionRenderer":{"contents":[{"videoRenderer":{"videoId":"$id","title":{"runs":[{"text":"$title"}]}}}]}}"""
    private val more = """{"continuationItemRenderer":{"continuationEndpoint":{"continuationCommand":{"token":"MORE"}}}}"""
    private fun read(json: String) = ChannelSearch.parse(ServiceList.YouTube, JsonParser.`object`().from(json))

    @Test fun readsTheSearchTabAndNotTheOthers() {
        val (found, next) = read(
            """{"contents":{"twoColumnBrowseResultsRenderer":{"tabs":[
              {"tabRenderer":{"content":{"sectionListRenderer":{"contents":[${video("bbbbbbbbbbb", "From Home")}]}}}},
              {"expandableTabRenderer":{"content":{"sectionListRenderer":{"contents":[${video("aqz-KE-bpKQ", "Big Buck Bunny")},$more]}}}}]}}}""",
        )
        assertEquals(listOf("Big Buck Bunny"), found.map { it.name })
        assertEquals("MORE", next?.id)
    }

    @Test fun readsLaterPagesToTheEnd() {
        val (found, next) = read(
            """{"onResponseReceivedActions":[{"appendContinuationItemsAction":{"continuationItems":[${video("ccccccccccc", "Another")}]}}]}""",
        )
        assertEquals(listOf("Another"), found.map { it.name })
        assertNull(next)
    }

    @Test fun nothingFoundIsNotAnError() = assertTrue(read("{}").first.isEmpty())
}
