package io.github.shoalapps.swordfish

import android.app.Notification
import android.graphics.Bitmap
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import io.github.shoalapps.swordfish.data.UploadNotification
import io.github.shoalapps.swordfish.data.VideoItem
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/** The notification for a new video, and its buttons. */
@RunWith(AndroidJUnit4::class)
class UploadNotificationTest {
    private val context get() = InstrumentationRegistry.getInstrumentation().targetContext
    private val video = VideoItem("https://www.youtube.com/watch?v=ddddddddddd", "ddddddddddd", "River day", "Otters")

    @Before @After fun clear() {
        AppGraph.store.clearQueue()
        AppGraph.offline.remove(video.id)
    }

    private fun waitFor(what: String, done: () -> Boolean) {
        val end = System.currentTimeMillis() + 10_000
        while (!done()) {
            assertTrue(what, System.currentTimeMillis() < end)
            Thread.sleep(50)
        }
    }

    @Test fun itShowsThePictureWhenThereIsOne() {
        val picture = Bitmap.createBitmap(160, 90, Bitmap.Config.ARGB_8888)
        val with = UploadNotification.build(context, "Otters", video, picture, picture)
        assertEquals("Otters", with.extras.getString(Notification.EXTRA_TITLE))
        assertTrue(with.extras.containsKey(Notification.EXTRA_PICTURE) || with.extras.containsKey("android.pictureIcon"))
        assertNotNull(with.getLargeIcon())
        val without = UploadNotification.build(context, "Otters", video)
        assertEquals("River day", without.extras.getCharSequence(Notification.EXTRA_BIG_TEXT).toString())
        assertEquals("a live stream can't be downloaded", 1, UploadNotification.build(context, "Otters", video.copy(isLive = true)).actions.size)
    }

    @Test fun itsButtonsQueueAndDownload() {
        val actions = UploadNotification.build(context, "Otters", video).actions
        assertEquals(2, actions.size)
        actions[0].actionIntent.send()
        waitFor("queued") { AppGraph.store.queue.value.any { it.id == video.id } }
        actions[1].actionIntent.send()
        waitFor("downloading") { AppGraph.offline.videos.value.any { it.video.id == video.id && it.kept } }
    }
}
