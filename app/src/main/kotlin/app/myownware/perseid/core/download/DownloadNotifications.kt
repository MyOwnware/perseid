package app.myownware.perseid.core.download

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.ActivityNotFoundException
import android.content.BroadcastReceiver
import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.net.Uri
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.work.ForegroundInfo
import app.myownware.perseid.MainActivity
import app.myownware.perseid.PerseidApp
import app.myownware.perseid.R
import app.myownware.perseid.core.locale.TransferMetrics
import app.myownware.perseid.core.locale.formatPercent
import app.myownware.perseid.core.locale.formatTransferDetails
import app.myownware.perseid.core.locale.localizedContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

internal const val TRANSFER_NOTIFICATION_ID = 3
private const val ANDROID_PAUSED_NOTIFICATION_ID = 4
internal const val SHOW_DOWNLOAD = "app.myownware.perseid.SHOW_DOWNLOAD"
private const val CHANNEL_ID = "downloads"

internal class DownloadNotifications(
    private val context: Context,
) {
    fun starting(): Notification {
        val local = localizedContext(context)
        return builder(local, local.getString(R.string.app_name))
            .setContentText(local.getString(R.string.download_running))
            .setOngoing(true)
            .build()
    }

    fun foreground(
        job: DownloadJob,
        progress: Progress? = null,
        queued: Int = 0,
        position: BatchPosition? = null,
    ): ForegroundInfo {
        val local = localizedContext(context)
        val text = progress?.let { progressText(local, it) } ?: local.getString(R.string.download_running)
        val queueLabel = local.resources.getQuantityString(R.plurals.download_queued_count, queued, queued.toString())
        val title =
            position?.let {
                local.getString(
                    R.string.download_playlist_progress,
                    job.subfolder,
                    it.current.toString(),
                    it.total.toString(),
                )
            }
        val notification =
            builder(local, title ?: job.title)
                .setContentText(text)
                .setSubText(if (position != null) job.title else queueLabel.takeIf { queued > 0 })
                .setProgress(MAX_PERCENT, progress?.percent ?: 0, progress == null)
                .setOnlyAlertOnce(true)
                .setOngoing(true)
                .addAction(0, local.getString(R.string.download_cancel_action), cancelIntent(context, job.id))
                .build()
        return ForegroundInfo(TRANSFER_NOTIFICATION_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC)
    }

    fun androidPaused(couldNotStart: Boolean) {
        if (!canNotify()) return
        val local = localizedContext(context)
        val messageId =
            if (couldNotStart) R.string.download_start_failed_notification else R.string.download_android_paused
        val message = local.getString(messageId)
        val notification =
            builder(local, local.getString(R.string.app_name))
                .setContentText(message)
                .setStyle(NotificationCompat.BigTextStyle().bigText(message))
                .setAutoCancel(true)
                .build()
        context.getSystemService(NotificationManager::class.java).notify(ANDROID_PAUSED_NOTIFICATION_ID, notification)
    }

    fun clearAndroidPause() {
        context.getSystemService(NotificationManager::class.java).cancel(ANDROID_PAUSED_NOTIFICATION_ID)
    }

    private fun canNotify(): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED

    fun saved(
        job: DownloadJob,
        media: SavedMedia,
    ) {
        if (!canNotify()) return
        val local = localizedContext(context)
        val notification =
            builder(local, job.title)
                .setContentText(local.getString(R.string.download_saved))
                .setAutoCancel(true)
                .addAction(0, local.getString(R.string.download_open), activity(context, media.openIntent(), 1))
                .addAction(
                    0,
                    local.getString(R.string.download_share),
                    activity(context, media.shareIntent(), job.id.hashCode()),
                ).build()
        context.getSystemService(NotificationManager::class.java).notify(job.id, 2, notification)
    }

    fun playlistFinished(
        job: DownloadJob,
        summary: BatchSummary,
    ) {
        if (!canNotify()) return
        val local = localizedContext(context)
        val resources = local.resources
        val saved =
            resources.getQuantityString(R.plurals.download_playlist_saved, summary.saved, summary.saved.toString())
        val failed =
            resources.getQuantityString(R.plurals.download_playlist_failed, summary.failed, summary.failed.toString())
        val text = if (summary.failed > 0) local.getString(R.string.download_progress_details, saved, failed) else saved
        val notification =
            builder(local, job.subfolder ?: job.title)
                .setContentText(text)
                .setAutoCancel(true)
                .build()
        context.getSystemService(NotificationManager::class.java).notify(job.batchId, 2, notification)
    }

    fun failed(job: DownloadJob) {
        if (!canNotify()) return
        val local = localizedContext(context)
        val message = local.getString(job.error.message())
        val notification =
            builder(local, job.title)
                .setContentText(message)
                .setStyle(NotificationCompat.BigTextStyle().bigText(message))
                .setAutoCancel(true)
                .addAction(0, local.getString(R.string.download_open_app), openApp(context))
                .build()
        context.getSystemService(NotificationManager::class.java).notify(job.id, 2, notification)
    }

    private fun builder(
        local: Context,
        title: String,
    ): NotificationCompat.Builder {
        val manager = context.getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(
            NotificationChannel(
                CHANNEL_ID,
                local.getString(R.string.settings_downloads),
                NotificationManager.IMPORTANCE_LOW,
            ),
        )
        return NotificationCompat
            .Builder(local, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_perseid_notification)
            .setContentTitle(title)
            .setContentIntent(openApp(context))
            .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
    }
}

