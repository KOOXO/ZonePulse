package com.zonepulse.app.ui.state

import com.zonepulse.app.data.GameMode
import com.zonepulse.app.ui.theme.BrandColors
import com.zonepulse.app.ui.theme.TacticalAccentPreset
import com.zonepulse.app.ui.theme.TrustSemanticColors
import com.zonepulse.app.ui.theme.ZonePulseColors
import com.zonepulse.app.ui.theme.applyAccentPreset
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CompanionUiStateTest {
    @Test
    fun startsOnDashboardWithNoSelectedBottomTab() {
        val initial = CompanionUiState()
        assertEquals(AppDestination.Dashboard, initial.activeDestination)
        assertNull(initial.selectedTab)
        assertEquals(GameMode.BattleRoyale, initial.selectedMode)
        assertEquals("hajin-br", initial.selectedMapId)
        assertEquals(listOf(GameMode.BattleRoyale, GameMode.Dmz), GameMode.selectableModes)
        assertEquals(4, CompanionTab.entries.size)
        assertEquals(
            listOf(CompanionTab.Scanner, CompanionTab.Map, CompanionTab.Arsenal, CompanionTab.Account),
            CompanionTab.entries,
        )
    }

    @Test
    fun profileBottomTabOpensAccountWhileIntelRemainsAStandaloneDestination() {
        assertEquals(AppDestination.Account, CompanionTab.Account.toDestination())
        assertEquals(CompanionTab.Account, CompanionUiState(activeDestination = AppDestination.Account).selectedTab)
        assertNull(CompanionUiState(activeDestination = AppDestination.Intel).selectedTab)
    }

    @Test
    fun idleBeforeStartEvenWhenPermissionAlreadyGranted() {
        val state = CompanionUiState(
            activeDestination = AppDestination.Scanner,
            hasCameraPermission = true,
            scannerRequested = false,
        )
        assertEquals(ScannerCameraStatus.Idle, state.scannerCameraStatus)
    }

    @Test
    fun runningOnlyOnScannerDestinationWhenRequestedAndPermitted() {
        val running = CompanionUiState(
            activeDestination = AppDestination.Scanner,
            scannerRequested = true,
            hasCameraPermission = true,
        )
        assertEquals(ScannerCameraStatus.Running, running.scannerCameraStatus)

        listOf(
            AppDestination.Dashboard,
            AppDestination.Map,
            AppDestination.Meta,
            AppDestination.Intel,
            AppDestination.Account,
        ).forEach { nonScanner ->
            val paused = running.copy(activeDestination = nonScanner)
            assertEquals(ScannerCameraStatus.PausedOffTab, paused.scannerCameraStatus)
        }
    }

    @Test
    fun deniedStatusCoversBothRetryableAndPermanentDenial() {
        val deniedOnce = CompanionUiState(
            cameraPermissionDenied = true,
            cameraPermissionPermanentlyDenied = false,
        )
        val deniedPermanently = deniedOnce.copy(cameraPermissionPermanentlyDenied = true)

        assertEquals(ScannerCameraStatus.PermissionDenied, deniedOnce.scannerCameraStatus)
        assertEquals(ScannerCameraStatus.PermissionDenied, deniedPermanently.scannerCameraStatus)
    }

    @Test
    fun cameraUnavailableOverridesRunningWhileScannerRequested() {
        val unavailable = CompanionUiState(
            activeDestination = AppDestination.Scanner,
            scannerRequested = true,
            hasCameraPermission = true,
            cameraUnavailable = true,
        )
        assertEquals(ScannerCameraStatus.CameraUnavailable, unavailable.scannerCameraStatus)
    }

    @Test
    fun reticleColorIsCompletelyIndependentFromPersonalAccentPreset() {
        TacticalAccentPreset.entries.forEach { preset ->
            applyAccentPreset(preset)
            assertEquals(BrandColors.primary, ScannerReticleColor.HUD_ACCENT.resolveColor())
            assertEquals(TrustSemanticColors.verifiedGreen, ScannerReticleColor.SIGNAL_GREEN.resolveColor())
            assertEquals(ZonePulseColors.text, ScannerReticleColor.TACTICAL_WHITE.resolveColor())
            assertEquals(TrustSemanticColors.revokedRed, ScannerReticleColor.TARGET_RED.resolveColor())
        }
        applyAccentPreset(TacticalAccentPreset.SIGNAL_CYAN)
    }

    @Test
    fun gameContextTracksKnownUnknownAndManualPatchOverride() {
        val unknown = GameContextState()
        assertFalse(unknown.isPatchKnown)
        assertFalse(unknown.isCatalogPatchKnown)
        assertFalse(unknown.hasManualPatchOverride)
        assertNull(unknown.effectivePatchId)

        val catalogSynced = unknown.copy(
            catalogPatchId = "season-1-reloaded",
            catalogPatchLabel = "Season 1 Reloaded",
        )
        assertTrue(catalogSynced.isPatchKnown)
        assertTrue(catalogSynced.isCatalogPatchKnown)
        assertFalse(catalogSynced.hasManualPatchOverride)
        assertEquals("season-1-reloaded", catalogSynced.effectivePatchId)
        assertEquals("Season 1 Reloaded", catalogSynced.effectivePatchLabel)

        val manualOverride = catalogSynced.copy(
            selectedMode = GameMode.BattleRoyale,
            selectedMapId = "verdansk-br",
            selectedPatchId = "season-1-launch",
        )
        assertTrue(manualOverride.hasManualPatchOverride)
        assertEquals("season-1-launch", manualOverride.effectivePatchId)
        assertEquals("verdansk-br", manualOverride.activeMap.id)
    }

    @Test
    fun preferenceEnumIdsRoundTripAndFallbackSafely() {
        TacticalAccentPreset.entries.forEach { preset ->
            assertEquals(preset, TacticalAccentPreset.fromId(preset.id))
        }
        assertEquals(TacticalAccentPreset.SIGNAL_CYAN, TacticalAccentPreset.fromId(null))
        assertEquals(TacticalAccentPreset.SIGNAL_CYAN, TacticalAccentPreset.fromId("unknown"))

        ScannerReticleStyle.entries.forEach { style ->
            assertEquals(style, ScannerReticleStyle.fromId(style.id))
        }
        assertEquals(ScannerReticleStyle.CORNERS, ScannerReticleStyle.fromId(null))
        assertEquals(ScannerReticleStyle.CORNERS, ScannerReticleStyle.fromId("unknown"))

        ScannerReticleColor.entries.forEach { color ->
            assertEquals(color, ScannerReticleColor.fromId(color.id))
        }
        assertEquals(ScannerReticleColor.HUD_ACCENT, ScannerReticleColor.fromId(null))
        assertEquals(ScannerReticleColor.HUD_ACCENT, ScannerReticleColor.fromId("unknown"))

        OcrScanFilter.entries.forEach { filter ->
            assertEquals(filter, OcrScanFilter.fromId(filter.name))
        }
        assertEquals(OcrScanFilter.FOCUS_FRAME, OcrScanFilter.fromId(null))
        assertEquals(OcrScanFilter.FOCUS_FRAME, OcrScanFilter.fromId("unknown"))
    }
}
