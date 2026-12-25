package io.github.shoalapps.swordfish.data

import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.io.IOException

class DownloadEngineTest {
    @get:Rule val folder = TemporaryFolder()

    /** A pretend GitHub that always answers with [body]. */
    private fun answering(code: Int, body: String) = OkHttpClient.Builder().addInterceptor { chain ->
        Response.Builder().request(chain.request()).protocol(Protocol.HTTP_1_1).code(code).message("")
            .body(body.toResponseBody("application/octet-stream".toMediaType())).build()
    }.build()

    private fun old() = File(folder.root, "engine/yt-dlp").apply { parentFile!!.mkdirs(); writeText("old") }
    private fun fetch(code: Int, body: String, target: File) = DownloadEngine.fetch(answering(code, body), target, folder.newFolder(), smallest = 10)

    @Test fun replacesTheOldOne() {
        val target = old()
        fetch(200, "#!/usr/bin/env python3 and the rest", target)
        assertEquals("#!/usr/bin/env python3 and the rest", target.readText())
    }

    @Test fun createsTheFolderTheFirstTime() {
        val target = File(folder.root, "new/yt-dlp")
        fetch(200, "#!/usr/bin/env python3 and the rest", target)
        assertEquals(true, target.isFile)
    }

    @Test fun keepsTheOldOneWhenTheAnswerIsNoGood() {
        val target = old()
        assertThrows(IOException::class.java) { fetch(503, "#!/usr/bin/env python3 and the rest", target) }
        assertThrows(IOException::class.java) { fetch(200, "<html>Sign in to the Wi-Fi</html>", target) }
        assertThrows(IOException::class.java) { fetch(200, "#!short", target) }
        assertEquals("old", target.readText())
    }
}
