package io.github.shoalapps.swordfish.data

import android.app.Notification
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import coil3.SingletonImageLoader
import coil3.request.ImageRequest
import coil3.request.allowHardware
import coil3.request.transformations
import coil3.toBitmap
import coil3.transform.CircleCropTransformation
import io.github.shoalapps.swordfish.AppGraph
import io.github.shoalapps.swordfish.AppLanguage
import io.github.shoalapps.swordfish.MainActivity
import io.github.shoalapps.swordfish.R
import io.github.shoalapps.swordfish.ui.components.toast
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString

/** A new video from someone you follow: its picture, and two things to do with it without opening the app. */
object UploadNotification {
    const val CHANNEL = "subscriptions"
    const val QUEUE = "io.github.shoalapps.swordfish.QUEUE_UPLOAD"
    const val DOWNLOAD = "io.github.shoalapps.swordfish.DOWNLOAD_UPLOAD"
    const val VIDEO = "video"

    fun id(video: VideoItem) = video.id.hashCode()

    /** Either picture may be missing; the words are enough. */
    fun build(context: Context, channelName: String, video: VideoItem, picture: Bitmap? = null, avatar: Bitmap? = null): Notification {
        val open = Intent(context, MainActivity::class.java).setAction(Intent.ACTION_VIEW)
            .setData(Uri.parse(video.url)).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP)
        val style = if (picture == null) NotificationCompat.BigTextStyle().bigText(video.title)
        else NotificationCompat.BigPictureStyle().bigPicture(picture).setSummaryText(video.title)
        return NotificationCompat.Builder(context, CHANNEL)
            .setSmallIcon(R.drawable.ic_stat_cuttle)
            .setLargeIcon(avatar)
            .setContentTitle(channelName).setContentText(video.title)
            .setStyle(style)
            .setContentIntent(PendingIntent.getActivity(context, id(video), open, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE))
            .setAutoCancel(true)
            .addAction(0, AppLanguage.translate("Add to queue"), action(context, video, QUEUE))
            .apply { if (!video.isLive) addAction(0, AppLanguage.translate("Download"), action(context, video, DOWNLOAD)) }
            .build()
    }

    private fun action(context: Context, video: VideoItem, action: String): PendingIntent =
        PendingIntent.getBroadcast(
            context, id(video),
            Intent(context, UploadActionReceiver::class.java).setAction(action).putExtra(VIDEO, json.encodeToString(video)),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

    /** Null rather than a wait when the picture is slow or missing. */
    suspend fun picture(context: Context, url: String?, round: Boolean = false): Bitmap? {
        if (url.isNullOrBlank()) return null
        val request = ImageRequest.Builder(context).data(url).allowHardware(false)
            .size(if (round) 128 else 720)
            .apply { if (round) transformations(CircleCropTransformation()) }
            .build()
        return withTimeoutOrNull(8_000) {
            runCatching { SingletonImageLoader.get(context).execute(request).image?.toBitmap() }.getOrNull()
        }
    }
}

/** The buttons under a new video's notification. */
class UploadActionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val video = intent.getStringExtra(UploadNotification.VIDEO)
            ?.let { runCatching { json.decodeFromString<VideoItem>(it) }.getOrNull() } ?: return
        when (intent.action) {
            UploadNotification.QUEUE ->
                toast(context, if (AppGraph.store.addToQueue(video)) "Added to queue" else "Already playing or queued")
            UploadNotification.DOWNLOAD -> {
                AppGraph.offline.keep(video)
                toast(context, "Download queued")
            }
            else -> return
        }
        NotificationManagerCompat.from(context).cancel(UploadNotification.id(video))
    }
}
