package com.zonepulse.app.ui.state

import androidx.annotation.StringRes
import androidx.compose.ui.graphics.Color
import com.zonepulse.app.R
import com.zonepulse.app.audio.TtsAvailabilityStatus
import com.zonepulse.app.data.GameCatalog
import com.zonepulse.app.data.GameMap
import com.zonepulse.app.data.GameMode
import com.zonepulse.app.data.account.OperatorPlaystyleTag
import com.zonepulse.app.data.prefs.HistoricalScanSnapshot
import com.zonepulse.app.data.prefs.PersistedFavorites
import com.zonepulse.app.data.prefs.SavedWeaponBlueprint
import com.zonepulse.app.ui.arsenal.CommunityComment
import com.zonepulse.app.ui.map.TacticalChecklist
import com.zonepulse.app.ui.theme.BrandColors
import com.zonepulse.app.ui.theme.TacticalAccentPreset
import com.zonepulse.app.ui.theme.TrustSemanticColors
import com.zonepulse.app.ui.theme.ZonePulseColors
import java.util.Locale

enum class AppDestination {
    Dashboard,
    Scanner,
    Map,
    Meta,
    Intel,
    Account,
    ;

    fun toCompanionTabOrNull(): CompanionTab? = when (this) {
        Dashboard -> null
        Scanner -> CompanionTab.Scanner
        Map -> CompanionTab.Map
        Meta -> CompanionTab.Arsenal
        Account -> CompanionTab.Account
        Intel -> null
    }
}

enum class CompanionTab(@StringRes val labelRes: Int) {
    Scanner(R.string.tab_scanner),
    Map(R.string.tab_map),
    Arsenal(R.string.tab_arsenal),
    Account(R.string.tab_account),
    ;

    fun toDestination(): AppDestination = when (this) {
        Scanner -> AppDestination.Scanner
        Map -> AppDestination.Map
        Arsenal -> AppDestination.Meta
        Account -> AppDestination.Account
    }
}

data class PatchOption(
    val patchId: String,
    val patchLabel: String,
    val updatedAt: String = "",
    val isCatalogCurrent: Boolean = false,
)

/**
 * Shared game context across Dashboard, Scanner, Map, Meta, and Intel.
 * [catalogPatchId] reflects the authoritative active catalog patch in Room, while [selectedPatchId]
 * holds an optional user inspection selection without masking Trust/Freshness checks.
 */
data class GameContextState(
    val selectedMode: GameMode = GameMode.BattleRoyale,
    val selectedMapId: String = "hajin-br",
    val catalogPatchId: String? = null,
    val catalogPatchLabel: String? = null,
    val selectedPatchId: String? = null,
    val availablePatches: List<PatchOption> = emptyList(),
) {
    val activeMap: GameMap
        get() = GameCatalog.maps.firstOrNull { it.id == selectedMapId }
            ?: GameCatalog.maps.first { it.mode == selectedMode }

    val effectivePatchId: String?
        get() = selectedPatchId?.takeIf { it.isNotBlank() } ?: catalogPatchId?.takeIf { it.isNotBlank() }

    val effectivePatchLabel: String?
        get() = effectivePatchId?.let { id ->
            availablePatches.firstOrNull { it.patchId == id }?.patchLabel
                ?: catalogPatchLabel?.takeIf { catalogPatchId == id && it.isNotBlank() }
                ?: id
        }

    val isPatchKnown: Boolean
        get() = !effectivePatchId.isNullOrBlank()

    val isCatalogPatchKnown: Boolean
        get() = !catalogPatchId.isNullOrBlank()

    val hasManualPatchOverride: Boolean
        get() = !selectedPatchId.isNullOrBlank() &&
            !catalogPatchId.isNullOrBlank() &&
            selectedPatchId != catalogPatchId
}

enum class GamingPlatform(
    @StringRes val shortLabelRes: Int,
    @StringRes val fullLabelRes: Int,
    @StringRes val hudHintRes: Int,
) {
    UNSET(
        shortLabelRes = R.string.platform_unset_short,
        fullLabelRes = R.string.platform_unset_full,
        hudHintRes = R.string.platform_unset_hint,
    ),
    PS5(
        shortLabelRes = R.string.platform_ps5_short,
        fullLabelRes = R.string.platform_ps5_full,
        hudHintRes = R.string.platform_ps5_hint,
    ),
    Xbox(
        shortLabelRes = R.string.platform_xbox_short,
        fullLabelRes = R.string.platform_xbox_full,
        hudHintRes = R.string.platform_xbox_hint,
    ),
    PC(
        shortLabelRes = R.string.platform_pc_short,
        fullLabelRes = R.string.platform_pc_full,
        hudHintRes = R.string.platform_pc_hint,
    ),
}

enum class ScannerReticleStyle(
    val id: String,
    @StringRes val labelRes: Int,
) {
    CORNERS("corners", R.string.prefs_reticle_corners),
    CROSS("cross", R.string.prefs_reticle_cross),
    DOT("dot", R.string.prefs_reticle_dot),
    OFF("off", R.string.prefs_reticle_off),
    ;

    companion object {
        fun fromId(id: String?): ScannerReticleStyle =
            entries.firstOrNull { it.id == id } ?: CORNERS
    }
}

