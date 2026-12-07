package com.zonepulse.app.data.prefs

import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.emptyPreferences
import com.zonepulse.app.data.GameMode
import com.zonepulse.app.ui.state.GamingPlatform
import com.zonepulse.app.ui.state.OcrScanFilter
import com.zonepulse.app.ui.state.ScannerReticleColor
import com.zonepulse.app.ui.state.ScannerReticleStyle
import com.zonepulse.app.ui.state.TtsUiConfig
import com.zonepulse.app.ui.theme.TacticalAccentPreset
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class UserStateDataStoreTest {
    @get:Rule
    val tempFolder = TemporaryFolder()

    private fun createRepository(file: File): DataStoreUserStateRepository {
        val dataStore = PreferenceDataStoreFactory.create(
            corruptionHandler = ReplaceFileCorruptionHandler { emptyPreferences() },
            scope = CoroutineScope(Dispatchers.IO + SupervisorJob()),
            produceFile = { file },
        )
        return DataStoreUserStateRepository(dataStore)
    }

    @Test
    fun defaultsUseSignalCyanPersonalAccentAndIndependentReticle() = runBlocking {
        val repo = createRepository(File(tempFolder.root, "defaults.preferences_pb"))
        val state = repo.userState.first()

        assertEquals(TacticalAccentPreset.SIGNAL_CYAN, state.settings.personalAccentPreset)
        assertEquals(ScannerReticleStyle.CORNERS, state.settings.reticleStyle)
        assertEquals(ScannerReticleColor.HUD_ACCENT, state.settings.reticleColor)
        assertEquals(GamingPlatform.UNSET, state.settings.platform)
        assertEquals(GameMode.Resurgence, state.context.selectedMode)
        assertEquals("rebirth-res", state.context.selectedMapId)
    }

    @Test
    fun changingPersonalAccentDoesNotAlterReticleSettings() = runBlocking {
        val repo = createRepository(File(tempFolder.root, "reticle_isolation.preferences_pb"))
        repo.saveReticleStyle(ScannerReticleStyle.CROSS)
        repo.saveReticleColor(ScannerReticleColor.TARGET_RED)
        repo.savePersonalAccentPreset(TacticalAccentPreset.NVG_GREEN)

        val state = repo.userState.first()
        assertEquals(TacticalAccentPreset.NVG_GREEN, state.settings.personalAccentPreset)
        assertEquals(ScannerReticleStyle.CROSS, state.settings.reticleStyle)
        assertEquals(ScannerReticleColor.TARGET_RED, state.settings.reticleColor)
    }

    @Test
    fun savesAndReadsContextSettingsFavoritesRecentsAndScanSnapshots() = runBlocking {
        val repo = createRepository(File(tempFolder.root, "full_roundtrip.preferences_pb"))
        repo.saveGameContext(GameMode.BattleRoyale, "verdansk-br", "season-1-reloaded")
        repo.savePlatform(GamingPlatform.PS5)
        repo.saveOcrFilter(OcrScanFilter.FULL_FRAME)
        repo.saveTtsConfig(
            TtsUiConfig(
                enabled = true,
                radioStyle = false,
                soundCues = true,
                volume = 0.65f,
                selectedLanguageTag = "de-DE",
            ),
        )
        repo.toggleFavoritePoi("poi-bunker-11")
        repo.toggleFavoriteBuild("build-kilo-1")
        repo.recordRecentMap("verdansk-br")
        repo.recordRecentWeapon("weapon-kilo")
        repo.appendScanSnapshot(
            HistoricalScanSnapshot(
                scanId = "scan-1",
                scannedAtEpochMs = 1_765_000_000_000L,
                rawText = "BUNKER 11",
                normalizedText = "BUNKER 11",
                mapId = "verdansk-br",
                modeId = "BattleRoyale",
                patchIdAtScan = "season-1-reloaded",
                trustStatusAtScan = "COMMUNITY",
                dataOriginAtScan = "COMMUNITY_CURATED",
                matchedPoiId = "poi-bunker-11",
                matchedIntelId = "intel-bunker-11",
                titleAtScan = "Bunker 11",
            ),
        )

        val state = repo.userState.first()
        assertEquals(GameMode.BattleRoyale, state.context.selectedMode)
        assertEquals("verdansk-br", state.context.selectedMapId)
        assertEquals("season-1-reloaded", state.context.selectedPatchId)
        assertEquals(GamingPlatform.PS5, state.settings.platform)
        assertEquals(OcrScanFilter.FULL_FRAME, state.settings.ocrFilter)
        assertTrue(state.settings.tts.enabled)
        assertEquals(0.65f, state.settings.tts.volume, 0.001f)
        assertEquals("de-DE", state.settings.tts.selectedLanguageTag)
        assertEquals(setOf("poi-bunker-11"), state.favorites.favoritePoiIds)
        assertEquals(setOf("build-kilo-1"), state.favorites.favoriteBuildIds)
        assertEquals(listOf("verdansk-br"), state.recentMapIds)
        assertEquals(listOf("weapon-kilo"), state.recentWeaponIds)
        assertEquals(1, state.scanHistory.size)
        assertEquals("COMMUNITY", state.scanHistory.first().trustStatusAtScan)
    }

    @Test
    fun corruptionHandlerRecoversCleanlyFromMalformedProtobufFile() = runBlocking {
        val targetFile = File(tempFolder.root, "corrupted.preferences_pb")
        targetFile.writeBytes(byteArrayOf(0x01, 0x02, 0x03, 0x7F, -0x80))

        val repo = createRepository(targetFile)
        val recovered = repo.userState.first()
        assertEquals(TacticalAccentPreset.SIGNAL_CYAN, recovered.settings.personalAccentPreset)
        assertEquals(GamingPlatform.UNSET, recovered.settings.platform)
    }
}
