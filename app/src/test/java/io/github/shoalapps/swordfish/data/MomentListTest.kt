package io.github.shoalapps.swordfish.data

import org.junit.Assert.assertEquals
import org.junit.Test

class MomentListTest {
    private fun video(id: String) = VideoItem("https://www.youtube.com/watch?v=$id", id, "Video $id", "Channel $id")
    private val list = listOf(
        Moment("1", video("a"), 65_000, "Proof", 1), Moment("2", video("b"), 5_000, "", 2), Moment("3", video("a"), 9_000, "Definition", 3),
    )

    @Test fun videosAreNewestFirstAndTheirMomentsInOrder() =
        assertEquals(listOf("3", "1", "2"), list.byVideo().flatten().map { it.id })

    @Test fun searchLooksInNotesAndTitles() {
        assertEquals(listOf("1"), list.search(" proof ").map { it.id })
        assertEquals(listOf("2"), list.search("video b").map { it.id })
        assertEquals(3, list.search("").size)
    }

    @Test fun asTextHasALinkToEach() = assertEquals(
        "Video a\n0:09  Definition  https://youtu.be/a?t=9\n1:05  Proof  https://youtu.be/a?t=65",
        list.of("a").asText(),
    )
}
