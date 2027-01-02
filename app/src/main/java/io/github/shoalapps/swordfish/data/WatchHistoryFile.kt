package io.github.shoalapps.swordfish.data

import java.io.InputStream
import java.io.PushbackInputStream
import java.io.Reader
import java.text.DateFormatSymbols
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import java.util.Locale
import java.util.zip.ZipInputStream
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

/**
 * Reads the watch history that Google Takeout gives: watch-history.html or .json, or the zip either came in.
 * The newest videos come first in both, so reading stops once there are enough. Files of hundreds of megabytes
 * are read a piece at a time. No Android I/O or store access.
 */
class WatchHistoryFile(private val zone: ZoneId = ZoneId.systemDefault(), private val limit: Int = Backup.MAX_HISTORY) {
    /** [times] is when each was watched, by id (epoch millis). A date that can't be read is left out. */
    data class Found(val videos: List<VideoItem>, val times: Map<String, Long>)

    private class Watched(val id: String, val title: String, val channel: String, val channelUrl: String?, val at: Long?)

    fun read(input: InputStream, nowMs: Long = System.currentTimeMillis()): Found {
        val start = PushbackInputStream(input.buffered(), 2)
        val first = start.read()
        val second = if (first < 0) -1 else start.read()
        if (second >= 0) start.unread(second)
        if (first >= 0) start.unread(first)
        val watched = if (first == 'P'.code && second == 'K'.code) fromZip(start) else entries(start)
        return Found(
            watched.map { w ->
                VideoItem(
                    url = "https://www.youtube.com/watch?v=${w.id}", id = w.id, title = w.title, channelName = w.channel,
                    channelUrl = w.channelUrl, thumbnail = "https://i.ytimg.com/vi/${w.id}/hqdefault.jpg",
                )
            },
            watched.mapNotNull { w -> w.at?.takeIf { it in 1..nowMs }?.let { w.id to it } }.toMap(),
        )
    }

    /** File names follow the account's language, so the history is told apart from the other files by what is in it. */
    private fun fromZip(input: InputStream): List<Watched> {
        var best = emptyList<Watched>()
        val zip = ZipInputStream(input)
        while (best.size < ENOUGH) {
            val entry = zip.nextEntry ?: break
            val name = entry.name.lowercase()
            if (entry.isDirectory || !(name.endsWith(".html") || name.endsWith(".json"))) continue
            val here = entries(zip)
            if (here.size > best.size) best = here
        }
        return best
    }

    private fun entries(input: InputStream): List<Watched> {
        val reader = input.reader().buffered()
        var first: Int
        do { first = reader.read() } while (first == 0xFEFF || (first >= 0 && first.toChar().isWhitespace()))
        return when (first) {
            '['.code -> fromJson(reader)
            '<'.code -> fromHtml(reader)
            else -> emptyList()
        }
    }

    // ---- JSON ----

    private fun fromJson(reader: Reader): List<Watched> {
        val found = LinkedHashMap<String, Watched>()
        eachObject(reader) { text ->
            runCatching { json.parseToJsonElement(text) as? JsonObject }.getOrNull()?.let(::fromJson)?.let { found.putIfAbsent(it.id, it) }
            found.size < limit
        }
        return found.values.toList().withoutWatched()
    }

    private fun fromJson(record: JsonObject): Watched? {
        if (record.string("header")?.contains("Music") == true) return null
        if (record.objects("details").any { it.string("name")?.contains(ADS) == true }) return null
        val url = record.string("titleUrl") ?: return null
        val channel = record.objects("subtitles").firstOrNull() ?: return null
        val at = record.string("time")?.let { runCatching { Instant.parse(it).toEpochMilli() }.getOrNull() }
        return watched(url, record.string("title"), channel.string("name"), channel.string("url"), at)
    }

    /** Gives [onObject] each object in the array without holding the whole file. It says whether to go on. */
    private fun eachObject(reader: Reader, onObject: (String) -> Boolean) {
        val text = StringBuilder()
        var depth = 0
        var quoted = false
        var escaped = false
        while (true) {
            val next = reader.read()
            if (next < 0) return
            val c = next.toChar()
            if (depth > 0) text.append(c)
            when {
                escaped -> escaped = false
                quoted -> if (c == '\\') escaped = true else if (c == '"') quoted = false
                c == '"' -> quoted = true
                c == '{' -> { if (depth++ == 0) text.append(c) }
                c == '}' -> if (depth > 0 && --depth == 0) {
                    if (!onObject(text.toString())) return
                    text.setLength(0)
                }
            }
            // Nothing in a watch history is this long or this deep, so it is some other file.
            if (text.length > MAX_RECORD || depth > 16) return
        }
    }

