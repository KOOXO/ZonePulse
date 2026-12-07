package com.zonepulse.app.ui.theme

import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import com.zonepulse.app.R

/**
 * Decorative personal UI accent presets (Layer 3).
 * Affects ONLY uncritical decorative UI elements (such as card corner brackets and subtle accent lines).
 * Never overrides [BrandColors], [TrustSemanticColors], or Scanner Reticle settings.
 */
enum class TacticalAccentPreset(
    val id: String,
    @StringRes val labelRes: Int,
    val primary: Color,
    val tint: Color,
    val border: Color,
) {
    SIGNAL_CYAN(
        id = "signal_cyan",
        labelRes = R.string.prefs_accent_cyan,
        primary = Color(0xFF22D3EE),
        tint = Color(0x2422D3EE),
        border = Color(0x8822D3EE),
    ),
    TACTICAL_AMBER(
        id = "tactical_amber",
        labelRes = R.string.prefs_accent_amber,
        primary = Color(0xFFFF9D00),
        tint = Color(0x24FF9D00),
        border = Color(0x88FF9D00),
    ),
    ICE_BLUE(
        id = "ice_blue",
        labelRes = R.string.prefs_accent_ice,
        primary = Color(0xFF7DD3FC),
        tint = Color(0x247DD3FC),
        border = Color(0x887DD3FC),
    ),
    NVG_GREEN(
        id = "nvg_green",
        labelRes = R.string.prefs_accent_nvg,
        primary = Color(0xFF34D399),
        tint = Color(0x2434D399),
        border = Color(0x8834D399),
    ),
    ;

    companion object {
        fun fromId(id: String?): TacticalAccentPreset =
            entries.firstOrNull { it.id == id } ?: SIGNAL_CYAN
    }
}

internal var activeAccentState by mutableStateOf(TacticalAccentPreset.SIGNAL_CYAN)
    private set

internal fun applyAccentPreset(preset: TacticalAccentPreset) {
    if (activeAccentState != preset) {
        activeAccentState = preset
    }
}

val LocalPersonalUiAccent = staticCompositionLocalOf { TacticalAccentPreset.SIGNAL_CYAN }

object ZonePulseColors {
    val background = Color(0xFF06090D)
    val surface0 = Color(0xFF0E141B)
    val surface1 = Color(0xFF141C26)
    val surface2 = Color(0xFF1A2431)
    val surface3 = Color(0xFF222F40)

    val surface = surface0
    val raised = surface1
    val border = Color(0xFF242A38)
    val borderStrong = Color(0xFF363F54)
    val outlineSoft = Color(0x2994A3B8) // rgba(148, 163, 184, 0.16)

    /** CoD Tactical Accents */
    val tacticalGreen = Color(0xFF4ADE80)
    val apexGold = Color(0xFFFBBF24)
    val signalRed = Color(0xFFFB7185)

    /** Fixed primary brand color: Signal Cyan (#22D3EE). */
    val brandPrimary: Color = BrandColors.primary

    /** Fixed secondary brand highlight: Orange (#FF9D00). */
    val brandSecondary: Color = BrandColors.secondary

    /** Fixed secondary accent (legacy token kept immutable so PersonalUiAccent never overrides it). */
    val amber: Color = BrandColors.secondary

    /** Decorative personal UI accent ONLY (card corner brackets, subtle decorative accents). */
    val personalAccent: Color
        get() = activeAccentState.primary

    val gold = TrustSemanticColors.observationGold
    val signal = TrustSemanticColors.verifiedGreen
    val danger = TrustSemanticColors.revokedRed
    val text = Color(0xFFF1F5F9)
    val muted = Color(0xFFA0ABBE)
    val dim = Color(0xFF6B768B)
}

@Composable
fun ZonePulseBackground(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                brush = Brush.radialGradient(
                    colors = listOf(
                        Color(0xFF132030),
                        Color(0xFF06090D),
                    ),
                    center = Offset(200f, 150f),
                    radius = 1800f,
                ),
            ),
    ) {
        content()
    }
}

@Composable
fun ZonePulseTheme(
    accentPreset: TacticalAccentPreset? = null,
    content: @Composable () -> Unit,
) {
    val resolvedAccent = accentPreset ?: activeAccentState
    if (accentPreset != null) {
        SideEffect {
            applyAccentPreset(accentPreset)
        }
    }

    val colorScheme = remember {
        darkColorScheme(
            primary = BrandColors.primary,
            secondary = BrandColors.secondary,
            tertiary = TrustSemanticColors.verifiedGreen,
            background = ZonePulseColors.background,
            surface = ZonePulseColors.surface,
            surfaceVariant = ZonePulseColors.raised,
            outline = ZonePulseColors.border,
            outlineVariant = ZonePulseColors.borderStrong,
            onPrimary = ZonePulseColors.background,
            onSecondary = ZonePulseColors.background,
            onTertiary = ZonePulseColors.background,
            onBackground = ZonePulseColors.text,
            onSurface = ZonePulseColors.text,
            onSurfaceVariant = ZonePulseColors.muted,
            error = TrustSemanticColors.revokedRed,
            onError = Color.White,
        )
    }

    CompositionLocalProvider(LocalPersonalUiAccent provides resolvedAccent) {
        MaterialTheme(
            colorScheme = colorScheme,
            content = content,
        )
    }
}
