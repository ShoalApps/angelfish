package io.github.shoalapps.swordfish.data

import java.io.ByteArrayInputStream
import org.junit.Assert.*
import org.junit.Test

class SubscriptionCodecTest {
    private val codec = SubscriptionCodec()
    private val idA = "UC" + "a".repeat(22)
    private val idB = "UC" + "B_-1".repeat(5) + "xy"
    private val urlA = "https://www.youtube.com/channel/$idA"
    private val urlB = "https://www.youtube.com/channel/$idB"
    private val header = "Channel Id,Channel Url,Channel Title"
    private fun decode(text: String) = codec.decode(text.toByteArray(Charsets.UTF_8))
    private fun entry(url: String = urlA, name: String = "A", service: String = "0") =
        """{"service_id":$service,"url":"$url","name":"$name"}"""
    private fun document(vararg entries: String) =
        """{"app_version":"0.27.0","app_version_int":1000,"subscriptions":[${entries.joinToString(",")}]}"""
    private fun rejects(action: () -> Unit): String {
        try {
            action()
        } catch (e: IllegalArgumentException) {
            return e.message.orEmpty()
        }
        throw AssertionError("Expected an invalid subscription file to be rejected")
    }

    @Test fun exportIsNewPipesFormatAndRoundTrips() {
        val subs = listOf(Sub(urlA, "Café 🎵 \"quoted\", \\slash", "private-avatar", NotificationMode.ALL), Sub(urlB, "B"))
        val encoded = codec.encode(subs, "0.1.7", 7)
        val text = encoded.toString(Charsets.UTF_8)
        assertTrue(text.startsWith("""{"app_version":"0.1.7","app_version_int":7,"subscriptions":[{"service_id":0,"url":"$urlA","name":"""))
        listOf("avatar", "notifications", "ALL").forEach { assertFalse(it, text.contains(it)) }
        val decoded = codec.decode(encoded)
        assertEquals(subs.map { it.url to it.name }, decoded.subs.map { it.url to it.name })
        assertTrue(decoded.subs.all { it.avatar == null && it.notifications == NotificationMode.NONE })
        assertEquals(0, decoded.skipped)
        assertTrue(codec.decode(codec.encode(emptyList(), "1", 1)).subs.isEmpty())
    }

    @Test fun exportNeverWritesOtherAddressesAndAlwaysWritesAName() {
        val decoded = codec.decode(codec.encode(listOf(Sub("content://private", "secret"), Sub(urlA, "  ")), "1", 1))
        assertEquals(listOf(Sub(urlA, idA)), decoded.subs)
        assertEquals(0, decoded.skipped)
    }

    @Test fun exportLimitsAreEnforced() {
        rejects { codec.encode(List(SubscriptionCodec.MAX_ENTRIES + 1) { Sub(urlA, "A") }, "1", 1) }
        val long = "€".repeat(SubscriptionCodec.MAX_NAME)
        rejects { codec.encode(List(SubscriptionCodec.MAX_ENTRIES) { Sub(urlA, long) }, "1", 1) }
    }

    @Test fun newPipeFilesKeepOnlyYouTube() {
        val decoded = decode(document(
            entry(), entry("https://soundcloud.com/someone", "S", "1"), entry(urlB, "wrong service", "2"),
            entry(urlB, "string service", "\"0\""), """{"url":"$urlB","name":"no service"}""",
        ))
        assertEquals(listOf(Sub(urlA, "A")), decoded.subs)
        assertEquals(4, decoded.skipped)
    }

    @Test fun brokenJsonEntriesDoNotLoseNeighbours() {
        val decoded = decode(document(
            "null", "42", "[]", "{}", """{"service_id":0,"url":42,"name":"x"}""", """{"service_id":0}""",
            entry(), """{"service_id":0,"url":"$urlB","name":false,"extra":{}}""",
        ))
        assertEquals(listOf(Sub(urlA, "A"), Sub(urlB, idB)), decoded.subs)
        assertEquals(6, decoded.skipped)
    }

    @Test fun malformedJsonIsRejected() {
        listOf("{", "[]", "[1]", "{}", """{"subscriptions":{}}""", """{"subscriptions":null}""",
            """{"subscriptions":[]} trailing""", """{"version":1,"playlists":[]}""").forEach { text -> rejects { decode(text) } }
        assertTrue(decode("""{"subscriptions":[]}""").subs.isEmpty())
    }