    /**
     * In JSON a title is a sentence, "Watched Otters at play", in the account's language. With enough videos
     * from different channels, whatever words all the titles share are that sentence.
     */
    private fun List<Watched>.withoutWatched(): List<Watched> {
        val titles = map { it.title }
        var before = if (titles.all { it.startsWith(WATCHED) }) WATCHED.length else 0
        var after = 0
        if (before == 0 && size >= 20 && distinctBy { it.channel }.size >= 5) {
            before = titles.reduce { a, b -> a.commonPrefixWith(b) }.length
            after = titles.map { it.drop(before) }.reduce { a, b -> a.commonSuffixWith(b) }.length
        }
        return mapNotNull { w ->
            val title = w.title.drop(before).dropLast(after).trim()
            if (title.isEmpty() || title.startsWith("https://")) null else Watched(w.id, title, w.channel, w.channelUrl, w.at)
        }
    }

    // ---- HTML ----

    private fun fromHtml(reader: Reader): List<Watched> {
        val found = LinkedHashMap<String, Watched>()
        val text = StringBuilder()
        val buffer = CharArray(64 * 1024)
        var inEntry = false
        while (found.size < limit) {
            val count = reader.read(buffer)
            if (count > 0) text.append(buffer, 0, count)
            while (found.size < limit) {
                val end = text.indexOf(ENTRY)
                if (end < 0 && count >= 0) break
                val record = if (end < 0) text.toString() else text.substring(0, end)
                text.delete(0, if (end < 0) text.length else end + ENTRY.length)
                if (inEntry) fromHtml(record)?.let { found.putIfAbsent(it.id, it) }
                inEntry = true
                if (end < 0) break
            }
            if (count < 0) break
            // The page's styles come before the first entry; only the end of them could hold the start of a marker.
            if (!inEntry) text.delete(0, maxOf(0, text.length - ENTRY.length))
            else if (text.length > MAX_RECORD) break
        }
        return found.values.toList()
    }

    private fun fromHtml(record: String): Watched? {
        val cell = record.indexOf("content-cell").takeIf { it >= 0 } ?: return null
        val end = record.indexOf("</div>", cell).takeIf { it >= 0 } ?: return null
        if (record.substring(0, cell).contains("YouTube Music") || record.indexOf(ADS, end) >= 0) return null
        val body = record.substring(cell, end)
        val links = link.findAll(body).toList()
        if (links.size < 2) return null
        val (url, title) = links[0].destructured
        val (channelUrl, channel) = links[1].destructured
        if (title.startsWith("https://")) return null // A video that is gone has its address for a title.
        return watched(plain(url), plain(title), plain(channel), plain(channelUrl), dateOf(plain(body.substring(links[1].range.last + 1))))
    }

    /** "Dec 1, 2024, 10:20:30 PM GMT", in the order, words and digits of the account's language. */
    internal fun dateOf(text: String): Long? {
        val time = clock.find(text) ?: return null
        val day = text.substring(0, time.range.first)
        val numbers = number.findAll(day).map { it.value.toInt() }.toList()
        val year = numbers.firstOrNull { it in 2005..2100 } ?: return null
        val rest = numbers - year
        val month = word.findAll(day.lowercase()).firstNotNullOfOrNull { w -> months[w.value.take(4)] ?: months[w.value.take(3)] }
        val (m, d) = when {
            month != null -> month to (rest.firstOrNull() ?: return null)
            rest.size < 2 -> return null
            numbers.first() == year -> rest[0] to rest[1]
            else -> rest[1] to rest[0]
        }
        val (h, min, s) = time.destructured
        var hour = h.toInt()
        val late = afternoon.containsMatchIn(text)
        if (late && hour < 12) hour += 12
        else if (!late && hour == 12 && morning.containsMatchIn(text)) hour = 0
        return runCatching { LocalDateTime.of(year, m, d, hour, min.toInt(), s.toInt()).atZone(zone).toInstant().toEpochMilli() }.getOrNull()
    }

