package com.zonepulse.app.ui.state

import android.content.Context
import androidx.core.content.edit
import com.zonepulse.app.ui.theme.TacticalAccentPreset

internal object CompanionPreferences {
    internal const val PREFS_NAME = "zonepulse_companion_prefs"
    private const val KEY_ACCENT_PRESET = "accent_preset"
    private const val KEY_RETICLE_STYLE = "reticle_style"
    private const val KEY_RETICLE_COLOR = "reticle_color"
    private const val KEY_PLATFORM = "gaming_platform"

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun loadAccentPreset(context: Context): TacticalAccentPreset =
        runCatching {
            val saved = prefs(context).getString(KEY_ACCENT_PRESET, null)
            TacticalAccentPreset.fromId(saved)
        }.getOrDefault(TacticalAccentPreset.SIGNAL_CYAN)

    fun saveAccentPreset(context: Context, preset: TacticalAccentPreset) {
        runCatching {
            prefs(context).edit { putString(KEY_ACCENT_PRESET, preset.id) }
        }
    }

    fun loadReticleStyle(context: Context): ScannerReticleStyle =
        runCatching {
            val saved = prefs(context).getString(KEY_RETICLE_STYLE, null)
            ScannerReticleStyle.fromId(saved)
        }.getOrDefault(ScannerReticleStyle.CORNERS)

    fun saveReticleStyle(context: Context, style: ScannerReticleStyle) {
        runCatching {
            prefs(context).edit { putString(KEY_RETICLE_STYLE, style.id) }
        }
    }

    fun loadReticleColor(context: Context): ScannerReticleColor =
        runCatching {
            val saved = prefs(context).getString(KEY_RETICLE_COLOR, null)
            ScannerReticleColor.fromId(saved)
        }.getOrDefault(ScannerReticleColor.HUD_ACCENT)

    fun saveReticleColor(context: Context, color: ScannerReticleColor) {
        runCatching {
            prefs(context).edit { putString(KEY_RETICLE_COLOR, color.id) }
        }
    }

    fun loadPlatform(context: Context): GamingPlatform =
        runCatching {
            val saved = prefs(context).getString(KEY_PLATFORM, null)
            GamingPlatform.entries.firstOrNull { it.name == saved } ?: GamingPlatform.UNSET
        }.getOrDefault(GamingPlatform.UNSET)

    fun savePlatform(context: Context, platform: GamingPlatform) {
        runCatching {
            prefs(context).edit { putString(KEY_PLATFORM, platform.name) }
        }
    }
}
