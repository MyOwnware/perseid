package app.myownware.perseid.core.download

import android.app.Notification
import android.app.job.JobParameters
import android.app.job.JobService
import android.os.Build
import android.os.SystemClock
import android.util.Log
import androidx.annotation.RequiresApi
import app.myownware.perseid.BuildConfig
import app.myownware.perseid.PerseidApp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import java.util.concurrent.atomic.AtomicBoolean

@RequiresApi(Build.VERSION_CODES.UPSIDE_DOWN_CAKE)
internal class DownloadJobService : JobService() {
    private var transfer: RunningTransfer? = null

    override fun onStartJob(params: JobParameters): Boolean {
        val startedAt = SystemClock.elapsedRealtime()
        showNotification(params, DownloadNotifications(this).starting())
        if (BuildConfig.DEBUG) {
            val elapsed = SystemClock.elapsedRealtime() - startedAt
            Log.i(DOWNLOAD_TAG, "Transfer job ${params.jobId} posted notification in ${elapsed}ms")
        }
        val offline = AtomicBoolean()
        val work =
            CoroutineScope(Dispatchers.IO).launch {
                val container = (application as PerseidApp).container
                val coordinator = container.downloads
                val runner =
                    DownloadRunner(this@DownloadJobService, container) { showNotification(params, it.notification) }
                val retry =
                    runner.run({ coordinator.interrupted(offline.get(), params.jobId) }, params.jobId) {
                        jobFinished(params, false)
                    }
                if (retry) jobFinished(params, true)
            }
        transfer = RunningTransfer(params.jobId, offline, work)
        return true
    }

    private fun showNotification(
        params: JobParameters,
        notification: Notification,
    ) {
        setNotification(params, TRANSFER_NOTIFICATION_ID, notification, JOB_END_NOTIFICATION_POLICY_REMOVE)
    }

    override fun onStopJob(params: JobParameters): Boolean {
        if (BuildConfig.DEBUG) {
            Log.i(DOWNLOAD_TAG, "Transfer job ${params.jobId} stopped with reason ${params.stopReason}")
        }
        val offline = params.stopReason == JobParameters.STOP_REASON_CONSTRAINT_CONNECTIVITY
        val active = transfer
        if (active?.id == params.jobId) {
            active.offline.set(offline)
            active.work.cancel()
            transfer = null
        }
        return offline
    }
}

private data class RunningTransfer(
    val id: Int,
    val offline: AtomicBoolean,
    val work: Job,
)
