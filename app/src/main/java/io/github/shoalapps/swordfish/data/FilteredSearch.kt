package io.github.shoalapps.swordfish.data

import com.grack.nanojson.JsonObject
import com.grack.nanojson.JsonWriter
import org.schabi.newpipe.extractor.InfoItem
import org.schabi.newpipe.extractor.ListExtractor
import org.schabi.newpipe.extractor.MultiInfoItemsCollector
import org.schabi.newpipe.extractor.Page
import org.schabi.newpipe.extractor.StreamingService
import org.schabi.newpipe.extractor.services.youtube.YoutubeParsingHelper
import org.schabi.newpipe.extractor.services.youtube.extractors.YoutubeStreamInfoItemExtractor
import org.schabi.newpipe.extractor.services.youtube.extractors.YoutubeStreamInfoItemLockupExtractor

/**
 * The first page of a search with [SearchOptions], which NewPipeExtractor can't ask for.
 * Later pages carry the options with them, so the extractor fetches those as usual.
 */
object FilteredSearch {
    fun firstPage(service: StreamingService, query: String, options: SearchOptions): Pair<List<InfoItem>, Page?> {
        val body = JsonWriter.string(
            YoutubeParsingHelper.prepareDesktopJsonBuilder(service.localization, service.contentCountry)
                .value("query", query)
                .value("params", options.params())
                .done(),
        ).toByteArray()
        return parse(service, YoutubeParsingHelper.getJsonPostResponse("search", body, service.localization))
    }

    internal fun parse(service: StreamingService, answer: JsonObject): Pair<List<InfoItem>, Page?> {
        val found = MultiInfoItemsCollector(service.serviceId)
        val timeAgo = service.getTimeAgoParser(service.localization)
        var next: Page? = null
        val sections = answer.getObject("contents").getObject("twoColumnSearchResultsRenderer")
            .getObject("primaryContents").getObject("sectionListRenderer").getArray("contents")
        sections.filterIsInstance<JsonObject>().forEach { section ->
            section.getObject("itemSectionRenderer").getArray("contents").filterIsInstance<JsonObject>().forEach { item ->
                val lockup = item.getObject("lockupViewModel")
                if (item.has("videoRenderer")) found.commit(YoutubeStreamInfoItemExtractor(item.getObject("videoRenderer"), timeAgo))
                else if (lockup.getString("contentType") == "LOCKUP_CONTENT_TYPE_VIDEO") found.commit(YoutubeStreamInfoItemLockupExtractor(lockup, timeAgo))
            }
            section.getObject("continuationItemRenderer").getObject("continuationEndpoint")
                .getObject("continuationCommand").getString("token")?.let {
                    next = Page(YoutubeParsingHelper.YOUTUBEI_V1_URL + "search?" + YoutubeParsingHelper.DISABLE_PRETTY_PRINT_PARAMETER, it)
                }
        }
        return ListExtractor.InfoItemsPage(found, next).items to next
    }
}
