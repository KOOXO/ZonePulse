package com.zonepulse.app.ui.sheets

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Computer
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material.icons.rounded.SportsEsports
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.SliderState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.zonepulse.app.BuildConfig
import com.zonepulse.app.data.OfficialCatalogSeeder
import com.zonepulse.app.data.sync.CatalogSyncSnapshot
import com.zonepulse.app.data.sync.CatalogSyncStatus
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLocale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zonepulse.app.R
import com.zonepulse.app.audio.TtsAvailabilityStatus
import com.zonepulse.app.data.GameCatalog
import com.zonepulse.app.data.GameMap
import com.zonepulse.app.data.GameMode
import com.zonepulse.app.ui.components.StatusPill
import com.zonepulse.app.ui.map.localizedMapDescription
import com.zonepulse.app.ui.scanner.drawScannerReticleOverlay
import com.zonepulse.app.ui.state.GameContextState
import com.zonepulse.app.ui.state.GamingPlatform
import com.zonepulse.app.ui.state.ScannerReticleColor
import com.zonepulse.app.ui.state.ScannerReticleStyle
import com.zonepulse.app.ui.state.TtsUiAvailability
import com.zonepulse.app.ui.state.TtsUiConfig
import com.zonepulse.app.ui.theme.BrandColors
import com.zonepulse.app.ui.theme.TacticalAccentPreset
import com.zonepulse.app.ui.theme.TacticalPalette
import com.zonepulse.app.ui.theme.TacticalShapes
import com.zonepulse.app.ui.theme.TacticalType
import com.zonepulse.app.ui.theme.ZonePulseColors
import com.zonepulse.app.ui.theme.ZonePulseTheme
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun MapModePickerSheet(
    gameContext: GameContextState,
    onSelect: (GameMode, GameMap, String?) -> Unit,
    onDismiss: () -> Unit,
) {
    var sheetMode by remember(gameContext.selectedMode) {
        mutableStateOf(gameContext.selectedMode.takeIf { it in GameMode.selectableModes } ?: GameMode.BattleRoyale)
    }
    var sheetPatchId by remember(gameContext.selectedPatchId) { mutableStateOf(gameContext.selectedPatchId) }
    val maps = GameCatalog.maps.filter { it.mode == sheetMode }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = ZonePulseColors.surface,
        contentColor = ZonePulseColors.text,
        dragHandle = { BottomSheetDefaults.DragHandle(color = ZonePulseColors.borderStrong) },
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(horizontal = 16.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = stringResource(R.string.sheet_map_kicker),
                    style = TacticalType.kicker,
                    color = BrandColors.primary,
                )
                Text(
                    text = stringResource(R.string.sheet_map_title),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    text = stringResource(R.string.sheet_map_desc),
                    style = MaterialTheme.typography.bodySmall,
                    color = ZonePulseColors.muted,
                )
            }

            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                GameMode.selectableModes.forEachIndexed { index, mode ->
                    val selected = mode == sheetMode
                    SegmentedButton(
                        selected = selected,
                        onClick = { sheetMode = mode },
                        shape = SegmentedButtonDefaults.itemShape(
                            index = index,
                            count = GameMode.selectableModes.size,
                            baseShape = TacticalShapes.innerTile,
                        ),
                        colors = SegmentedButtonDefaults.colors(
                            activeContainerColor = BrandColors.primaryTint,
                            activeContentColor = BrandColors.primary,
                            activeBorderColor = BrandColors.primaryBorder,
                            inactiveContainerColor = ZonePulseColors.raised,
                            inactiveContentColor = ZonePulseColors.muted,
                            inactiveBorderColor = ZonePulseColors.border,
                        ),
                        icon = {},
                    ) {
                        Text(
                            text = mode.label,
                            maxLines = 1,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                        )
                    }
                }
            }

            maps.forEach { map ->
                val isSelected = map.id == gameContext.selectedMapId
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(TacticalShapes.innerTile)
                        .clickable {
                            onSelect(sheetMode, map, sheetPatchId)
                            onDismiss()
                        },
                    shape = TacticalShapes.innerTile,
                    color = if (isSelected) BrandColors.primaryTint else ZonePulseColors.raised,
                    border = BorderStroke(
                        1.dp,
                        if (isSelected) BrandColors.primaryBorder else ZonePulseColors.border,
                    ),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = map.name,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = ZonePulseColors.text,
                            )
                            Text(
                                text = localizedMapDescription(map.id, map.detail),
                                style = MaterialTheme.typography.bodySmall,
                                color = ZonePulseColors.muted,
                            )
                        }
                        if (isSelected) {
                            Icon(
                                imageVector = Icons.Rounded.CheckCircle,
                                contentDescription = stringResource(R.string.cd_selected),
                                tint = BrandColors.primary,
                            )
                        }
                    }
                }
            }

            HorizontalDivider(color = ZonePulseColors.border)

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = stringResource(R.string.sheet_patch_section_kicker),
                    style = TacticalType.kicker,
                    color = BrandColors.secondary,
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    val autoSelected = sheetPatchId == null
                    val autoLabel = gameContext.catalogPatchLabel?.takeIf { it.isNotBlank() }
                        ?.let { stringResource(R.string.sheet_patch_auto_option, it) }
                        ?: gameContext.catalogPatchId?.takeIf { it.isNotBlank() }
                            ?.let { stringResource(R.string.sheet_patch_auto_option, it) }
                        ?: stringResource(R.string.sheet_patch_auto_unknown)
                    FilterChip(
                        selected = autoSelected,
                        onClick = {
                            sheetPatchId = null
                            onSelect(sheetMode, gameContext.activeMap.takeIf { it.mode == sheetMode } ?: maps.first(), null)
                        },
                        shape = TacticalShapes.innerTile,
                        label = { Text(autoLabel) },
                        colors = FilterChipDefaults.filterChipColors(
                            containerColor = ZonePulseColors.raised,
                            labelColor = ZonePulseColors.muted,
                            selectedContainerColor = BrandColors.primaryTint,
                            selectedLabelColor = BrandColors.primary,
                        ),
                        border = FilterChipDefaults.filterChipBorder(
                            enabled = true,
                            selected = autoSelected,
                            borderColor = ZonePulseColors.border,
                            selectedBorderColor = BrandColors.primaryBorder,
                        ),
                    )
                    gameContext.availablePatches.forEach { option ->
                        val selected = sheetPatchId == option.patchId
                        FilterChip(
                            selected = selected,
                            onClick = {
                                sheetPatchId = option.patchId
                                onSelect(
                                    sheetMode,
                                    gameContext.activeMap.takeIf { it.mode == sheetMode } ?: maps.first(),
                                    option.patchId,
                                )
                            },
                            shape = TacticalShapes.innerTile,
                            label = {
                                Text(
                                    if (option.isCatalogCurrent) {
                                        "${option.patchLabel} · ${stringResource(R.string.context_patch_current_tag)}"
                                    } else {
                                        option.patchLabel
                                    },
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                containerColor = ZonePulseColors.raised,
                                labelColor = ZonePulseColors.muted,
                                selectedContainerColor = BrandColors.secondaryTint,
                                selectedLabelColor = BrandColors.secondary,
                            ),
                            border = FilterChipDefaults.filterChipBorder(
                                enabled = true,
                                selected = selected,
                                borderColor = ZonePulseColors.border,
                                selectedBorderColor = BrandColors.secondaryBorder,
                            ),
                        )
                    }
                }

                if (sheetPatchId != null &&
                    !gameContext.catalogPatchId.isNullOrBlank() &&
                    sheetPatchId != gameContext.catalogPatchId
                ) {
                    Text(
                        text = stringResource(
                            R.string.context_patch_override_warning,
                            sheetPatchId.orEmpty(),
                            gameContext.catalogPatchLabel ?: gameContext.catalogPatchId,
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = BrandColors.secondary,
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun TtsControlSheet(
    config: TtsUiConfig,
    availability: TtsUiAvailability,
    onConfigChange: (TtsUiConfig) -> Unit,
    onManualTestClick: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val testPhrase = stringResource(R.string.tts_test_phrase)
    val displayLocale = LocalLocale.current.platformLocale
    val targetDisplayName = availability.targetLocale.getDisplayName(displayLocale)
        .replaceFirstChar { if (it.isLowerCase()) it.titlecase(displayLocale) else it.toString() }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = ZonePulseColors.surface,
        contentColor = ZonePulseColors.text,
        dragHandle = { BottomSheetDefaults.DragHandle(color = ZonePulseColors.borderStrong) },
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(horizontal = 16.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.Top,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.sheet_tts_kicker),
                        style = TacticalType.kicker,
                        color = ZonePulseColors.amber,
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = stringResource(R.string.sheet_tts_title),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                    )
                }
                StatusPill(
                    text = stringResource(
                        if (config.enabled) R.string.sheet_tts_active else R.string.sheet_tts_muted,
                    ),
                    containerColor = if (config.enabled) TacticalPalette.signalTint else ZonePulseColors.raised,
                    borderColor = if (config.enabled) TacticalPalette.signalBorder else ZonePulseColors.border,
                    contentColor = if (config.enabled) ZonePulseColors.signal else ZonePulseColors.muted,
                    icon = if (config.enabled) Icons.AutoMirrored.Rounded.VolumeUp else Icons.AutoMirrored.Rounded.VolumeOff,
                )
            }

            Surface(
                shape = TacticalShapes.innerTile,
                color = ZonePulseColors.raised,
                border = BorderStroke(1.dp, ZonePulseColors.border),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Lock,
                        contentDescription = null,
                        tint = ZonePulseColors.gold,
                        modifier = Modifier.size(18.dp),
                    )
                    Text(
                        text = stringResource(R.string.sheet_tts_no_ocr_rule),
                        style = MaterialTheme.typography.bodySmall,
                        color = ZonePulseColors.muted,
                        lineHeight = 17.sp,
                    )
                }
            }

            // Availability feedback banner (never silently switches to a mismatched language)
            TtsAvailabilityBanner(
                availability = availability,
                targetDisplayName = targetDisplayName,
            )

            ToggleSettingTile(
                title = stringResource(R.string.sheet_tts_enable_title),
                subtitle = stringResource(R.string.sheet_tts_enable_sub),
                checked = config.enabled,
                onCheckedChange = { onConfigChange(config.copy(enabled = it)) },
            )

            ToggleSettingTile(
                title = stringResource(R.string.sheet_tts_radio_title),
                subtitle = stringResource(R.string.sheet_tts_radio_sub),
                checked = config.radioStyle,
                enabled = config.enabled,
                onCheckedChange = { onConfigChange(config.copy(radioStyle = it)) },
            )

            ToggleSettingTile(
                title = stringResource(R.string.sheet_tts_cues_title),
                subtitle = stringResource(R.string.sheet_tts_cues_sub),
                checked = config.soundCues,
                enabled = config.enabled,
                onCheckedChange = { onConfigChange(config.copy(soundCues = it)) },
            )

            // Dynamic TTS language selection: Automatic (device language) + only actually available TTS locales
            Surface(
                shape = TacticalShapes.innerTile,
                color = ZonePulseColors.raised,
                border = BorderStroke(1.dp, ZonePulseColors.border),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = stringResource(R.string.sheet_tts_language_label),
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Medium,
                        color = ZonePulseColors.text,
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        val autoSelected = config.selectedLanguageTag == null
                        FilterChip(
                            selected = autoSelected,
                            onClick = { onConfigChange(config.copy(selectedLanguageTag = null)) },
                            shape = TacticalShapes.innerTile,
                            label = { Text(stringResource(R.string.sheet_tts_lang_auto)) },
                            colors = FilterChipDefaults.filterChipColors(
                                containerColor = ZonePulseColors.surface,
                                labelColor = ZonePulseColors.muted,
                                selectedContainerColor = TacticalPalette.amberTint,
                                selectedLabelColor = ZonePulseColors.amber,
                            ),
                            border = FilterChipDefaults.filterChipBorder(
                                enabled = true,
                                selected = autoSelected,
                                borderColor = ZonePulseColors.border,
                                selectedBorderColor = TacticalPalette.amberBorder,
                            ),
                        )

                        availability.availableLocales.forEach { loc ->
                            val tag = loc.toLanguageTag()
                            val selected = config.selectedLanguageTag == tag
                            val label = loc.getDisplayName(displayLocale)
                                .replaceFirstChar { if (it.isLowerCase()) it.titlecase(displayLocale) else it.toString() }
                            FilterChip(
                                selected = selected,
                                onClick = { onConfigChange(config.copy(selectedLanguageTag = tag)) },
                                shape = TacticalShapes.innerTile,
                                label = { Text(label) },
                                colors = FilterChipDefaults.filterChipColors(
                                    containerColor = ZonePulseColors.surface,
                                    labelColor = ZonePulseColors.muted,
                                    selectedContainerColor = TacticalPalette.amberTint,
                                    selectedLabelColor = ZonePulseColors.amber,
                                ),
                                border = FilterChipDefaults.filterChipBorder(
                                    enabled = true,
                                    selected = selected,
                                    borderColor = ZonePulseColors.border,
                                    selectedBorderColor = TacticalPalette.amberBorder,
                                ),
                            )
                        }
                    }
                }
            }

            Surface(
                shape = TacticalShapes.innerTile,
                color = ZonePulseColors.raised,
                border = BorderStroke(1.dp, ZonePulseColors.border),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = stringResource(R.string.sheet_tts_volume),
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Medium,
                            color = ZonePulseColors.text,
                        )
                        Text(
                            text = stringResource(
                                R.string.sheet_tts_volume_pct,
                                (config.volume * 100).roundToInt(),
                            ),
                            style = TacticalType.telemetry,
                            color = if (config.enabled) ZonePulseColors.amber else ZonePulseColors.dim,
                        )
                    }
                    val volumeSliderState = remember {
                        SliderState(
                            value = config.volume.coerceIn(0f, 1f),
                            trackRange = 0f..1f,
                        )
                    }
                    LaunchedEffect(config.volume) {
                        val clamped = config.volume.coerceIn(0f, 1f)
                        if (kotlin.math.abs(volumeSliderState.value - clamped) > 0.0001f) {
                            volumeSliderState.value = clamped
                        }
                    }
                    Slider(
                        state = volumeSliderState,
                        onValueChange = { updated ->
                            volumeSliderState.value = updated
                            onConfigChange(config.copy(volume = updated))
                        },
                        enabled = config.enabled,
                        colors = SliderDefaults.colors(
                            thumbColor = ZonePulseColors.amber,
                            activeTrackColor = ZonePulseColors.amber,
                            inactiveTrackColor = ZonePulseColors.border,
                        ),
                    )
                }
            }

            FilledTonalButton(
                onClick = { onManualTestClick(testPhrase) },
                enabled = config.enabled,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(46.dp),
                shape = TacticalShapes.innerTile,
                border = if (config.enabled) BorderStroke(1.dp, TacticalPalette.amberBorder) else null,
                colors = ButtonDefaults.filledTonalButtonColors(
                    containerColor = TacticalPalette.amberTint,
                    contentColor = ZonePulseColors.amber,
                    disabledContainerColor = ZonePulseColors.raised,
                    disabledContentColor = ZonePulseColors.dim,
                ),
            ) {
                Icon(
                    imageVector = Icons.Rounded.RecordVoiceOver,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = stringResource(
                        if (config.enabled) {
                            R.string.sheet_tts_test_btn
                        } else {
                            R.string.sheet_tts_test_btn_disabled
                        },
                    ),
                    fontWeight = FontWeight.Bold,
                )
            }
        }
    }
}

