package io.github.shoalapps.swordfish.data

import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.nio.ByteBuffer
import java.nio.charset.CodingErrorAction
import kotlinx.serialization.json.*

/**
 * Portable, account-free subscription files. No Android I/O or store access.
 * Writes NewPipe's subscription JSON; reads that and Google Takeout's subscriptions.csv.
 */
class SubscriptionCodec {
    data class Decoded(val subs: List<Sub>, val skipped: Int = 0, val duplicates: Int = 0)

    private val json = Json { ignoreUnknownKeys = true }

    /** Read at most the limit plus one byte, even when the provider reports no size. */
    fun read(input: InputStream): Decoded {
        val output = ByteArrayOutputStream()
        val buffer = ByteArray(8192)
        while (output.size() <= MAX_BYTES) {
            val count = input.read(buffer, 0, minOf(buffer.size, MAX_BYTES + 1 - output.size()))
            if (count < 0) break
            if (count == 0) {
                val next = input.read()
                if (next < 0) break
                output.write(next)
            } else output.write(buffer, 0, count)
        }
        return decode(output.toByteArray())
    }

    /** The format is told apart by content: file names and MIME types from pickers can't be relied on. */
    fun decode(bytes: ByteArray): Decoded {
        require(bytes.size <= MAX_BYTES) { "This subscription file is too large. The limit is 2 MB." }
        val text = try {
            Charsets.UTF_8.newDecoder().onMalformedInput(CodingErrorAction.REPORT)
                .onUnmappableCharacter(CodingErrorAction.REPORT).decode(ByteBuffer.wrap(bytes)).toString()
        } catch (_: Exception) {
            throw IllegalArgumentException("This subscription file is not valid UTF-8 text.")
        }.removePrefix("\uFEFF")
        val first = text.firstOrNull { !it.isWhitespace() }
        require(first != null) { "This subscription file is empty." }
        return if (first == '{' || first == '[') decodeJson(text) else decodeCsv(text)
    }

    /** Only channel addresses and names leave the app: no avatars, bells or account data. */
    fun encode(subs: List<Sub>, appVersion: String, appVersionCode: Int): ByteArray {
        require(subs.size <= MAX_ENTRIES) { "There are too many subscriptions to export in one file." }
        val root = buildJsonObject {
            put("app_version", appVersion)
            put("app_version_int", appVersionCode)
            putJsonArray("subscriptions") {
                // Anything that couldn't be imported again is left out rather than written.
                subs.mapNotNull { sub -> channelUrl(sub.url)?.let { it to cleanName(sub.name) } }.forEach { (url, name) ->
                    add(buildJsonObject {
                        put("service_id", YOUTUBE)
                        put("url", url)
                        put("name", name ?: fallbackName(url))
                    })
                }
            }
        }
        val bytes = root.toString().toByteArray(Charsets.UTF_8)
        require(bytes.size <= MAX_BYTES) { "This subscription file is too large. The limit is 2 MB." }
        return bytes
    }

    private fun decodeJson(text: String): Decoded {
        // Bound parser recursion before parsing, including inside unknown fields.
        var depth = 0
        var quoted = false
        var escaped = false
        for (c in text) {
            if (quoted) {
                if (escaped) escaped = false
                else if (c == '\\') escaped = true
                else if (c == '"') quoted = false
            } else when (c) {
                '"' -> quoted = true
                '{', '[' -> { depth++; require(depth <= 32) { "This subscription file is nested too deeply." } }
                '}', ']' -> depth--
            }
        }
        val root = try { json.parseToJsonElement(text) as? JsonObject } catch (_: Exception) { null }
        val records = root?.get("subscriptions") as? JsonArray
        require(records != null) { "This is not a valid subscription file." }
        val found = Collector()
        records.forEach { element ->
            val record = element as? JsonObject
            val service = (record?.get("service_id") as? JsonPrimitive)?.takeIf { !it.isString }?.intOrNull
            val url = if (service == YOUTUBE) string(record.get("url"))?.let(::channelUrl) else null
            found.add(url, string(record?.get("name")))
        }
        return found.result()
    }

