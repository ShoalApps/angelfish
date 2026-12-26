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

/** The search on a channel's own page, which NewPipeExtractor doesn't have. */
object ChannelSearch {
    /** The channel page's Search tab. */
    private const val SEARCH_TAB = "EgZzZWFyY2jyBgQKAloA"

    fun page(service: StreamingService, channelId: String, query: String, page: Page?): Pair<List<InfoItem>, Page?> {
        val body = YoutubeParsingHelper.prepareDesktopJsonBuilder(service.localization, service.contentCountry)
        if (page == null) body.value("browseId", channelId).value("params", SEARCH_TAB).value("query", query)
        else body.value("continuation", page.id)
        return parse(service, YoutubeParsingHelper.getJsonPostResponse("browse", JsonWriter.string(body.done()).toByteArray(), service.localization))
    }

    internal fun parse(service: StreamingService, answer: JsonObject): Pair<List<InfoItem>, Page?> {
        val found = MultiInfoItemsCollector(service.serviceId)
        val timeAgo = service.getTimeAgoParser(service.localization)
        var next: Page? = null

        fun read(item: JsonObject) {
            val lockup = item.getObject("lockupViewModel")
            when {
                item.has("itemSectionRenderer") -> item.getObject("itemSectionRenderer").getArray("contents").filterIsInstance<JsonObject>().forEach(::read)
                item.has("videoRenderer") -> found.commit(YoutubeStreamInfoItemExtractor(item.getObject("videoRenderer"), timeAgo))
                lockup.getString("contentType") == "LOCKUP_CONTENT_TYPE_VIDEO" -> found.commit(YoutubeStreamInfoItemLockupExtractor(lockup, timeAgo))
                item.has("continuationItemRenderer") -> item.getObject("continuationItemRenderer").getObject("continuationEndpoint")
                    .getObject("continuationCommand").getString("token")?.let { next = Page(YoutubeParsingHelper.YOUTUBEI_V1_URL + "browse", it) }
            }
        }
        // The first answer is a whole channel page, with the results in its search tab.
        answer.getObject("contents").getObject("twoColumnBrowseResultsRenderer").getArray("tabs").filterIsInstance<JsonObject>().forEach { tab ->
            tab.getObject("expandableTabRenderer").getObject("content").getObject("sectionListRenderer").getArray("contents")
                .filterIsInstance<JsonObject>().forEach(::read)
        }
        answer.getArray("onResponseReceivedActions").filterIsInstance<JsonObject>().forEach { action ->
            action.getObject("appendContinuationItemsAction").getArray("continuationItems").filterIsInstance<JsonObject>().forEach(::read)
        }
        return ListExtractor.InfoItemsPage(found, next).items to next
    }
}
