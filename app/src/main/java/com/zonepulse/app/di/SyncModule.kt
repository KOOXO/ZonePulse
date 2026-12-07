package com.zonepulse.app.di

import com.zonepulse.app.data.sync.CatalogSyncConfig
import com.zonepulse.app.data.sync.CatalogSyncPreferences
import com.zonepulse.app.data.sync.CatalogSyncStateStore
import com.zonepulse.app.data.sync.CatalogTransport
import com.zonepulse.app.data.sync.ClockProvider
import com.zonepulse.app.data.sync.HttpCatalogTransport
import com.zonepulse.app.data.sync.SystemClockProvider
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class SyncModule {
    @Binds
    @Singleton
    abstract fun bindCatalogTransport(impl: HttpCatalogTransport): CatalogTransport

    @Binds
    @Singleton
    abstract fun bindCatalogSyncStateStore(impl: CatalogSyncPreferences): CatalogSyncStateStore

    @Binds
    @Singleton
    abstract fun bindClockProvider(impl: SystemClockProvider): ClockProvider

    companion object {
        @Provides
        @Singleton
        fun provideCatalogSyncConfig(): CatalogSyncConfig = CatalogSyncConfig()
    }
}
