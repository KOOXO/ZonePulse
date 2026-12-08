package com.zonepulse.app

import android.app.Application
import android.util.Log
import androidx.hilt.work.HiltWorkerFactory
import androidx.work.Configuration
import com.zonepulse.app.data.OfficialCatalogSeeder
import com.zonepulse.app.data.sync.CatalogBootstrapState
import com.zonepulse.app.data.sync.CatalogSyncScheduler
import com.zonepulse.app.data.sync.SupabaseCatalogSyncRepository
import dagger.hilt.android.HiltAndroidApp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltAndroidApp
class ZonePulseApplication : Application(), Configuration.Provider {
    @Inject lateinit var workerFactory: HiltWorkerFactory
    @Inject lateinit var catalogSeeder: OfficialCatalogSeeder
    @Inject lateinit var catalogSyncScheduler: CatalogSyncScheduler
    @Inject lateinit var supabaseCatalogSyncRepository: SupabaseCatalogSyncRepository

    override val workManagerConfiguration: Configuration
        get() = Configuration.Builder()
            .setWorkerFactory(workerFactory)
            .build()

    override fun onCreate() {
        super.onCreate()
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            val bootstrap = try {
                catalogSeeder.seedWithAutoRetry()
            } catch (error: Exception) {
                Log.e(TAG, "Local catalog seeding crashed; starting remaining background syncs.", error)
                null
            }
            if (bootstrap is CatalogBootstrapState.Failed) {
                Log.e(
                    TAG,
                    "Local catalog seeding failed after ${bootstrap.attemptCount} attempts: ${bootstrap.reason}",
                )
            }
            supabaseCatalogSyncRepository.syncPublicTables()
            try {
                catalogSyncScheduler.schedulePeriodicSync()
                catalogSyncScheduler.triggerLaunchCheckIfStale()
            } catch (error: Exception) {
                Log.e(TAG, "Remote catalog sync could not be scheduled.", error)
            }
        }
    }

    private companion object {
        const val TAG = "ZonePulseApplication"
    }
}