@Composable
private fun TtsAvailabilityBanner(
    availability: TtsUiAvailability,
    targetDisplayName: String,
) {
    val isWarning = availability.status == TtsAvailabilityStatus.VOICE_MISSING ||
        availability.status == TtsAvailabilityStatus.LANGUAGE_NOT_SUPPORTED
    val isError = availability.status == TtsAvailabilityStatus.ENGINE_UNAVAILABLE ||
        availability.status == TtsAvailabilityStatus.CLOSED
    val isReady = availability.status == TtsAvailabilityStatus.READY

    val statusText = when (availability.status) {
        TtsAvailabilityStatus.IDLE,
        TtsAvailabilityStatus.INITIALIZING,
        -> stringResource(R.string.sheet_tts_status_checking)

        TtsAvailabilityStatus.READY -> stringResource(
            R.string.sheet_tts_status_ready,
            targetDisplayName,
        )

        TtsAvailabilityStatus.VOICE_MISSING -> stringResource(
            R.string.sheet_tts_status_voice_missing,
            targetDisplayName,
        )

        TtsAvailabilityStatus.LANGUAGE_NOT_SUPPORTED -> stringResource(
            R.string.sheet_tts_status_not_supported,
            targetDisplayName,
        )

        TtsAvailabilityStatus.ENGINE_UNAVAILABLE,
        TtsAvailabilityStatus.CLOSED,
        -> stringResource(R.string.sheet_tts_status_engine_unavailable)
    }

    Surface(
        shape = TacticalShapes.innerTile,
        color = when {
            isError -> TacticalPalette.dangerTint
            isWarning -> TacticalPalette.amberTint
            isReady -> TacticalPalette.signalTint
            else -> ZonePulseColors.raised
        },
        border = BorderStroke(
            1.dp,
            when {
                isError -> TacticalPalette.dangerBorder
                isWarning -> TacticalPalette.amberBorder
                isReady -> TacticalPalette.signalBorder
                else -> ZonePulseColors.border
            },
        ),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = if (isWarning || isError) Icons.Rounded.WarningAmber else Icons.Rounded.Info,
                contentDescription = null,
                tint = when {
                    isError -> ZonePulseColors.danger
                    isWarning -> ZonePulseColors.amber
                    isReady -> ZonePulseColors.signal
                    else -> ZonePulseColors.muted
                },
                modifier = Modifier.size(18.dp),
            )
            Text(
                text = statusText,
                style = MaterialTheme.typography.bodySmall,
                color = if (isWarning || isError) ZonePulseColors.text else ZonePulseColors.muted,
                lineHeight = 17.sp,
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun SettingsProfileSheet(
    platform: GamingPlatform,
    onPlatformChange: (GamingPlatform) -> Unit,
    accentPreset: TacticalAccentPreset,
    onAccentPresetChange: (TacticalAccentPreset) -> Unit,
    reticleStyle: ScannerReticleStyle,
    onReticleStyleChange: (ScannerReticleStyle) -> Unit,
    reticleColor: ScannerReticleColor,
    onReticleColorChange: (ScannerReticleColor) -> Unit,
    syncSnapshot: CatalogSyncSnapshot? = null,
    catalogVersion: Int = 0,
    onDismiss: () -> Unit,
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = ZonePulseColors.surface,
        contentColor = ZonePulseColors.text,
        dragHandle = { BottomSheetDefaults.DragHandle(color = ZonePulseColors.borderStrong) },
    ) {
        SettingsProfileContent(
            platform = platform,
            onPlatformChange = onPlatformChange,
            accentPreset = accentPreset,
            onAccentPresetChange = onAccentPresetChange,
            reticleStyle = reticleStyle,
            onReticleStyleChange = onReticleStyleChange,
            reticleColor = reticleColor,
            onReticleColorChange = onReticleColorChange,
            syncSnapshot = syncSnapshot,
            catalogVersion = catalogVersion,
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(horizontal = 16.dp)
                .padding(bottom = 24.dp),
        )
    }
}

@Composable
internal fun SettingsProfileContent(
    platform: GamingPlatform,
    onPlatformChange: (GamingPlatform) -> Unit,
    accentPreset: TacticalAccentPreset,
    onAccentPresetChange: (TacticalAccentPreset) -> Unit,
    reticleStyle: ScannerReticleStyle,
    onReticleStyleChange: (ScannerReticleStyle) -> Unit,
    reticleColor: ScannerReticleColor,
    onReticleColorChange: (ScannerReticleColor) -> Unit,
    modifier: Modifier = Modifier,
    syncSnapshot: CatalogSyncSnapshot? = null,
    catalogVersion: Int = 0,
) {
    val resolvedReticleColor = reticleColor.resolveColor()
    val reticleColorEnabled = reticleStyle != ScannerReticleStyle.OFF

    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = stringResource(R.string.sheet_settings_kicker),
                    style = TacticalType.kicker,
                    color = BrandColors.primary,
                )
                Text(
                    text = stringResource(R.string.sheet_settings_title),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    text = stringResource(R.string.sheet_settings_desc),
                    style = MaterialTheme.typography.bodySmall,
                    color = ZonePulseColors.muted,
                )
            }

            // Decorative Personal UI Accent Presets (Layer 3)
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = stringResource(R.string.prefs_personal_accent_kicker),
                    style = TacticalType.kicker,
                    color = BrandColors.primary,
                )
                Text(
                    text = stringResource(R.string.prefs_personal_accent_title),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = ZonePulseColors.text,
                )
                Text(
                    text = stringResource(R.string.prefs_personal_accent_desc),
                    style = MaterialTheme.typography.bodySmall,
                    color = ZonePulseColors.muted,
                )

                Column(
                    modifier = Modifier.selectableGroup(),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    TacticalAccentPreset.entries.chunked(2).forEach { rowItems ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            rowItems.forEach { preset ->
                                val selected = preset == accentPreset
                                Surface(
                                    modifier = Modifier
                                        .weight(1f)
                                        .defaultMinSize(minHeight = 52.dp)
                                        .clip(TacticalShapes.innerTile)
                                        .selectable(
                                            selected = selected,
                                            onClick = { onAccentPresetChange(preset) },
                                            role = Role.RadioButton,
                                        ),
                                    shape = TacticalShapes.innerTile,
                                    color = if (selected) preset.tint else ZonePulseColors.raised,
                                    border = BorderStroke(
                                        1.dp,
                                        if (selected) preset.border else ZonePulseColors.border,
                                    ),
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 10.dp, vertical = 10.dp),
                                        horizontalArrangement = Arrangement.spacedBy(7.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(14.dp)
                                                .clip(CircleShape)
                                                .background(preset.primary)
                                                .border(
                                                    1.dp,
                                                    ZonePulseColors.text.copy(alpha = 0.28f),
                                                    CircleShape,
                                                ),
                                        )
                                        Text(
                                            text = stringResource(preset.labelRes),
                                            style = MaterialTheme.typography.labelMedium.copy(fontSize = 12.5.sp),
                                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                            color = ZonePulseColors.text,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f),
                                        )
                                        if (selected) {
                                            Icon(
                                                imageVector = Icons.Rounded.CheckCircle,
                                                contentDescription = null,
                                                tint = preset.primary,
                                                modifier = Modifier.size(14.dp),
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            HorizontalDivider(color = ZonePulseColors.border)

            // Scanner Reticle Style & Color (100% independent of Personal UI Accent)
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = stringResource(R.string.prefs_reticle_kicker),
                    style = TacticalType.kicker,
                    color = BrandColors.primary,
                )
                Text(
                    text = stringResource(R.string.prefs_reticle_title),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = ZonePulseColors.text,
                )
                Text(
                    text = stringResource(R.string.prefs_reticle_independent_note),
                    style = MaterialTheme.typography.bodySmall,
                    color = ZonePulseColors.muted,
                )

                Surface(
                    shape = TacticalShapes.innerTile,
                    color = Color(0xFF050608),
                    border = BorderStroke(1.dp, ZonePulseColors.border),
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(78.dp),
                    ) {
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            drawScannerReticleOverlay(
                                reticleStyle = reticleStyle,
                                frameColor = BrandColors.primary,
                                reticleColor = resolvedReticleColor,
                                frameAlpha = 0.42f,
                                reticleAlpha = 0.95f,
                            )
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 10.dp, vertical = 6.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = stringResource(R.string.prefs_reticle_preview).uppercase(),
                                style = TacticalType.kicker.copy(fontSize = 9.sp),
                                color = ZonePulseColors.muted,
                            )
                            Text(
                                text = if (reticleColorEnabled) {
                                    "${stringResource(reticleStyle.labelRes).uppercase()} · ${stringResource(reticleColor.labelRes).uppercase()}"
                                } else {
                                    stringResource(reticleStyle.labelRes).uppercase()
                                },
                                style = TacticalType.kicker.copy(fontSize = 9.sp),
                                color = if (reticleColorEnabled) resolvedReticleColor else ZonePulseColors.muted,
                            )
                        }
                    }
                }

                Column(
                    modifier = Modifier.selectableGroup(),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    ScannerReticleStyle.entries.chunked(2).forEach { rowItems ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            rowItems.forEach { style ->
                                val selected = style == reticleStyle
                                Surface(
                                    modifier = Modifier
                                        .weight(1f)
                                        .defaultMinSize(minHeight = 48.dp)
                                        .clip(TacticalShapes.innerTile)
                                        .selectable(
                                            selected = selected,
                                            onClick = { onReticleStyleChange(style) },
                                            role = Role.RadioButton,
                                        ),
                                    shape = TacticalShapes.innerTile,
                                    color = if (selected) TacticalPalette.amberTint else ZonePulseColors.raised,
                                    border = BorderStroke(
                                        1.dp,
                                        if (selected) TacticalPalette.amberBorder else ZonePulseColors.border,
                                    ),
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 12.dp, vertical = 12.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Text(
                                            text = stringResource(style.labelRes),
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                            color = ZonePulseColors.text,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f),
                                        )
                                        if (selected) {
                                            Icon(
                                                imageVector = Icons.Rounded.CheckCircle,
                                                contentDescription = null,
                                                tint = ZonePulseColors.amber,
                                                modifier = Modifier.size(16.dp),
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(2.dp))

                Text(
                    text = stringResource(R.string.prefs_reticle_color_label),
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = if (reticleColorEnabled) ZonePulseColors.muted else ZonePulseColors.dim,
                )

                Column(
                    modifier = Modifier
                        .selectableGroup()
                        .alpha(if (reticleColorEnabled) 1f else 0.45f),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    ScannerReticleColor.entries.chunked(2).forEach { rowItems ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            rowItems.forEach { option ->
                                val selected = option == reticleColor
                                val swatchColor = option.resolveColor()
                                Surface(
                                    modifier = Modifier
                                        .weight(1f)
                                        .defaultMinSize(minHeight = 48.dp)
                                        .clip(TacticalShapes.innerTile)
                                        .selectable(
                                            selected = selected,
                                            enabled = reticleColorEnabled,
                                            onClick = { onReticleColorChange(option) },
                                            role = Role.RadioButton,
                                        ),
                                    shape = TacticalShapes.innerTile,
                                    color = if (selected) swatchColor.copy(alpha = 0.14f) else ZonePulseColors.raised,
                                    border = BorderStroke(
                                        1.dp,
                                        if (selected) swatchColor.copy(alpha = 0.65f) else ZonePulseColors.border,
                                    ),
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 10.dp, vertical = 10.dp),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(14.dp)
                                                .clip(CircleShape)
                                                .background(swatchColor)
                                                .border(
                                                    1.dp,
                                                    ZonePulseColors.text.copy(alpha = 0.28f),
                                                    CircleShape,
                                                ),
                                        )
                                        Text(
                                            text = stringResource(option.labelRes),
                                            style = MaterialTheme.typography.labelMedium.copy(fontSize = 12.5.sp),
                                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                            color = ZonePulseColors.text,
                                            maxLines = 1,
                                            softWrap = false,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f),
                                        )
                                        if (selected) {
                                            Icon(
                                                imageVector = Icons.Rounded.CheckCircle,
                                                contentDescription = null,
                                                tint = swatchColor,
                                                modifier = Modifier.size(14.dp),
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            HorizontalDivider(color = ZonePulseColors.border)

            // Gaming Platform
            Column(
                modifier = Modifier.selectableGroup(),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = stringResource(R.string.prefs_platform_kicker),
                    style = TacticalType.kicker,
                    color = ZonePulseColors.amber,
                )

                GamingPlatform.entries.forEach { option ->
                    val selected = option == platform
                    val icon = when (option) {
                        GamingPlatform.UNSET -> Icons.Rounded.Info
                        GamingPlatform.PC -> Icons.Rounded.Computer
                        GamingPlatform.PS5,
                        GamingPlatform.Xbox,
                        -> Icons.Rounded.SportsEsports
                    }

                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 48.dp)
                            .clip(TacticalShapes.innerTile)
                            .selectable(
                                selected = selected,
                                onClick = { onPlatformChange(option) },
                                role = Role.RadioButton,
                            ),
                        shape = TacticalShapes.innerTile,
                        color = if (selected) TacticalPalette.amberTint else ZonePulseColors.raised,
                        border = BorderStroke(
                            1.dp,
                            if (selected) TacticalPalette.amberBorder else ZonePulseColors.border,
                        ),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                imageVector = icon,
                                contentDescription = null,
                                tint = if (selected) ZonePulseColors.amber else ZonePulseColors.muted,
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = stringResource(option.fullLabelRes),
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = ZonePulseColors.text,
                                )
                                Text(
                                    text = stringResource(option.hudHintRes),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = ZonePulseColors.muted,
                                )
                            }
                            if (selected) {
                                Icon(
                                    imageVector = Icons.Rounded.CheckCircle,
                                    contentDescription = stringResource(R.string.cd_active),
                                    tint = ZonePulseColors.amber,
                                )
                            }
                        }
                    }
                }
            }

            HorizontalDivider(color = ZonePulseColors.border)

            // Catalog & Sync Status (explicitly distinguishes built-in offline catalog when URL is empty)
            val resolvedVersion = catalogVersion.takeIf { it > 0 }
                ?: syncSnapshot?.catalogVersion?.takeIf { it > 0 }
                ?: OfficialCatalogSeeder.VERSION
            val hasManifestUrl = BuildConfig.CATALOG_MANIFEST_URL.isNotBlank()
            val syncStatus = syncSnapshot?.status
            val isRemoteSynced = hasManifestUrl &&
                (syncStatus == CatalogSyncStatus.UPDATED || syncStatus == CatalogSyncStatus.UP_TO_DATE)
            val isRemoteFallback = hasManifestUrl &&
                (syncStatus == CatalogSyncStatus.OFFLINE || syncStatus == CatalogSyncStatus.FAILED)

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = stringResource(R.string.settings_catalog_kicker),
                    style = TacticalType.kicker,
                    color = BrandColors.primary,
                )
                Surface(
                    shape = TacticalShapes.innerTile,
                    color = ZonePulseColors.raised,
                    border = BorderStroke(
                        1.dp,
                        if (isRemoteSynced) TacticalPalette.signalBorder else TacticalPalette.amberBorder,
                    ),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = stringResource(
                                    when {
                                        isRemoteSynced -> R.string.settings_catalog_remote_title
                                        isRemoteFallback -> R.string.settings_catalog_fallback_title
                                        else -> R.string.settings_catalog_offline_title
                                    },
                                ),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = ZonePulseColors.text,
                                modifier = Modifier.weight(1f),
                            )
                            StatusPill(
                                text = stringResource(
                                    if (isRemoteSynced) R.string.meta_sync_status_auto
                                    else R.string.meta_sync_status_offline,
                                ),
                                containerColor = if (isRemoteSynced) TacticalPalette.signalTint else TacticalPalette.amberTint,
                                borderColor = if (isRemoteSynced) TacticalPalette.signalBorder else TacticalPalette.amberBorder,
                                contentColor = if (isRemoteSynced) ZonePulseColors.signal else ZonePulseColors.amber,
                            )
                        }
                        Text(
                            text = stringResource(
                                when {
                                    isRemoteSynced -> R.string.settings_catalog_remote_body
                                    isRemoteFallback -> R.string.settings_catalog_fallback_body
                                    else -> R.string.settings_catalog_offline_body
                                },
                                resolvedVersion,
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = ZonePulseColors.muted,
                            lineHeight = 18.sp,
                        )
                    }
                }
            }

            HorizontalDivider(color = ZonePulseColors.border)

            Surface(
                shape = TacticalShapes.innerTile,
                color = ZonePulseColors.raised,
                border = BorderStroke(1.dp, ZonePulseColors.border),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.Top,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.VerifiedUser,
                        contentDescription = null,
                        tint = ZonePulseColors.gold,
                        modifier = Modifier.size(18.dp),
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = stringResource(R.string.sheet_settings_privacy_title),
                            style = MaterialTheme.typography.labelLarge,
                            color = ZonePulseColors.text,
                        )
                        Text(
                            text = stringResource(R.string.sheet_settings_privacy_body),
                            style = MaterialTheme.typography.bodySmall,
                            color = ZonePulseColors.muted,
                            lineHeight = 18.sp,
                        )
                        Text(
                            text = stringResource(R.string.prefs_local_saved_hint),
                            style = MaterialTheme.typography.bodySmall,
                            color = ZonePulseColors.dim,
                            lineHeight = 17.sp,
                        )
                    }
                }
            }
    }
}

