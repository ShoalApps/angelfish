package io.github.shoalapps.swordfish

import android.content.Context
import android.os.Build
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.shoalapps.common.update.AppRelease
import io.github.shoalapps.swordfish.data.Updater
import kotlinx.coroutines.runBlocking
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

/** Updates fetch this phone's own APK, and the one for every phone when a release has no other. */
@RunWith(AndroidJUnit4::class)
class UpdateDownloadTest {
    private val folder = "https://github.com/ShoalApps/angelfish/releases/download/build-104"
    private val small = "$folder/CuttleTube-${Build.SUPPORTED_ABIS[0]}.apk"
    private val full = "$folder/CuttleTube.apk"

    /** Downloads from a pretend GitHub that only has [files], and returns what was saved. */
    private fun download(files: Map<String, String>): String {
        val http = OkHttpClient.Builder().addInterceptor { chain ->
            val content = files[chain.request().url.toString()]
            Response.Builder().request(chain.request()).protocol(Protocol.HTTP_1_1)
                .code(if (content == null) 404 else 200).message("")
                .body((content ?: "Not Found").toResponseBody()).build()
        }.build()
        val dir = File(ApplicationProvider.getApplicationContext<Context>().cacheDir, "update-test").apply { mkdirs() }
        try {
            return runBlocking { Updater.download(http, AppRelease(104, full, folder), dir) {}.readText() }
        } finally {
            dir.deleteRecursively()
        }
    }

    @Test fun thisPhonesOwnApkIsPreferred() = assertEquals("small", download(mapOf(small to "small", full to "full")))

    @Test fun olderReleasesStillGiveTheFullApk() = assertEquals("full", download(mapOf(full to "full")))
}
