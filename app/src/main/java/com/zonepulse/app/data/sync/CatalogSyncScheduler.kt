package com.zonepulse.app.data.sync

import android.content.Context
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import dagger.hilt.android.qualifiers.ApplicationContext
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class CatalogSyncScheduler @Inject constructor(
    @ApplicationContext private val context: Context,
    private val stateStore: CatalogSyncStateStore,
    private val clock: ClockProvider,
    private val config: CatalogSyncConfig,
) {
    fun schedulePeriodicSync() {
        if (config.manifestUrl.isBlank()) return
        val constraints = Constraints.Builder()
            .setRequiredNetworkType(NetworkType.CONNECTED)
            .build()
        val request = PeriodicWorkRequestBuilder<CatalogSyncWorker>(12, TimeUnit.HOURS)
            .setConstraints(constraints)
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 15, TimeUnit.MINUTES)
            .build()
        WorkManager.getInstance(context).enqueueUniquePeriodicWork(
            CatalogSyncWorker.PERIODIC_WORK_NAME,
            ExistingPeriodicWorkPolicy.KEEP,
            request,
        )
    }

    fun triggerLaunchCheckIfStale() {
        if (config.manifestUrl.isBlank()) return
        val now = clock.nowEpochMs()
        val lastAttempt = stateStore.getLastAttemptEpochMs()
        if (lastAttempt > 0L && (now - lastAttempt) < LAUNCH_STALE_THRESHOLD_MS) {
            return
        }
        val constraints = Constraints.Builder()
            .setRequiredNetworkType(NetworkType.CONNECTED)
            .build()
        val request = OneTimeWorkRequestBuilder<CatalogSyncWorker>()
            .setConstraints(constraints)
            .build()
        WorkManager.getInstance(context).enqueueUniqueWork(
            CatalogSyncWorker.LAUNCH_WORK_NAME,
            ExistingWorkPolicy.KEEP,
            request,
        )
    }

    companion object {
        private const val LAUNCH_STALE_THRESHOLD_MS = 6L * 60L * 60L * 1000L
    }
}
