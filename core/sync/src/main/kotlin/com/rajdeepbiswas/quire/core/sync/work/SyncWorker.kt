package com.rajdeepbiswas.quire.core.sync.work

import android.app.Notification
import android.content.Context
import android.content.pm.ServiceInfo
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.ForegroundInfo
import androidx.work.WorkerParameters
import com.rajdeepbiswas.quire.core.common.NotificationChannelIds
import com.rajdeepbiswas.quire.core.sync.SyncEngine
import com.rajdeepbiswas.quire.core.sync.SyncOutcome
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject

@HiltWorker
class SyncWorker @AssistedInject constructor(
    @Assisted context: Context,
    @Assisted params: WorkerParameters,
    private val engine: SyncEngine,
) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result = when (engine.syncOnce()) {
        SyncOutcome.Success, SyncOutcome.NotSignedIn -> Result.success()
        SyncOutcome.Retry -> if (runAttemptCount < MAX_ATTEMPTS) Result.retry() else Result.failure()
    }

    /** Required for expedited work on API 30. Quiet, low-importance channel. */
    override suspend fun getForegroundInfo(): ForegroundInfo {
        val notification = Notification.Builder(applicationContext, NotificationChannelIds.SYNC_SYSTEM)
            .setSmallIcon(android.R.drawable.stat_notify_sync)
            .setContentTitle("Syncing")
            .setOngoing(true)
            .build()
        return ForegroundInfo(NOTIFICATION_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC)
    }

    companion object {
        const val MAX_ATTEMPTS = 20
        const val NOTIFICATION_ID = 7_001
    }
}
