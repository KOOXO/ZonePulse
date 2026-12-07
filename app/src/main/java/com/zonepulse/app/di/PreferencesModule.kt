package com.zonepulse.app.di

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.preferences.SharedPreferencesMigration
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.preferencesDataStoreFile
import com.zonepulse.app.data.prefs.DataStoreUserStateRepository
import com.zonepulse.app.data.prefs.UserStateRepository
import com.zonepulse.app.ui.state.CompanionPreferences
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class PreferencesBindingsModule {
    @Binds
    @Singleton
    abstract fun bindUserStateRepository(
        impl: DataStoreUserStateRepository,
    ): UserStateRepository
}

@Module
@InstallIn(SingletonComponent::class)
object PreferencesModule {
    private const val DATASTORE_FILE_NAME = "zonepulse_user_state"

    @Provides
    @Singleton
    fun provideUserStateDataStore(
        @ApplicationContext context: Context,
    ): DataStore<Preferences> = PreferenceDataStoreFactory.create(
        corruptionHandler = ReplaceFileCorruptionHandler { emptyPreferences() },
        migrations = listOf(
            SharedPreferencesMigration(
                context = context,
                sharedPreferencesName = CompanionPreferences.PREFS_NAME,
            ),
        ),
        scope = CoroutineScope(Dispatchers.IO + SupervisorJob()),
        produceFile = { context.preferencesDataStoreFile(DATASTORE_FILE_NAME) },
    )
}