private fun activity(
    context: Context,
    intent: Intent,
    code: Int,
): PendingIntent {
    val flags = PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
    return PendingIntent.getActivity(context, code, intent, flags)
}

private fun cancelIntent(
    context: Context,
    id: String,
): PendingIntent {
    val intent =
        Intent(context, CancelDownloadReceiver::class.java).setData(Uri.fromParts("perseid", id, null))
    return PendingIntent.getBroadcast(context, 0, intent, PendingIntent.FLAG_IMMUTABLE)
}

private fun progressText(
    context: Context,
    progress: Progress,
): String {
    val locale = context.resources.configuration.locales[0]
    val percentage = formatPercent(progress.percent.toFloat() / MAX_PERCENT, locale)
    val (_, speed, eta) = progress
    if (speed == null || eta == null) return percentage
    val details = formatTransferDetails(context, TransferMetrics(speed, eta))
    return context.getString(R.string.download_progress_details, percentage, details)
}

internal class CancelDownloadReceiver : BroadcastReceiver() {
    override fun onReceive(
        context: Context,
        intent: Intent,
    ) {
        val id = intent.data?.schemeSpecificPart ?: return
        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                (context.applicationContext as PerseidApp).container.downloads.cancel(id)
            } finally {
                pending.finish()
            }
        }
    }
}

private fun SavedMedia.openIntent(): Intent =
    Intent(Intent.ACTION_VIEW).setDataAndType(uri, mime).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)

private fun SavedMedia.shareIntent(): Intent {
    val send =
        Intent(Intent.ACTION_SEND)
            .setType(mime)
            .putExtra(Intent.EXTRA_STREAM, uri)
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    send.clipData = ClipData.newRawUri(null, uri)
    return Intent.createChooser(send, null)
}

internal fun launchSavedMedia(
    context: Context,
    media: SavedMedia,
    share: Boolean,
): Boolean =
    try {
        context.startActivity(if (share) media.shareIntent() else media.openIntent())
        true
    } catch (_: ActivityNotFoundException) {
        false
    } catch (_: SecurityException) {
        false
    }

private fun openApp(context: Context): PendingIntent {
    val intent = Intent(context, MainActivity::class.java).setAction(SHOW_DOWNLOAD)
    val flags = PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
    return PendingIntent.getActivity(context, 0, intent, flags)
}

internal fun DownloadError?.message(): Int =
    when (this) {
        DownloadError.CannotResume -> R.string.download_resume_blocked
        DownloadError.NoSpace -> R.string.download_no_space
        DownloadError.Offline -> R.string.download_offline
        DownloadError.Refused, DownloadError.Expired -> R.string.download_refused
        DownloadError.Merge -> R.string.download_merge_failed
        DownloadError.Save -> R.string.download_save_failed
        DownloadError.SignIn -> R.string.preview_sign_in
        DownloadError.NotFound -> R.string.preview_not_found
        DownloadError.Unsupported -> R.string.preview_unsupported
        DownloadError.SiteChanged -> R.string.site_changed
        DownloadError.Playlist -> R.string.preview_playlist
        else -> R.string.download_failed
    }
