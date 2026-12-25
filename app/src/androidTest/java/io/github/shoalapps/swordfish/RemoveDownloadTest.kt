package io.github.shoalapps.swordfish

import android.content.Context
import android.content.ContextWrapper
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.shoalapps.swordfish.data.OfflineVideo
import io.github.shoalapps.swordfish.data.OfflineVideos
import io.github.shoalapps.swordfish.data.VideoItem
import io.github.shoalapps.swordfish.data.json
import kotlinx.serialization.encodeToString
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

/** Removing a saved video can be undone, and otherwise really frees the space. */
@RunWith(AndroidJUnit4::class)
class RemoveDownloadTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val folder = File(context.cacheDir, "remove-test-" + System.nanoTime())
    private val isolated = object : ContextWrapper(context) {
        override fun getFilesDir() = folder
        override fun getSharedPreferences(name: String, mode: Int) = context.getSharedPreferences("remove-test-$name", mode)
    }
    private val ids = listOf("aaaaaaaaaaa", "bbbbbbbbbbb", "ccccccccccc")
    private fun files() = File(folder, "offline").listFiles().orEmpty().map { it.name }.sorted()

    @Before fun saveThree() {
        File(folder, "offline").mkdirs()
        ids.forEach { File(folder, "offline/$it.mp4").writeText("video $it") }
        val saved = ids.map { OfflineVideo(VideoItem("https://www.youtube.com/watch?v=$it", it, "Video $it", "Channel"), kept = true, complete = true) }
        isolated.getSharedPreferences("offline", 0).edit().putString("videos", json.encodeToString(saved)).commit()
    }

    @After fun clean() {
        isolated.getSharedPreferences("offline", 0).edit().clear().commit()
        folder.deleteRecursively()
    }

    @Test fun undoPutsTheVideoBackWhereItWas() {
        val offline = OfflineVideos(isolated)
        offline.remove(ids[1])
        assertNull(offline.local(ids[1]))
        assertEquals(listOf(ids[0], ids[2]), offline.videos.value.map { it.video.id })
        offline.undoRemove(offline.removed.value.single())
        assertEquals(ids, offline.videos.value.map { it.video.id })
        assertEquals("video ${ids[1]}", offline.local(ids[1])?.readText())
        assertTrue(offline.removed.value.isEmpty())
    }

    @Test fun withoutUndoTheFileGoes() {
        val offline = OfflineVideos(isolated)
        offline.remove(ids[0])
        offline.forget(offline.removed.value.single())
        assertEquals(listOf("${ids[1]}.mp4", "${ids[2]}.mp4"), files())
    }

    @Test fun closingTheAppFinishesTheRemoval() {
        OfflineVideos(isolated).remove(ids[0])
        val reopened = OfflineVideos(isolated)
        assertEquals(listOf(ids[1], ids[2]), reopened.videos.value.map { it.video.id })
        assertEquals(listOf("${ids[1]}.mp4", "${ids[2]}.mp4"), files())
    }
}
