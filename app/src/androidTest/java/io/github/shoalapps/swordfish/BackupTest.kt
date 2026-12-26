package io.github.shoalapps.swordfish

import android.content.Context
import android.content.ContextWrapper
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.shoalapps.swordfish.data.Backup
import io.github.shoalapps.swordfish.data.Store
import io.github.shoalapps.swordfish.data.Sub
import io.github.shoalapps.swordfish.data.SubGroup
import io.github.shoalapps.swordfish.data.VideoItem
import io.github.shoalapps.swordfish.data.channelKey
import io.github.shoalapps.swordfish.ui.components.RestoreDialog
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** One phone's data, through a file, onto another that then restarts. */
@RunWith(AndroidJUnit4::class)
class BackupTest {
    @get:Rule val compose = createComposeRule()
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val made = mutableSetOf<String>()

    private fun phone(name: String) = object : ContextWrapper(context) {
        override fun getSharedPreferences(file: String, mode: Int) =
            context.getSharedPreferences("backup-test-$name-$file".also(made::add), mode)
    }

    private val video = VideoItem("https://www.youtube.com/watch?v=aaaaaaaaaaa", "aaaaaaaaaaa", "Long swim", "Otters",
        thumbnail = "https://i.ytimg.com/vi/aaaaaaaaaaa/hqdefault.jpg")

    @Test fun everythingButTheSignInReachesANewPhone() = try {
        val sub = Sub("https://www.youtube.com/channel/UCaaaaaaaaaaaaaaaaaaaaaa", "Otters")
        val old = Store(phone("old"))
        old.updateSettings { it.copy(theme = 2) }
        old.mergeSubs(listOf(sub))
        old.saveSubGroup(SubGroup("g", "Animals", setOf(channelKey(sub.url)!!)))
        old.savePlaylist("Best", listOf(video))
        old.addHistory(video)
        old.recordWatchPosition(video, 60_000, 600_000)
        old.addSearch("otters")
        old.saveMoment(video, 42_000, "The good part")
        old.setCookie("SAPISID=secret")
        val file = old.snapshot().encode()
        assertFalse(file.decodeToString().contains("secret"))

        val new = Store(phone("new"))
        new.restore(Backup.read(file.inputStream()))
        runBlocking { new.awaitWatchPositionWrites() }
        val restarted = Store(phone("new"))
        assertEquals(2, restarted.settings.value.theme)
        assertEquals(listOf(sub), restarted.subs.value)
        assertEquals("Animals", restarted.subGroups.value.single().name)
        assertEquals(listOf(video), restarted.playlists.value.single().items)
        assertEquals(listOf(video), restarted.history.value)
        assertEquals(60_000L, restarted.watchPositions.value.single().positionMs)
        assertEquals(listOf("otters"), restarted.searches.value)
        assertEquals("The good part", restarted.moments.value.single().note)
        assertFalse(restarted.signedIn)
    } finally {
        made.forEach(context::deleteSharedPreferences)
    }

    @Test fun nothingIsRestoredWithoutAYes() {
        var restored = false
        compose.setContent { MaterialTheme { RestoreDialog(Backup(history = listOf(video)), {}, { restored = true }) } }
        compose.onNodeWithText("Videos in history: 1").assertIsDisplayed()
        assertFalse(restored)
        compose.onNodeWithText("Restore").performClick()
        assertTrue(restored)
    }
}
