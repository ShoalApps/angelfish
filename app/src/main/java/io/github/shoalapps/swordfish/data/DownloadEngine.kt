package io.github.shoalapps.swordfish.data

import android.content.Context
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.IOException

/** Gets the newest yt-dlp, which does the downloading, without going through GitHub's API. */
object DownloadEngine {
    const val URL = "https://github.com/yt-dlp/yt-dlp/releases/latest/download/yt-dlp"
    private const val SMALLEST = 1_000_000L

    /** Where the youtubedl-android library keeps it. */
    fun file(context: Context) = File(context.noBackupFilesDir, "youtubedl-android/yt-dlp/yt-dlp")

    /** Replaces [target] only once the whole file has arrived and looks like yt-dlp. */
    fun fetch(http: OkHttpClient, target: File, temporary: File, smallest: Long = SMALLEST) {
        val part = File.createTempFile("yt-dlp", null, temporary)
        try {
            http.newCall(Request.Builder().url(URL).build()).execute().use { response ->
                if (!response.isSuccessful) throw IOException("yt-dlp: HTTP ${response.code}")
                part.outputStream().use { response.body!!.byteStream().copyTo(it) }
            }
            // A Python program in one file. A sign-in page from a hotel's Wi-Fi isn't.
            val python = part.inputStream().use { it.readNBytesUpTo(2) } == "#!"
            if (part.length() < smallest || !python) throw IOException("yt-dlp: not the program")
            target.parentFile?.mkdirs()
            part.copyTo(target, overwrite = true)
        } finally {
            part.delete()
        }
    }

    private fun java.io.InputStream.readNBytesUpTo(count: Int): String {
        val bytes = ByteArray(count)
        var read = 0
        while (read < count) { val n = read(bytes, read, count - read); if (n < 0) break; read += n }
        return String(bytes, 0, read, Charsets.US_ASCII)
    }
}
