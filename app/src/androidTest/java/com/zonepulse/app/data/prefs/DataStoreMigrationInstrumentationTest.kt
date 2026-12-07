package com.zonepulse.app.data.prefs

import android.content.Context
import android.content.ContextWrapper
import android.content.SharedPreferences
import androidx.core.content.edit
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.preferences.SharedPreferencesMigration
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.preferencesDataStoreFile
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.zonepulse.app.data.GameMode
import com.zonepulse.app.di.PreferencesModule
import com.zonepulse.app.ui.state.GamingPlatform
import com.zonepulse.app.ui.state.ScannerReticleColor
import com.zonepulse.app.ui.state.ScannerReticleStyle
import com.zonepulse.app.ui.theme.TacticalAccentPreset
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.util.UUID

@RunWith(AndroidJUnit4::class)
class DataStoreMigrationInstrumentationTest {
    private val appContext: Context
        get() = InstrumentationRegistry.getInstrumentation().targetContext

    @Test
    fun migratesProductiveZonePulseCompanionPrefsNameInIsolatedContext() = runBlocking {
        val productivePrefsName = "zonepulse_companion_prefs"
        val isolationPrefix = "isolated_test_${UUID.randomUUID()}_"
        val isolatedRootDir = File(appContext.cacheDir, "ds_isolation_${UUID.randomUUID()}").apply {
            mkdirs()
        }
        val requestedPrefsNames = mutableListOf<String>()
        val deletedPrefsNames = mutableListOf<String>()

        val isolatedContext = object : ContextWrapper(appContext) {
            override fun getApplicationContext(): Context = this

            override fun getFilesDir(): File = isolatedRootDir

            override fun getSharedPreferences(name: String, mode: Int): SharedPreferences {
                requestedPrefsNames += name
                return super.getSharedPreferences("$isolationPrefix$name", mode)
            }

            override fun deleteSharedPreferences(name: String): Boolean {
                deletedPrefsNames += name
                return super.deleteSharedPreferences("$isolationPrefix$name")
            }
        }

        val productivePrefsFile = File(appContext.applicationInfo.dataDir, "shared_prefs/$productivePrefsName.xml")
        val productiveExistedBefore = productivePrefsFile.exists()
        val productiveLengthBefore = if (productiveExistedBefore) productivePrefsFile.length() else -1L
        val productiveModifiedBefore = if (productiveExistedBefore) productivePrefsFile.lastModified() else -1L

        val legacyPrefs = isolatedContext.getSharedPreferences(productivePrefsName, Context.MODE_PRIVATE)
        legacyPrefs.edit(commit = true) {
            putString("gaming_platform", GamingPlatform.Xbox.name)
            putString("accent_preset", TacticalAccentPreset.ICE_BLUE.id)
            putString("reticle_style", ScannerReticleStyle.DOT.id)
            putString("reticle_color", ScannerReticleColor.TARGET_RED.id)
        }

        try {
            val dataStore = PreferencesModule.provideUserStateDataStore(isolatedContext)
            val repo = DataStoreUserStateRepository(dataStore)
            val migrated = repo.userState.first()

            assertTrue(requestedPrefsNames.count { it == productivePrefsName } >= 2)
            assertEquals(GamingPlatform.Xbox, migrated.settings.platform)
            assertEquals(TacticalAccentPreset.ICE_BLUE, migrated.settings.personalAccentPreset)
            assertEquals(ScannerReticleStyle.DOT, migrated.settings.reticleStyle)
            assertEquals(ScannerReticleColor.TARGET_RED, migrated.settings.reticleColor)

            // Verify productive SharedPreferences file on disk was neither created, altered, nor deleted
            assertEquals(productiveExistedBefore, productivePrefsFile.exists())
            if (productiveExistedBefore) {
                assertEquals(productiveLengthBefore, productivePrefsFile.length())
                assertEquals(productiveModifiedBefore, productivePrefsFile.lastModified())
            }
            assertTrue(productivePrefsName in deletedPrefsNames || legacyPrefs.all.isEmpty())
        } finally {
            appContext.deleteSharedPreferences("$isolationPrefix$productivePrefsName")
            isolatedRootDir.deleteRecursively()
        }
    }

