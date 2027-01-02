package io.github.shoalapps.swordfish.data

import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.time.LocalDateTime
import java.time.ZoneOffset
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class WatchHistoryFileTest {
    private val zone = ZoneOffset.UTC
    private val now = LocalDateTime.of(2027, 1, 2, 12, 0).toInstant(zone).toEpochMilli()
    private val channel = "https://www.youtube.com/channel/UCaaaaaaaaaaaaaaaaaaaaaa"
    private val evening = LocalDateTime.of(2024, 12, 1, 22, 20, 30).toInstant(zone).toEpochMilli()
    private fun id(n: Int) = "vid%08d".format(n)
    private fun read(text: String, limit: Int = 1000) = read(text.toByteArray(), limit)
    private fun read(bytes: ByteArray, limit: Int = 1000) = WatchHistoryFile(zone, limit).read(ByteArrayInputStream(bytes), now)

    private fun cell(url: String, title: String, date: String = "Dec 1, 2024, 10:20:30\u202FPM GMT", from: String = "YouTube", details: String = "", by: String = "Tides &amp; Co") =
        """<div class="outer-cell mdl-cell mdl-cell--12-col mdl-shadow--2dp"><div class="mdl-grid"><div class="header-cell mdl-cell mdl-cell--12-col"><p class="mdl-typography--title">$from<br></p></div><div class="content-cell mdl-cell mdl-cell--6-col mdl-typography--body-1">Watched <a href="$url">$title</a><br>""" +
            (if (by.isEmpty()) "" else """<a href="$channel">$by</a><br>""") +
            """$date<br></div><div class="content-cell mdl-cell mdl-cell--6-col mdl-typography--body-1 mdl-typography--text-right"></div><div class="content-cell mdl-cell mdl-cell--12-col mdl-typography--caption"><b>Products:</b><br>&emsp;YouTube<br>$details</div></div></div>"""

    private fun page(vararg cells: String) =
        "<html><head><style>${".x{color:red}".repeat(20_000)}</style></head><body><div class=\"mdl-grid\">${cells.joinToString("")}</div></body></html>"

    private fun watch(n: Int) = "https://www.youtube.com/watch?v=${id(n)}"

    private fun record(n: Int, title: String, name: String = "Channel $n", header: String = "YouTube", details: String = "") =
        """{"header":"$header","title":"$title","titleUrl":"https://www.youtube.com/watch?v\u003d${id(n)}","subtitles":[{"name":"$name","url":"$channel"}],"time":"2024-12-01T22:20:30.123Z","products":["YouTube"]$details}"""

    @Test fun thePageIsRead() {
        val found = read(page(cell(watch(1), "Otters &amp; &#39;friends&#39; {live}"), cell(watch(2), "Old tides", "a while ago"), cell(watch(1), "Seen before")))
        assertEquals(listOf(id(1), id(2)), found.videos.map { it.id })
        assertEquals("Otters & 'friends' {live}", found.videos[0].title)
        assertEquals("Tides & Co", found.videos[0].channelName)
        assertEquals(channel, found.videos[0].channelUrl)
        assertEquals("a date that can't be read is left out", mapOf(id(1) to evening), found.times)
    }

    @Test fun adsMusicAndVideosThatAreGoneAreLeftOut() {
        val found = read(page(
            cell(watch(1), "An ad", details = "<b>Details:</b><br>&emsp;From Google Ads<br>"),
            cell("https://music.youtube.com/watch?v=${id(2)}", "A song", from = "YouTube Music"),
            cell(watch(3), watch(3), by = ""),
            cell("https://evil.example/watch?v=${id(4)}", "Elsewhere"),
            cell(watch(5), "How Google Ads works"),
        ))
        assertEquals(listOf("How Google Ads works"), found.videos.map { it.title })
        val json = read("[" + listOf(
            record(1, "Watched An ad", details = ""","details":[{"name":"From Google Ads"}]"""),
            record(2, "Watched A song", header = "YouTube Music"),
            """{"header":"YouTube","title":"Watched a video that has been removed","time":"2024-12-01T22:20:30Z"}""",
            record(3, "Watched https://www.youtube.com/watch?v=${id(3)}"),
            record(4, "Watched \\\"Quotes\\\" and }"),
        ).joinToString(",\n") + "]")
        assertEquals(listOf("\"Quotes\" and }"), json.videos.map { it.title })
        assertEquals(evening + 123, json.times[id(4)])
    }

    @Test fun theWordsAroundATitleGoInAnyLanguage() {
        val german = read((1..25).joinToString(",", "[", "]") { record(it, "$it. Teil${"!".repeat(it % 3)} angesehen") })
        assertEquals(listOf("1. Teil!", "2. Teil!!", "3. Teil"), german.videos.take(3).map { it.title })
        // Too few to tell a shared word from the sentence.
        assertEquals("Lo que has visto", read("[${record(1, "Lo que has visto")}]").videos.single().title)
    }

    @Test fun datesInOtherLanguages() {
        val file = WatchHistoryFile(zone)
        listOf(
            "Dec 1, 2024, 10:20:30 PM GMT", "1 Dec 2024, 22:20:30 GMT", "01.12.2024, 22:20:30 MEZ", "1 déc. 2024, 22:20:30 UTC", "1 dic 2024, 22:20:30 CET",
            "1 de dez. de 2024, 22:20:30 BRT", "1 дек. 2024 г., 22:20:30 MSK", "2024/12/01 22:20:30 JST", "2024. 12. 1. 오후 10:20:30 KST", "1 Ara 2024 22:20:30 TRT", "1 gru 2024, 22:20:30 CET",
        ).forEach { assertEquals(it, evening, file.dateOf(it)) }
        assertEquals(LocalDateTime.of(2024, 9, 3, 0, 5, 1).toInstant(zone).toEpochMilli(), file.dateOf("Sept 3, 2024, 12:05:01 AM PDT"))
        assertEquals(LocalDateTime.of(2024, 7, 3, 9, 5, 1).toInstant(zone).toEpochMilli(), file.dateOf("3 juil. 2024, 09:05:01 CEST"))
        assertEquals(LocalDateTime.of(2024, 6, 3, 9, 5, 1).toInstant(zone).toEpochMilli(), file.dateOf("3 juin 2024, 09:05:01 CEST"))
        assertNull(file.dateOf("yesterday"))
        assertNull(file.dateOf("31.02.2024, 10:00:00"))
    }

    @Test fun theHistoryIsFoundInTheZip() {
        val out = ByteArrayOutputStream()
        ZipOutputStream(out).use { zip ->
            mapOf(
                "Takeout/archive_browser.html" to "<html>Nothing</html>",
                "Takeout/YouTube/playlists/otters.csv" to "a,b",
                "Takeout/YouTube/Verlauf/Suchverlauf.html" to page(cell("https://www.youtube.com/results?search_query=otters", "otters")),
                "Takeout/YouTube/Verlauf/Wiedergabeverlauf.html" to page(*(1..60).map { cell(watch(it), "Video $it") }.toTypedArray()),
            ).forEach { (name, text) -> zip.putNextEntry(ZipEntry(name)); zip.write(text.toByteArray()); zip.closeEntry() }
        }
        assertEquals((1..60).map(::id), read(out.toByteArray()).videos.map { it.id })
    }

    @Test fun onlyTheNewestAreTakenAndTheRestIsNotRead() {
        val head = page(*(1..30).map { cell(watch(it), "Video $it") }.toTypedArray()).toByteArray()
        var served = 0L
        val endless = object : java.io.InputStream() {
            override fun read(): Int = ByteArray(1).let { read(it, 0, 1); it[0].toInt() and 0xFF }
            override fun read(b: ByteArray, off: Int, len: Int): Int {
                check(served < head.size + 1_000_000) { "Read on past what was needed" }
                for (i in 0 until len) { b[off + i] = if (served < head.size) head[served.toInt()] else ' '.code.toByte(); served++ }
                return len
            }
        }
        assertEquals((1..10).map(::id), WatchHistoryFile(zone, 10).read(endless, now).videos.map { it.id })
    }

    @Test fun otherFilesGiveNothing() {
        listOf("", "hello", "[", "[1,2]", "{}", "[{\"a\":{}}]", "<html></html>", "PK", "[" + "{\"a\":".repeat(50)).forEach {
            assertTrue(it, read(it).videos.isEmpty())
        }
    }
}
