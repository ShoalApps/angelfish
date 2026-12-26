package io.github.shoalapps.swordfish.data

import org.junit.Assert.*
import org.junit.Test

class BackupFileTest {
    private val otters = Sub("https://www.youtube.com/channel/UCaaaaaaaaaaaaaaaaaaaaaa", "Otters")
    private val bread = Sub("https://www.youtube.com/channel/UCbbbbbbbbbbbbbbbbbbbbbb", "Bread")
    private fun video(id: String) = VideoItem("https://www.youtube.com/watch?v=$id", id, "Title $id", "Otters", otters.url,
        thumbnail = "https://i.ytimg.com/vi/$id/hqdefault.jpg")
    private val a = video("aaaaaaaaaaa")
    private val b = video("bbbbbbbbbbb")
    private fun group(id: String, name: String, vararg subs: Sub) = SubGroup(id, name, subs.map { channelKey(it.url)!! }.toSet())
    private var ids = 0
    private fun Backup.on(now: Backup) = addedTo(now) { "new${ids++}" }

    private val full = Backup(
        settings = Settings(theme = 2, pitchBlack = true, channelSpeeds = mapOf("UCaaaaaaaaaaaaaaaaaaaaaa" to 1.5f)), subs = listOf(otters), groups = listOf(group("1", "Animals", otters)),
        hidden = listOf(HiddenChannel(bread.url, "Bread")), playlists = listOf(LocalPlaylist("p", "Best", listOf(a, b))),
        history = listOf(a), positions = listOf(WatchPosition(a, 60_000, 600_000, 5)), searches = listOf("otters"),
        moments = listOf(Moment("m", a, 42_000, "Here", 7)),
        turnedDown = listOf(TurnedDown("ccccccccccc", bread.url, "Bread")),
    )

    @Test fun aFileBringsEverythingBack() {
        assertEquals(full, Backup.decode(full.encode().decodeToString()))
    }

    @Test fun restoringAddsAndDoingItTwiceChangesNothing() {
        val now = Backup(settings = Settings(theme = 1), subs = listOf(bread), groups = listOf(group("9", "animals", bread)),
            playlists = listOf(LocalPlaylist("q", "Best", listOf(b))), history = listOf(b, a),
            positions = listOf(WatchPosition(a, 90_000, 600_000, 9)), searches = listOf("Otters", "bread"))
        val once = full.on(now)
        assertEquals(2, once.settings?.theme)
        assertEquals(listOf("Bread", "Otters"), once.subs.map { it.name })
        assertEquals(listOf(group("9", "animals", bread, otters)), once.groups)
        assertEquals(listOf("Best", "Best (2)"), once.playlists.map { it.name })
        assertEquals(listOf(b, a), once.history)
        assertEquals("the later position wins", 90_000L, once.positions.single().positionMs)
        assertEquals(listOf("Otters", "bread"), once.searches)
        assertEquals(once, full.on(once))
    }

    @Test fun speedsThatCannotBePlayedAreLeftOut() {
        val read = Backup.decode("""{"app":"CuttleTube","version":1,"settings":{"channelSpeeds":{"@otters":1.5,"@bread":0,"@cats":900}}}""")
        assertEquals(mapOf("@otters" to 1.5f), read.settings?.channelSpeeds)
    }

    @Test fun otherFilesAreRefused() {
        listOf("", "[]", "{}", "not json", """{"version":1,"playlists":[]}""").forEach { text ->
            assertThrows(IllegalArgumentException::class.java) { Backup.decode(text) }
        }
        val newer = assertThrows(IllegalArgumentException::class.java) { Backup.decode("""{"app":"CuttleTube","version":99}""") }
        assertTrue(newer.message!!.contains("newer"))
    }

    @Test fun damagedAndHostileEntriesAreLeftOut() {
        val read = Backup.decode("""{"app":"CuttleTube","version":1,"settings":{"theme":"purple"},
            "subs":[{"url":"https://evil.example/channel/x","name":"Evil"},{"name":"No address"},{"url":"${otters.url}","name":"Otters","avatar":"https://evil.example/pixel.png"}],
            "history":[7,{"url":"https://evil.example/","id":"aaaaaaaaaaa","title":"A","channelName":"x","thumbnail":"http://evil.example/ytimg.com/a.png"},
                       {"url":"x","id":"../../etc","title":"B","channelName":"x"}]}""")
        assertNull(read.settings)
        assertEquals(listOf(otters), read.subs)
        assertEquals(listOf("https://www.youtube.com/watch?v=aaaaaaaaaaa"), read.history.map { it.url })
        assertEquals("https://i.ytimg.com/vi/aaaaaaaaaaa/hqdefault.jpg", read.history.single().thumbnail)
    }
}
