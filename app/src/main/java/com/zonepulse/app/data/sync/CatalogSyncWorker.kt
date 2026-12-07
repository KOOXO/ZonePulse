package com.zonepulse.app.data.sync

import android.content.Context
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject

@HiltWorker
class CatalogSyncWorker @AssistedInject constructor(
    @Assisted appContext: Context,
    @Assisted workerParams: WorkerParameters,
    private val syncRepository: CatalogSyncRepository,
) : CoroutineWorker(appContext, workerParams) {

    override suspend fun doWork(): Result = when (syncRepository.syncFromRemote()) {
        is CatalogSyncOutcome.Updated,
        is CatalogSyncOutcome.UpToDate,
        CatalogSyncOutcome.Unconfigured -> Result.success()

        is CatalogSyncOutcome.TransientFailure ->
            if (runAttemptCount < MAX_RETRY_ATTEMPTS) Result.retry() else Result.failure()

        is CatalogSyncOutcome.SecurityOrSchemaFailure -> Result.failure()
    }

    companion object {
        const val PERIODIC_WORK_NAME = "zonepulse_catalog_periodic_sync"
        const val LAUNCH_WORK_NAME = "zonepulse_catalog_launch_sync"
        private const val MAX_RETRY_ATTEMPTS = 3
    }
}
