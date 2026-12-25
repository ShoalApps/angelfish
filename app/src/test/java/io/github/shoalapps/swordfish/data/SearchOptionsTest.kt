package io.github.shoalapps.swordfish.data

import com.grack.nanojson.JsonParser
import org.junit.Assert.*
import org.junit.Test
import org.schabi.newpipe.extractor.ServiceList
import java.util.Base64

class SearchOptionsTest {
    private fun bytes(o: SearchOptions) = Base64.getUrlDecoder().decode(o.params().replace("%3D", "=")).toList().map { it.toInt() and 0xFF }

    @Test fun plainVideosMatchTheExtractorsOwnValue() {
        assertFalse(SearchOptions().active)
        assertEquals("EgIQAfABAQ%3D%3D", SearchOptions().params())
    }

    @Test fun eachChoiceGoesInItsOwnField() {
        assertEquals("EgQIAxAB8AEB", SearchOptions(date = SearchOptions.UploadDate.WEEK).params())
        assertEquals(listOf(0x12, 4, 0x10, 1, 0x18, 2, 0xF0, 1, 1), bytes(SearchOptions(length = SearchOptions.Length.LONG)))
        assertEquals(listOf(8, 3, 0x12, 2, 0x10, 1, 0xF0, 1, 1), bytes(SearchOptions(order = SearchOptions.Order.POPULARITY)))
        assertEquals(
            listOf(8, 3, 0x12, 6, 8, 2, 0x10, 1, 0x18, 4, 0xF0, 1, 1),
            bytes(SearchOptions(SearchOptions.UploadDate.TODAY, SearchOptions.Length.SHORT, SearchOptions.Order.POPULARITY)),
        )
    }

    @Test fun readsVideosAndWhereToCarryOn() {
        val answer = JsonParser.`object`().from(
            """{"contents":{"twoColumnSearchResultsRenderer":{"primaryContents":{"sectionListRenderer":{"contents":[
              {"itemSectionRenderer":{"contents":[
                {"videoRenderer":{"videoId":"aqz-KE-bpKQ","title":{"runs":[{"text":"Big Buck Bunny"}]}}},
                {"channelRenderer":{"channelId":"UCxxxxxxxxxxxxxxxxxxxxxx"}}]}},
              {"continuationItemRenderer":{"continuationEndpoint":{"continuationCommand":{"token":"MORE"}}}}]}}}}}""",
        )
        val (found, next) = FilteredSearch.parse(ServiceList.YouTube, answer)
        assertEquals(listOf("Big Buck Bunny"), found.map { it.name })
        assertEquals("MORE", next?.id)
    }

    @Test fun anEmptyAnswerIsNoResults() {
        val (found, next) = FilteredSearch.parse(ServiceList.YouTube, JsonParser.`object`().from("{}"))
        assertTrue(found.isEmpty())
        assertNull(next)
    }
}