    private fun plain(html: String) = entity.replace(tag.replace(html, " ")) { e ->
        when (val name = e.groupValues[1].lowercase()) {
            "amp" -> "&"; "lt" -> "<"; "gt" -> ">"; "quot" -> "\""; "apos" -> "'"; "nbsp", "emsp" -> " "
            else -> {
                val code = if (name.startsWith("#x")) name.drop(2).toIntOrNull(16) else name.drop(1).toIntOrNull()
                if (!name.startsWith("#") || code == null || !Character.isValidCodePoint(code)) e.value else String(Character.toChars(code))
            }
        }
    }

    // ---- Both ----

    /** The file could come from anyone, so addresses are rebuilt from their ids, and anything else is refused. */
    private fun watched(url: String, title: String?, channel: String?, channelUrl: String?, at: Long?): Watched? {
        val id = video.find(url)?.groupValues?.get(1) ?: return null
        val name = clean(title) ?: return null
        return Watched(id, name, clean(channel).orEmpty(), channelUrl?.let { channelId.find(it) }?.let { channelUrlOf(it.groupValues[1]) }, at)
    }

    private fun clean(text: String?): String? = text?.map { if (it.isISOControl() || it in '\u202A'..'\u202E' || it in '\u2066'..'\u2069') ' ' else it }
        ?.joinToString("")?.trim()?.take(MAX_TEXT)?.let { if (it.lastOrNull()?.isHighSurrogate() == true) it.dropLast(1) else it }?.ifEmpty { null }

    private fun JsonObject.string(name: String) = (this[name] as? JsonPrimitive)?.takeIf { it.isString }?.content
    private fun JsonObject.objects(name: String) = (this[name] as? JsonArray).orEmpty().mapNotNull { e: JsonElement -> e as? JsonObject }

    companion object {
        /** As many as this in one file of a zip is surely the history. */
        private const val ENOUGH = 50
        private const val MAX_RECORD = 256 * 1024
        private const val MAX_TEXT = 300
        private const val ENTRY = "outer-cell"
        private const val WATCHED = "Watched "
        /** A brand name, so it reads the same in every language. */
        private const val ADS = "Google Ads"
        private val json = Json { ignoreUnknownKeys = true }
        private val video = Regex("""^https?://(?:www\.|m\.)?youtube\.com/(?:watch\?(?:\S*&)?v=|shorts/)([A-Za-z0-9_-]{11})(?![A-Za-z0-9_-])""")
        private val channelId = Regex("""^https?://(?:www\.)?youtube\.com/channel/(UC[A-Za-z0-9_-]{22})$""")
        private val link = Regex("""<a\s[^>]*?href="([^"]*)"[^>]*>(.*?)</a>""", RegexOption.DOT_MATCHES_ALL)
        private val tag = Regex("<[^>]*>")
        private val entity = Regex("&(#?\\w{1,8});")
        private val clock = Regex("""(\d{1,2})[:.](\d{2})[:.](\d{2})(?!\d)""")
        private val number = Regex("""\d+""")
        private val word = Regex("""\p{L}{3,}""")
        private val afternoon = Regex("""(?i)\bp\.?\s?m\b|오후|午後|下午""")
        private val morning = Regex("""(?i)\ba\.?\s?m\b|오전|午前|上午""")

        /** Month names by their first letters, English first and then the phone's own language. */
        private val months: Map<String, Int> by lazy {
            val map = HashMap<String, Int>()
            (listOf(Locale.ENGLISH, Locale.getDefault()) + listOf("es", "fr", "de", "it", "pt", "nl", "pl", "ru", "tr", "sv").map { Locale.forLanguageTag(it) }).forEach { l ->
                val names = DateFormatSymbols.getInstance(l)
                listOf(names.shortMonths, names.months).forEach { list ->
                    list.take(12).forEachIndexed { i, name ->
                        val letters = name.lowercase().filter { it.isLetter() }
                        // French juin and juillet, and Italian giugno and its neighbours, need the fourth letter.
                        if (letters.length >= 3) { map.putIfAbsent(letters.take(4), i + 1); map.putIfAbsent(letters.take(3), i + 1) }
                    }
                }
            }
            map
        }
    }
}
