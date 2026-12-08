package com.zonepulse.app.data.prefs

import com.zonepulse.app.data.GameCatalog
import com.zonepulse.app.data.GameMode
import com.zonepulse.app.data.account.OperatorPlaystyleTag
import com.zonepulse.app.ui.arsenal.CommunityComment
import com.zonepulse.app.ui.map.TacticalChecklist
import com.zonepulse.app.ui.state.GamingPlatform
import com.zonepulse.app.ui.state.OcrScanFilter
import com.zonepulse.app.ui.state.ScannerReticleColor
import com.zonepulse.app.ui.state.ScannerReticleStyle
import com.zonepulse.app.ui.state.TtsUiConfig
import com.zonepulse.app.ui.theme.TacticalAccentPreset

data class PersistedGameContext(
    val selectedMode: GameMode = GameMode.BattleRoyale,
    val selectedMapId: String = "hajin-br",
    val selectedPatchId: String? = null,
) {
    companion object {
        fun validated(
            modeName: String?,
            mapId: String?,
            patchId: String?,
        ): PersistedGameContext {
            val parsedMode = GameMode.selectableModes.firstOrNull { it.name == modeName }
                ?: GameMode.BattleRoyale
            val matchingMap = GameCatalog.maps.firstOrNull {
                it.id == mapId && it.mode in GameMode.selectableModes
            }
            val resolvedMode = matchingMap?.mode ?: parsedMode
            val resolvedMapId = matchingMap?.id
                ?: GameCatalog.maps.first { it.mode == resolvedMode }.id
            return PersistedGameContext(
                selectedMode = resolvedMode,
                selectedMapId = resolvedMapId,
                selectedPatchId = patchId?.takeIf { it.isNotBlank() },
            )
        }
    }
}

data class PersistedSettings(
    val platform: GamingPlatform = GamingPlatform.UNSET,
    val personalAccentPreset: TacticalAccentPreset = TacticalAccentPreset.SIGNAL_CYAN,
    val reticleStyle: ScannerReticleStyle = ScannerReticleStyle.CORNERS,
    val reticleColor: ScannerReticleColor = ScannerReticleColor.HUD_ACCENT,
    val ocrFilter: OcrScanFilter = OcrScanFilter.FOCUS_FRAME,
    val tts: TtsUiConfig = TtsUiConfig(),
)

data class PersistedFavorites(
    val favoritePoiIds: Set<String> = emptySet(),
    val favoriteBuildIds: Set<String> = emptySet(),
    val watchedWeaponIds: Set<String> = emptySet(),
    val weaponPulseVotes: Map<String, Int> = emptyMap(),
)

/**
 * Immutable historical snapshot of a saved scanner hit.
 * [trustStatusAtScan] and [dataOriginAtScan] document the exact historical state at scan time;
 * re-opening a snapshot MUST re-evaluate against the live Knowledge Engine and never auto-promote.
 */
data class HistoricalScanSnapshot(
    val scanId: String,
    val scannedAtEpochMs: Long,
    val rawText: String,
    val normalizedText: String,
    val mapId: String,
    val modeId: String,
    val patchIdAtScan: String?,
    val trustStatusAtScan: String,
    val dataOriginAtScan: String?,
    val matchedPoiId: String?,
    val matchedIntelId: String?,
    val titleAtScan: String,
)

data class PersistedUserState(
    val context: PersistedGameContext = PersistedGameContext(),
    val settings: PersistedSettings = PersistedSettings(),
    val favorites: PersistedFavorites = PersistedFavorites(),
    val recentMapIds: List<String> = emptyList(),
    val recentWeaponIds: List<String> = emptyList(),
    val scanHistory: List<HistoricalScanSnapshot> = emptyList(),
    val savedBlueprints: List<SavedWeaponBlueprint> = emptyList(),
    val claimedEventRewardIds: Set<String> = emptySet(),
    val weaponComments: Map<String, List<CommunityComment>> = emptyMap(),
    val notificationPermissionPrompted: Boolean = false,
    val checklistStates: Map<String, TacticalChecklist> = emptyMap(),
    val operatorPlaystyleTags: Set<OperatorPlaystyleTag> = emptySet(),
    val signatureWeaponId: String? = null,
)