@Composable
private fun ToggleSettingTile(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    enabled: Boolean = true,
) {
    Surface(
        shape = TacticalShapes.innerTile,
        color = ZonePulseColors.raised,
        border = BorderStroke(1.dp, ZonePulseColors.border),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium,
                    color = if (enabled) ZonePulseColors.text else ZonePulseColors.dim,
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = if (enabled) ZonePulseColors.muted else ZonePulseColors.dim,
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Switch(
                checked = checked,
                onCheckedChange = onCheckedChange,
                enabled = enabled,
                colors = SwitchDefaults.colors(
                    checkedThumbColor = ZonePulseColors.background,
                    checkedTrackColor = ZonePulseColors.amber,
                    uncheckedThumbColor = ZonePulseColors.muted,
                    uncheckedTrackColor = ZonePulseColors.surface,
                    uncheckedBorderColor = ZonePulseColors.border,
                ),
            )
        }
    }
}

@Preview(showBackground = true, backgroundColor = 0xFF12151C)
@Composable
private fun SettingsProfilePreview() {
    ZonePulseTheme(accentPreset = TacticalAccentPreset.SIGNAL_CYAN) {
        SettingsProfileContent(
            platform = GamingPlatform.PS5,
            onPlatformChange = {},
            accentPreset = TacticalAccentPreset.SIGNAL_CYAN,
            onAccentPresetChange = {},
            reticleStyle = ScannerReticleStyle.CROSS,
            onReticleStyleChange = {},
            reticleColor = ScannerReticleColor.SIGNAL_GREEN,
            onReticleColorChange = {},
            modifier = Modifier
                .fillMaxWidth()
                .background(ZonePulseColors.surface)
                .padding(16.dp),
        )
    }
}