/**
 * Scanner reticle color options. Completely independent from [TacticalAccentPreset] (Personal UI Accent).
 */
enum class ScannerReticleColor(
    val id: String,
    @StringRes val labelRes: Int,
) {
    HUD_ACCENT("hud_accent", R.string.prefs_reticle_color_cyan),
    SIGNAL_GREEN("signal_green", R.string.prefs_reticle_color_signal),
    TACTICAL_WHITE("tactical_white", R.string.prefs_reticle_color_white),
    TARGET_RED("target_red", R.string.prefs_reticle_color_red),
    ;

    fun resolveColor(): Color = when (this) {
        HUD_ACCENT -> BrandColors.primary
        SIGNAL_GREEN -> TrustSemanticColors.verifiedGreen
        TACTICAL_WHITE -> ZonePulseColors.text
        TARGET_RED -> TrustSemanticColors.revokedRed
    }

    companion object {
        fun fromId(id: String?): ScannerReticleColor =
            entries.firstOrNull { it.id == id } ?: HUD_ACCENT
    }
}

enum class ScannerCameraStatus {
    Idle,
    Running,
    PausedOffTab,
    PermissionDenied,
    CameraUnavailable,
}

enum class OcrScanFilter {
    FOCUS_FRAME,
    FULL_FRAME,
    ;

    companion object {
        fun fromId(id: String?): OcrScanFilter =
            entries.firstOrNull { it.name == id } ?: FOCUS_FRAME
    }
}

data class OcrCandidateState(
    val literalText: String? = null,
    val updatedAtLabel: String? = null,
    val hadError: Boolean = false,
    val hasCompletedSample: Boolean = false,
    val isStabilizing: Boolean = false,
)

data class TtsUiConfig(
    val enabled: Boolean = false,
    val radioStyle: Boolean = true,
    val soundCues: Boolean = true,
    val volume: Float = 0.80f,
    /** Null means automatic resolution from the active Android app/device locale. */
    val selectedLanguageTag: String? = null,
)

data class TtsUiAvailability(
    val status: TtsAvailabilityStatus = TtsAvailabilityStatus.IDLE,
    val targetLocale: Locale = Locale.getDefault(),
    val availableLocales: List<Locale> = emptyList(),
)

enum class IntelHubSection {
    KNOWLEDGE,
    EVENT_TRACKER,
    SAVED_SCANS,
}

data class CompanionUiState(
    val activeDestination: AppDestination = AppDestination.Dashboard,
    val gameContext: GameContextState = GameContextState(),
    val platform: GamingPlatform = GamingPlatform.UNSET,
    val accentPreset: TacticalAccentPreset = TacticalAccentPreset.SIGNAL_CYAN,
    val reticleStyle: ScannerReticleStyle = ScannerReticleStyle.CORNERS,
    val reticleColor: ScannerReticleColor = ScannerReticleColor.HUD_ACCENT,
    val scannerRequested: Boolean = false,
    val hasCameraPermission: Boolean = false,
    val cameraPermissionDenied: Boolean = false,
    val cameraPermissionPermanentlyDenied: Boolean = false,
    val cameraUnavailable: Boolean = false,
    val ocrFilter: OcrScanFilter = OcrScanFilter.FOCUS_FRAME,
    val ocrCandidate: OcrCandidateState = OcrCandidateState(),
    val tts: TtsUiConfig = TtsUiConfig(),
    val ttsAvailability: TtsUiAvailability = TtsUiAvailability(),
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
    val intelInitialSection: IntelHubSection = IntelHubSection.KNOWLEDGE,
    val intelFocusedPoiId: String? = null,
    val intelFocusedScanId: String? = null,
    val mapFocusedPoiId: String? = null,
    val arsenalFocusedWeaponId: String? = null,
    val showMapPickerSheet: Boolean = false,
    val showTtsSheet: Boolean = false,
    val showSettingsSheet: Boolean = false,
) {
    val selectedTab: CompanionTab?
        get() = activeDestination.toCompanionTabOrNull()

    val selectedMode: GameMode
        get() = gameContext.selectedMode

    val selectedMapId: String
        get() = gameContext.selectedMapId

    val activeMap: GameMap
        get() = gameContext.activeMap

    val scannerCameraStatus: ScannerCameraStatus
        get() = when {
            cameraUnavailable && scannerRequested -> ScannerCameraStatus.CameraUnavailable
            cameraPermissionDenied -> ScannerCameraStatus.PermissionDenied
            !scannerRequested -> ScannerCameraStatus.Idle
            !hasCameraPermission -> ScannerCameraStatus.PermissionDenied
            activeDestination != AppDestination.Scanner -> ScannerCameraStatus.PausedOffTab
            else -> ScannerCameraStatus.Running
        }
}