    @Test fun hostileAddressesAreRefused() {
        listOf(
            "", "file:///etc/passwd", "content://private", "javascript:alert(1)", "intent://youtube.com/@a",
            "https://evil.example/channel/$idA", "https://youtube.com.evil.example/@a", "https://evilyoutube.com/@a",
            "https://youtube.com@evil.example/@a", "https://user@youtube.com/@a", "https://youtube.com:8080/@a",
            "https://evil.example/?u=https://youtube.com/@a", "//youtube.com/@a", "youtube.com/@a",
            "https://www.youtube.com", "https://www.youtube.com/", "https://www.youtube.com/watch?v=abcdefghijk",
            "https://www.youtube.com/playlist?list=PL1", "https://www.youtube.com/redirect?q=https://evil.example",
            "https://www.youtube.com/channel/UCshort", "https://www.youtube.com/channel/${idA}x",
            "https://www.youtube.com/channel/HC" + "a".repeat(22), "https://www.youtube.com/@",
            "https://www.youtube.com/@..", "https://www.youtube.com/user/..", "https://www.youtube.com/c/",
            "https://www.youtube.com/@a/../../watch", "https://www.youtube.com/@a b", "https://www.youtube.com/@a\\\\b",
            "https://www.youtube.com/@a\\nhttps://evil.example", "https://www.youtube.com/@" + "a".repeat(101),
            "https://www.youtube.com/@a?" + "q".repeat(3000),
        ).forEach { bad ->
            val decoded = decode(document(entry(bad)))
            assertTrue(bad, decoded.subs.isEmpty())
            assertEquals(bad, 1, decoded.skipped)
        }
    }

    @Test fun channelAddressesAreMadeCanonical() {
        mapOf(
            "http://www.youtube.com/channel/$idA" to urlA,
            "HTTPS://M.YouTube.com/channel/$idA/videos?view=0#x" to urlA,
            "  https://youtube.com/channel/$idA/  " to urlA,
            "https://music.youtube.com/channel/$idA" to urlA,
            "https://www.youtube.com/@Some.Handle_1-x" to "https://www.youtube.com/@Some.Handle_1-x",
            "https://youtube.com/@日本語" to "https://www.youtube.com/@日本語",
            "https://www.youtube.com/user/OldName/featured" to "https://www.youtube.com/user/OldName",
            "https://www.youtube.com/c/Custom?sub_confirmation=1" to "https://www.youtube.com/c/Custom",
        ).forEach { (from, to) -> assertEquals(from, to, decode(document(entry(from))).subs.single().url) }
    }

    @Test fun duplicatesAreDroppedKeepingTheFirst() {
        val upperId = "UC" + "A".repeat(22)
        val decoded = decode(document(
            entry(name = "first"), entry("http://youtube.com/channel/$idA/", "second"),
            entry("https://www.youtube.com/@Name", "h"), entry("https://www.youtube.com/@name", "h2"),
            entry("https://www.youtube.com/channel/$upperId", "other case is another ID"),
        ))
        assertEquals(listOf("first", "h", "other case is another ID"), decoded.subs.map { it.name })
        assertEquals(2, decoded.duplicates)
        assertEquals(0, decoded.skipped)
    }

    @Test fun namesAreTrimmedCleanedAndBounded() {
        fun name(value: String) = decode(document(entry(name = value))).subs.single().name
        assertEquals("A", name("  A \\t "))
        assertEquals("A B C", name("A\\nB\\u202eC"))
        assertEquals(idA, name(" \\u0000 "))
        assertEquals(SubscriptionCodec.MAX_NAME, name("n".repeat(1000)).length)
        assertEquals("n".repeat(SubscriptionCodec.MAX_NAME - 1), name("n".repeat(SubscriptionCodec.MAX_NAME - 1) + "🎵"))
    }

