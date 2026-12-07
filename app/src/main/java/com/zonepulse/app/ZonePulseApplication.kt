package com.zonepulse.app

import android.app.Application
import androidx.hilt.work.HiltWorkerFactory
import androidx.work.Configuration
import com.zonepulse.app.data.OfficialCatalogSeeder
import com.zonepulse.app.data.sync.CatalogSyncScheduler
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

    override val workManagerConfiguration: Configuration
        get() = Configuration.Builder()
            .setWorkerFactory(workerFactory)
            .build()

    override fun onCreate() {
        super.onCreate()
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            runCatching { catalogSeeder.seedIfOutdated() }
            runCatching {
                catalogSyncScheduler.schedulePeriodicSync()
                catalogSyncScheduler.triggerLaunchCheckIfStale()
            }
        }
    }
}