    @Test
    fun migratesLegacySharedPreferencesLosslesslyIntoDataStore() = runBlocking {
        val prefsName = "test_legacy_prefs_${UUID.randomUUID()}"
        val dsName = "test_migrated_ds_${UUID.randomUUID()}"
        val legacyPrefs = appContext.getSharedPreferences(prefsName, Context.MODE_PRIVATE)
        legacyPrefs.edit(commit = true) {
            putString("gaming_platform", GamingPlatform.PS5.name)
            putString("accent_preset", TacticalAccentPreset.TACTICAL_AMBER.id)
            putString("reticle_style", ScannerReticleStyle.CROSS.id)
            putString("reticle_color", ScannerReticleColor.SIGNAL_GREEN.id)
        }

        val scope = CoroutineScope(Dispatchers.IO + SupervisorJob())
        try {
            val dataStore = PreferenceDataStoreFactory.create(
                corruptionHandler = ReplaceFileCorruptionHandler { emptyPreferences() },
                migrations = listOf(SharedPreferencesMigration(appContext, prefsName)),
                scope = scope,
                produceFile = { appContext.preferencesDataStoreFile(dsName) },
            )
            val repo = DataStoreUserStateRepository(dataStore)
            val migrated = repo.userState.first()

            assertEquals(GamingPlatform.PS5, migrated.settings.platform)
            assertEquals(TacticalAccentPreset.TACTICAL_AMBER, migrated.settings.personalAccentPreset)
            assertEquals(ScannerReticleStyle.CROSS, migrated.settings.reticleStyle)
            assertEquals(ScannerReticleColor.SIGNAL_GREEN, migrated.settings.reticleColor)

            // Changing personal accent must preserve migrated reticle choices
            repo.savePersonalAccentPreset(TacticalAccentPreset.NVG_GREEN)
            val updated = repo.userState.first()
            assertEquals(TacticalAccentPreset.NVG_GREEN, updated.settings.personalAccentPreset)
            assertEquals(ScannerReticleStyle.CROSS, updated.settings.reticleStyle)
            assertEquals(ScannerReticleColor.SIGNAL_GREEN, updated.settings.reticleColor)
        } finally {
            scope.cancel()
            appContext.deleteSharedPreferences(prefsName)
            appContext.preferencesDataStoreFile(dsName).delete()
        }
    }

    @Test
    fun recoversGracefullyFromCorruptedDataStoreFileAndPersistsGameContext() = runBlocking {
        val dsName = "test_corrupt_ds_${UUID.randomUUID()}"
        val dsFile = appContext.preferencesDataStoreFile(dsName)
        dsFile.parentFile?.mkdirs()
        dsFile.writeBytes(byteArrayOf(0x00, 0x05, 0x7A, -0x01, 0x19))

        val scope = CoroutineScope(Dispatchers.IO + SupervisorJob())
        try {
            val dataStore = PreferenceDataStoreFactory.create(
                corruptionHandler = ReplaceFileCorruptionHandler { emptyPreferences() },
                scope = scope,
                produceFile = { dsFile },
            )
            val repo = DataStoreUserStateRepository(dataStore)
            val recovered = repo.userState.first()
            assertEquals(TacticalAccentPreset.SIGNAL_CYAN, recovered.settings.personalAccentPreset)

            repo.saveGameContext(GameMode.Dmz, "x01-dmz", "season-1-reloaded")
            val saved = repo.userState.first()
            assertEquals(GameMode.Dmz, saved.context.selectedMode)
            assertEquals("x01-dmz", saved.context.selectedMapId)
            assertEquals("season-1-reloaded", saved.context.selectedPatchId)
        } finally {
            scope.cancel()
            dsFile.delete()
        }
    }
}