    @Test fun entryCountIsBounded() {
        val rows = (1..SubscriptionCodec.MAX_ENTRIES + 3).joinToString("\n") {
            "UC${it.toString().padStart(22, '0')},,n$it"
        }
        val decoded = decode("$header\n$rows\nUC${"1".padStart(22, '0')},,again")
        assertEquals(SubscriptionCodec.MAX_ENTRIES, decoded.subs.size)
        assertEquals(3, decoded.skipped)
        assertEquals(1, decoded.duplicates)
    }

    @Test fun takeoutCsvWithBomCrlfAndQuotes() {
        val decoded = decode("\uFEFF$header\r\n" +
            "$idA,http://www.youtube.com/channel/$idA,\"Comma, \"\"quotes\"\" and\r\nlines\"\r\n" +
            "\"$idB\",\"http://www.youtube.com/channel/$idB\",Plain\r\n\r\n")
        assertEquals(listOf(Sub(urlA, "Comma, \"quotes\" and  lines"), Sub(urlB, "Plain")), decoded.subs)
        assertEquals(0, decoded.skipped)
        assertEquals(0, decoded.duplicates)
    }

    @Test fun localisedHeadersOtherLineEndingsAndNoHeader() {
        listOf("ID de canal,URL del canal,Título del canal", "チャンネル ID,チャンネルの URL,チャンネルのタイトル",
            "\"Kanal-ID\",\"Kanal-URL\",\"Kanaltitel\"").forEach { localised ->
            assertEquals(listOf(Sub(urlA, "A")), decode("$localised\n$idA,x,A").subs)
            assertEquals(0, decode("$localised\n$idA,x,A").skipped)
        }
        assertEquals(listOf(Sub(urlA, "A"), Sub(urlB, "B")), decode("$idA,x,A\r$idB,x,B").subs)
    }

    @Test fun brokenCsvRowsAreSkippedAndCounted() {
        val decoded = decode("$header\nnot-an-id,https://evil.example/,Bad\n,,\njunk\n" +
            "bad,https://www.youtube.com/@byUrl,By URL\n$idA\n$idB,x,B,extra,columns")
        assertEquals(listOf(Sub("https://www.youtube.com/@byUrl", "By URL"), Sub(urlA, idA), Sub(urlB, "B")), decoded.subs)
        assertEquals(3, decoded.skipped)
        assertTrue(decode(header).subs.isEmpty())
    }

    @Test fun unrelatedAndUnterminatedTextIsRejected() {
        listOf("hello", "<html><body>no</body></html>", "name\nvalue").forEach { rejects { decode(it) } }
        assertTrue(rejects { decode("$header\n$idA,x,\"never closed") }.contains("never closed"))
        assertTrue(decode("a,b,c\n1,2,3").subs.isEmpty())
    }

    @Test fun emptyOversizedNonUtf8AndDeeplyNestedFilesAreRejected() {
        listOf("", " \r\n ", "\uFEFF").forEach { rejects { decode(it) } }
        rejects { codec.decode(ByteArray(SubscriptionCodec.MAX_BYTES + 1)) }
        rejects { codec.decode(byteArrayOf(0xc3.toByte(), 0x28)) }
        rejects { codec.decode("$header\n".toByteArray(Charsets.UTF_16)) }
        assertTrue(rejects { decode("""{"subscriptions":[],"x":${"[".repeat(100_000)}""") }.contains("nested"))
        // Brackets inside strings don't count towards the depth.
        assertEquals(1, decode(document(entry(name = "[".repeat(100)))).subs.size)
    }

    @Test fun manyEmptyFieldsDoNotAccumulate() {
        val decoded = decode("$header\n" + ",".repeat(1_000_000))
        assertTrue(decoded.subs.isEmpty())
        assertEquals(1, decoded.skipped)
    }

    @Test fun streamReadStopsAtByteLimitEvenWithoutProviderMetadata() {
        var consumed = 0
        val endless = object : java.io.InputStream() {
            override fun read(): Int { consumed++; return 32 }
            override fun read(bytes: ByteArray, offset: Int, length: Int): Int {
                consumed += length
                bytes.fill(32, offset, offset + length)
                return length
            }
        }
        rejects { codec.read(endless) }
        assertEquals(SubscriptionCodec.MAX_BYTES + 1, consumed)
        assertEquals(1, codec.read(ByteArrayInputStream(document(entry()).toByteArray())).subs.size)
    }
}
