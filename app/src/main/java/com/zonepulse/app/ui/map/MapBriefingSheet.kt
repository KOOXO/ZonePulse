package com.zonepulse.app.ui.map

import android.content.Context
import android.content.Intent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.CenterFocusStrong
import androidx.compose.material.icons.rounded.CheckBox
import androidx.compose.material.icons.rounded.CheckBoxOutlineBlank
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.LocalLocale
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.net.toUri
import com.zonepulse.app.R
import com.zonepulse.app.audio.RadioSpeechController
import com.zonepulse.app.audio.TtsAvailabilityStatus
import com.zonepulse.app.data.knowledge.BunkerIntelRecord
import com.zonepulse.app.data.knowledge.PoiRecord
import com.zonepulse.app.ui.components.StatusPill
import com.zonepulse.app.ui.components.TacticalCard
import com.zonepulse.app.ui.components.TacticalCardHeader
import com.zonepulse.app.ui.components.performTacticalHaptic
import com.zonepulse.app.ui.theme.BrandColors
import com.zonepulse.app.ui.theme.TacticalPalette
import com.zonepulse.app.ui.theme.TacticalShapes
import com.zonepulse.app.ui.theme.TacticalType
import com.zonepulse.app.ui.theme.TrustSemanticColors
import com.zonepulse.app.ui.theme.ZonePulseColors

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun MapBriefingSheet(
    activeMap: MapRotationItem,
    onFocusInScanner: () -> Unit,
    onDismiss: () -> Unit,
    selectedSector: String? = null,
    selectedPoi: PoiRecord? = null,
    availablePois: List<PoiRecord> = emptyList(),
    bunkerIntelByPoi: Map<String, List<BunkerIntelRecord>> = emptyMap(),
    checklist: TacticalChecklist? = null,
    onToggleChecklistStep: ((String) -> Unit)? = null,
    onResetChecklist: (() -> Unit)? = null,
    onSpeakRadio: ((String) -> Unit)? = null,
    onShowMessage: ((String) -> Unit)? = null,
) {
    val context = LocalContext.current
    val languageCode = LocalLocale.current.platformLocale.language
    val checkedLabel = activeMap.checkedAt.takeIf { it.isNotBlank() }
        ?: stringResource(R.string.map_ext_date_unknown)

    var localChecklist by remember(
        activeMap.id,
        activeMap.mode,
        selectedSector,
        selectedPoi?.id,
        availablePois,
        languageCode,
    ) {
        mutableStateOf(
            if (selectedPoi != null) {
                val intelList = bunkerIntelByPoi[selectedPoi.id].orEmpty()
                MapTacticalChecklistBuilder.buildChecklistForPoi(
                    poiId = selectedPoi.id,
                    poiName = selectedPoi.name,
                    categoryName = selectedPoi.category.name,
                    sector = selectedPoi.sector,
                    hasDynamicCode = intelList.any { it.requiresInMatchVerification },
                    hasStaticVerifiedCode = intelList.any { it.isPermanent },
                    languageCode = languageCode,
                )
            } else {
                MapTacticalChecklistBuilder.buildChecklistForMapOrSector(
                    mapId = activeMap.id,
                    mapName = activeMap.name,
                    modeId = activeMap.mode.label,
                    sector = selectedSector,
                    poisInScope = availablePois,
                    bunkerIntelByPoi = bunkerIntelByPoi,
                    languageCode = languageCode,
                )
            },
        )
    }

    val effectiveChecklist = checklist ?: localChecklist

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
                .padding(horizontal = 18.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.Top,
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(
                        text = stringResource(R.string.map_briefing_kicker),
                        style = TacticalType.kicker,
                        color = BrandColors.secondary,
                    )
                    Text(
                        text = "${activeMap.name} · ${activeMap.mode.label}",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = ZonePulseColors.text,
                    )
                    Text(
                        text = localizedMapDescription(activeMap.id, activeMap.detail),
                        style = MaterialTheme.typography.bodySmall,
                        color = ZonePulseColors.muted,
                    )
                }
                Column(
                    horizontalAlignment = Alignment.End,
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    StatusPill(
                        text = stringResource(R.string.map_pill_confirmed),
                        containerColor = TrustSemanticColors.verifiedTint,
                        borderColor = TrustSemanticColors.verifiedBorder,
                        contentColor = TrustSemanticColors.verifiedGreen,
                        icon = Icons.Rounded.Verified,
                    )
                    if (!selectedSector.isNullOrBlank()) {
                        StatusPill(
                            text = stringResource(R.string.map_checklist_sector_badge, selectedSector),
                            containerColor = BrandColors.secondaryTint,
                            borderColor = BrandColors.secondaryBorder,
                            contentColor = BrandColors.secondary,
                        )
                    }
                }
            }

            TacticalChecklistCard(
                checklist = effectiveChecklist,
                onToggleStep = { stepId ->
                    if (onToggleChecklistStep != null) {
                        onToggleChecklistStep(stepId)
                    } else {
                        localChecklist = localChecklist.toggleStep(stepId)
                    }
                },
                onResetChecklist = {
                    if (onResetChecklist != null) {
                        onResetChecklist()
                    } else {
                        localChecklist = localChecklist.reset()
                    }
                },
                onSpeakRadio = onSpeakRadio,
                onShowMessage = onShowMessage,
            )

            Surface(
                shape = TacticalShapes.innerTile,
                color = ZonePulseColors.raised,
                border = BorderStroke(1.dp, BrandColors.secondaryBorder),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = stringResource(R.string.map_briefing_mode_rules_title),
                        style = TacticalType.kicker,
                        color = BrandColors.secondary,
                    )
                    Text(
                        text = stringResource(verifiedModeBriefingDescRes(activeMap.mode)),
                        style = MaterialTheme.typography.bodyMedium,
                        color = ZonePulseColors.text.copy(alpha = 0.92f),
                        lineHeight = 20.sp,
                    )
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
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = stringResource(R.string.map_briefing_gaps_title),
                            style = TacticalType.kicker,
                            color = ZonePulseColors.gold,
                        )
                        StatusPill(
                            text = stringResource(R.string.map_pack_unavailable_pill),
                            containerColor = ZonePulseColors.surface,
                            borderColor = ZonePulseColors.borderStrong,
                            contentColor = ZonePulseColors.gold,
                            icon = Icons.Rounded.Layers,
                        )
                    }
                    Text(
                        text = stringResource(R.string.map_briefing_gaps_body),
                        style = MaterialTheme.typography.bodySmall,
                        color = ZonePulseColors.muted,
                        lineHeight = 18.sp,
                    )
                }
            }

            HorizontalDivider(color = ZonePulseColors.border)

            Surface(
                shape = TacticalShapes.innerTile,
                color = ZonePulseColors.raised,
                border = BorderStroke(1.dp, ZonePulseColors.border),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(
                        text = stringResource(R.string.map_briefing_source_title),
                        style = TacticalType.kicker,
                        color = ZonePulseColors.muted,
                    )
                    Text(
                        text = activeMap.sourcePublisher,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = ZonePulseColors.text,
                    )
                    Text(
                        text = stringResource(R.string.source_checked_at, checkedLabel),
                        style = TacticalType.telemetry,
                        color = ZonePulseColors.dim,
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                if (activeMap.sourceUrl.isNotBlank()) {
                    OutlinedButton(
                        onClick = { openMapExternalUrl(context, activeMap.sourceUrl) },
                        modifier = Modifier.weight(1f),
                        shape = TacticalShapes.innerTile,
                        border = BorderStroke(1.dp, ZonePulseColors.borderStrong),
                        colors = ButtonDefaults.outlinedButtonColors(
                            contentColor = ZonePulseColors.text,
                        ),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(modifier = Modifier.size(6.dp))
                        Text(
                            text = stringResource(R.string.map_briefing_open_source),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                FilledTonalButton(
                    onClick = {
                        onDismiss()
                        onFocusInScanner()
                    },
                    modifier = Modifier.weight(1f),
                    shape = TacticalShapes.innerTile,
                    colors = ButtonDefaults.filledTonalButtonColors(
                        containerColor = BrandColors.primaryTint,
                        contentColor = BrandColors.primary,
                    ),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.CenterFocusStrong,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(modifier = Modifier.size(6.dp))
                    Text(
                        text = stringResource(R.string.map_btn_focus_scanner),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

@Composable
internal fun TacticalChecklistCard(
    checklist: TacticalChecklist,
    onToggleStep: (String) -> Unit,
    onResetChecklist: () -> Unit,
    modifier: Modifier = Modifier,
    onSpeakRadio: ((String) -> Unit)? = null,
    onShowMessage: ((String) -> Unit)? = null,
) {
    val context = LocalContext.current
    val resources = LocalResources.current
    val haptic = LocalHapticFeedback.current
    val isInPreview = LocalInspectionMode.current
    val locale = LocalLocale.current.platformLocale
    val languageCode = locale.language

    // Safe fallback controller ONLY when caller does not supply shared onSpeakRadio
    val fallbackSpeechController = remember(isInPreview, onSpeakRadio) {
        if (!isInPreview && onSpeakRadio == null) RadioSpeechController(context) else null
    }
    DisposableEffect(fallbackSpeechController) {
        onDispose { fallbackSpeechController?.close() }
    }

    TacticalCard(
        modifier = modifier,
        borderColor = if (checklist.isFullyCompleted) {
            TacticalPalette.signalBorder
        } else {
            TacticalPalette.amberBorder
        },
        bracketColor = if (checklist.isFullyCompleted) {
            ZonePulseColors.signal
        } else {
            ZonePulseColors.amber
        },
    ) {
        TacticalCardHeader(
            title = stringResource(
                R.string.map_checklist_kicker,
                checklist.completedCount,
                checklist.totalCount,
            ),
            titleColor = if (checklist.isFullyCompleted) {
                ZonePulseColors.signal
            } else {
                ZonePulseColors.amber
            },
        ) {
            StatusPill(
                text = checklist.category,
                containerColor = if (checklist.isFullyCompleted) {
                    TacticalPalette.signalTint
                } else {
                    TacticalPalette.amberTint
                },
                borderColor = if (checklist.isFullyCompleted) {
                    TacticalPalette.signalBorder
                } else {
                    TacticalPalette.amberBorder
                },
                contentColor = if (checklist.isFullyCompleted) {
                    ZonePulseColors.signal
                } else {
                    ZonePulseColors.amber
                },
            )
        }

        Spacer(modifier = Modifier.height(4.dp))

        Text(
            text = checklist.title,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
            color = ZonePulseColors.text,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )

        Spacer(modifier = Modifier.height(8.dp))

        LinearProgressIndicator(
            progress = { checklist.progressPercent },
            modifier = Modifier
                .fillMaxWidth()
                .height(4.dp)
                .clip(TacticalShapes.pill),
            color = if (checklist.isFullyCompleted) ZonePulseColors.signal else ZonePulseColors.amber,
            trackColor = ZonePulseColors.border,
        )

        Spacer(modifier = Modifier.height(10.dp))

        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            checklist.steps.forEach { step ->
                Surface(
                    onClick = {
                        performTacticalHaptic(haptic)
                        onToggleStep(step.id)
                    },
                    shape = TacticalShapes.innerTile,
                    color = if (step.isDone) {
                        TacticalPalette.signalTint.copy(alpha = 0.35f)
                    } else {
                        ZonePulseColors.raised
                    },
                    border = BorderStroke(
                        1.dp,
                        if (step.isDone) TacticalPalette.signalBorder else ZonePulseColors.border,
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 52.dp),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = if (step.isDone) {
                                Icons.Rounded.CheckBox
                            } else {
                                Icons.Rounded.CheckBoxOutlineBlank
                            },
                            contentDescription = null,
                            tint = if (step.isDone) ZonePulseColors.signal else ZonePulseColors.muted,
                            modifier = Modifier.size(20.dp),
                        )
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            Text(
                                text = step.title,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = if (step.isDone) ZonePulseColors.signal else ZonePulseColors.text,
                            )
                            Text(
                                text = step.detail,
                                style = MaterialTheme.typography.bodySmall,
                                color = ZonePulseColors.muted,
                            )
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            FilledTonalButton(
                onClick = {
                    performTacticalHaptic(haptic)
                    val announcement = checklist.getSpeechAnnouncement(languageCode)
                    if (onSpeakRadio != null) {
                        onSpeakRadio(announcement)
                    } else if (fallbackSpeechController != null) {
                        val status = fallbackSpeechController.speak(announcement)
                        if (status != TtsAvailabilityStatus.READY &&
                            status != TtsAvailabilityStatus.INITIALIZING
                        ) {
                            onShowMessage?.invoke(
                                resources.getString(
                                    R.string.map_checklist_tts_unavailable,
                                    locale.getDisplayName(locale),
                                ),
                            )
                        }
                    }
                },
                shape = TacticalShapes.innerTile,
                modifier = Modifier.weight(1f),
                colors = ButtonDefaults.filledTonalButtonColors(
                    containerColor = TacticalPalette.amberTint,
                    contentColor = ZonePulseColors.amber,
                ),
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.VolumeUp,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp),
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = stringResource(R.string.map_checklist_radio_btn),
                    style = TacticalType.kicker.copy(fontSize = 10.sp),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            OutlinedButton(
                onClick = {
                    performTacticalHaptic(haptic)
                    onResetChecklist()
                },
                shape = TacticalShapes.innerTile,
                border = BorderStroke(1.dp, ZonePulseColors.borderStrong),
                colors = ButtonDefaults.outlinedButtonColors(
                    contentColor = ZonePulseColors.text,
                ),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Refresh,
                    contentDescription = null,
                    modifier = Modifier.size(15.dp),
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = stringResource(R.string.map_checklist_reset_btn),
                    style = TacticalType.kicker.copy(fontSize = 10.sp),
                    maxLines = 1,
                )
            }
        }
    }
}

internal fun openMapExternalUrl(context: Context, url: String) {
    if (url.isBlank()) return
    runCatching {
        val intent = Intent(Intent.ACTION_VIEW, url.toUri()).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    }
}