    /** Takeout's columns are channel ID, channel URL and title; the header's words follow the account's language. */
    private fun decodeCsv(text: String): Decoded {
        val found = Collector()
        var first = true
        csvRows(text) { row ->
            val id = row[0].trim()
            val url = if (channelIdPattern.matches(id)) channelUrlOf(id) else row.getOrNull(1)?.let(::channelUrl)
            if (first) {
                first = false
                require(url != null || row.size >= 3) {
                    "This is not a subscription file. Choose a subscriptions JSON file or Google Takeout's subscriptions.csv."
                }
                if (url == null) return@csvRows // The header.
            }
            found.add(url, row.getOrNull(2))
        }
        return found.result()
    }

    /**
     * RFC 4180 rows: quoted fields may hold commas, doubled quotes and line breaks.
     * Blank lines are ignored, and only the first three fields of a row are kept.
     */
    private fun csvRows(text: String, onRow: (List<String>) -> Unit) {
        val row = mutableListOf<String>()
        val field = StringBuilder()
        var quoted = false
        var started = false
        fun endField() {
            if (row.size < 3) row += field.toString()
            field.setLength(0)
        }
        fun endRow() {
            if (started) {
                endField()
                onRow(row.toList())
                row.clear()
            }
            started = false
        }
        var i = 0
        while (i < text.length) {
            val c = text[i]
            if (quoted) {
                if (c != '"') field.append(c)
                else if (text.getOrNull(i + 1) == '"') { field.append('"'); i++ }
                else quoted = false
            } else when (c) {
                '\r', '\n' -> endRow()
                ',' -> { started = true; endField() }
                '"' -> { started = true; if (field.isEmpty()) quoted = true else field.append(c) }
                else -> { started = true; field.append(c) }
            }
            i++
        }
        require(!quoted) { "This subscription file is damaged: a quoted field is never closed." }
        endRow()
    }

    /** Keeps the first of each channel, in file order, and counts what was left out. */
    private inner class Collector {
        private val subs = LinkedHashMap<String, Sub>()
        private var skipped = 0
        private var duplicates = 0

        fun add(url: String?, name: String?) {
            if (url == null) { skipped++; return }
            // Channel IDs are case-sensitive; handles and custom names are not.
            val key = if (channelIdOf(url) != null) url else url.lowercase()
            if (key in subs) duplicates++
            else if (subs.size >= MAX_ENTRIES) skipped++
            else subs[key] = Sub(url, name?.let(::cleanName) ?: fallbackName(url))
        }

        fun result() = Decoded(subs.values.toList(), skipped, duplicates)
    }

    /** The canonical https address of a YouTube channel, or null for anything else. */
    private fun channelUrl(raw: String): String? {
        val url = raw.trim()
        if (url.length > MAX_URL) return null
        val path = channelPattern.matchEntire(url)?.groupValues?.get(1) ?: return null
        if (path.substringAfter('/').removePrefix("@").all { it == '.' }) return null
        return "https://www.youtube.com/$path"
    }

    private fun cleanName(name: String): String? {
        val clean = name.map { if (it.isISOControl() || it in '\u202A'..'\u202E' || it in '\u2066'..'\u2069') ' ' else it }
            .joinToString("").trim().take(MAX_NAME)
        // Never leave half of a surrogate pair behind.
        return (if (clean.lastOrNull()?.isHighSurrogate() == true) clean.dropLast(1) else clean).trim().ifEmpty { null }
    }

    /** A channel with no usable title is listed by its ID or handle. */
    private fun fallbackName(url: String) = url.substringAfterLast('/')

    private fun string(value: JsonElement?): String? = (value as? JsonPrimitive)?.takeIf { it.isString }?.content

    private val channelIdPattern = Regex("UC[A-Za-z0-9_-]{22}")

    // The whole address has to match, so look-alike hosts, ports and user info are refused.
    private val channelPattern = Regex(
        "(?i:https?://(?:(?:www|m|music)\\.)?youtube\\.com)/" +
            "(channel/UC[A-Za-z0-9_-]{22}|(?:@|user/|c/)[\\p{L}\\p{M}\\p{N}._%·-]{1,100})" +
            "(?:/(?:featured|videos|shorts|streams|playlists|community|about))?/?(?:[?#]\\S*)?",
    )

    companion object {
        const val MAX_BYTES = 2 * 1024 * 1024
        const val MAX_ENTRIES = 5000
        const val MAX_NAME = 200
        private const val MAX_URL = 2000
        private const val YOUTUBE = 0
    }
}
