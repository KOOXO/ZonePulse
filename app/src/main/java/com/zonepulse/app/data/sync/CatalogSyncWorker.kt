package com.zonepulse.app.data.sync

import android.content.Context
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.zonepulse.app.arsenal.WeaponPatchWatcher
import com.zonepulse.app.data.CatalogRepository
import com.zonepulse.app.data.GameMode
import com.zonepulse.app.data.prefs.UserStateRepository
import com.zonepulse.app.scanner.toStorageModeId
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import kotlinx.coroutines.flow.first

@HiltWorker
class CatalogSyncWorker @AssistedInject constructor(
    @Assisted appContext: Context,
    @Assisted workerParams: WorkerParameters,
    private val syncRepository: CatalogSyncRepository,
    private val catalogRepository: CatalogRepository,
    private val userStateRepository: UserStateRepository,
    private val patchAlertNotifier: PatchAlertNotifier,
) : CoroutineWorker(appContext, workerParams) {

    override suspend fun doWork(): Result = when (val outcome = syncRepository.syncFromRemote()) {
        is CatalogSyncOutcome.Updated -> {
            notifyWatchedWeaponChanges(outcome)
            Result.success()
        }

        is CatalogSyncOutcome.UpToDate,
        CatalogSyncOutcome.Unconfigured -> Result.success()

        is CatalogSyncOutcome.TransientFailure ->
            if (runAttemptCount < MAX_RETRY_ATTEMPTS) Result.retry() else Result.failure()

        is CatalogSyncOutcome.SecurityOrSchemaFailure -> Result.failure()
    }

    private suspend fun notifyWatchedWeaponChanges(outcome: CatalogSyncOutcome.Updated) {
        runCatching {
            val userState = userStateRepository.userState.first()
            val watchedWeaponIds = userState.favorites.watchedWeaponIds
            if (watchedWeaponIds.isEmpty()) return

            val effectiveModeId = if (userState.context.selectedMode == GameMode.Dmz) {
                "BATTLE_ROYALE"
            } else {
                userState.context.selectedMode.toStorageModeId()
            }

            val weapons = catalogRepository.observeWeapons().first()
            val patchChanges = catalogRepository.observePatchChanges().first()
            val rankings = catalogRepository.observeRankings(effectiveModeId, outcome.patchId).first()
            val builds = catalogRepository.observeBuilds(effectiveModeId, outcome.patchId).first()
            val measurements = catalogRepository.observeMeasurementsForMode(effectiveModeId, outcome.patchId).first()

            val alerts = WeaponPatchWatcher.evaluateFromEntities(
                watchedWeaponIds = watchedWeaponIds,
                weapons = weapons,
                patchChanges = patchChanges,
                rankings = rankings,
                builds = builds,
                measurements = measurements,
                targetPatchId = outcome.patchId,
            ).filter { it.patchId == outcome.patchId || it.patchId.isBlank() }

            if (alerts.isNotEmpty()) {
                patchAlertNotifier.notifyPatchAlerts(
                    catalogVersion = outcome.catalogVersion,
                    patchId = outcome.patchId,
                    alerts = alerts,
                )
            }
        }
    }

    companion object {
        const val PERIODIC_WORK_NAME = "zonepulse_catalog_periodic_sync"
        const val LAUNCH_WORK_NAME = "zonepulse_catalog_launch_sync"
        private const val MAX_RETRY_ATTEMPTS = 3
    }
}
