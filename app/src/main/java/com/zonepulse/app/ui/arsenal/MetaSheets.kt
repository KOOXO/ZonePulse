package com.zonepulse.app.ui.arsenal

import android.content.ClipData
import android.content.Context
import android.content.Intent
import androidx.core.net.toUri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.BookmarkAdd
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarBorder
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.ClipEntry
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zonepulse.app.R
import com.zonepulse.app.data.CatalogRepository
import com.zonepulse.app.data.sync.CatalogSyncSnapshot
import com.zonepulse.app.data.sync.CatalogSyncStatus
import com.zonepulse.app.ui.components.FactorWeightRow
import com.zonepulse.app.ui.components.StatusPill
import com.zonepulse.app.ui.components.performTacticalHaptic
import com.zonepulse.app.ui.theme.BrandColors
import com.zonepulse.app.ui.theme.TacticalPalette
import com.zonepulse.app.ui.theme.TacticalShapes
import com.zonepulse.app.ui.theme.TacticalType
import com.zonepulse.app.ui.theme.ZonePulseColors
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun MetaTrustSheet(
    sources: List<MetaSourceItem>,
    catalogVersion: Int = 0,
    syncSnapshot: CatalogSyncSnapshot? = null,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current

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
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = stringResource(R.string.meta_trust_kicker),
                    style = TacticalType.kicker,
                    color = ZonePulseColors.amber,
                )
                Text(
                    text = stringResource(R.string.meta_trust_title),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = ZonePulseColors.text,
                )
                if (catalogVersion > 0) {
                    val isAutoSync = syncSnapshot?.status == CatalogSyncStatus.UPDATED ||
                        syncSnapshot?.status == CatalogSyncStatus.UP_TO_DATE
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        StatusPill(
                            text = stringResource(R.string.meta_sync_catalog_version, catalogVersion),
                            containerColor = TacticalPalette.amberTint,
                            borderColor = TacticalPalette.amberBorder,
                            contentColor = ZonePulseColors.amber,
                        )
                        StatusPill(
                            text = stringResource(
                                if (isAutoSync) R.string.meta_sync_status_auto
                                else R.string.meta_sync_status_offline,
                            ),
                            containerColor = if (isAutoSync) TacticalPalette.signalTint else ZonePulseColors.raised,
                            borderColor = if (isAutoSync) TacticalPalette.signalBorder else ZonePulseColors.borderStrong,
                            contentColor = if (isAutoSync) ZonePulseColors.signal else ZonePulseColors.muted,
                        )
                    }
                }
            }

            // 1. Three separated data layers
            Text(
                text = stringResource(R.string.meta_trust_layers_title),
                style = TacticalType.kicker,
                color = ZonePulseColors.muted,
            )
            TrustLayerCard(
                title = stringResource(R.string.meta_trust_layer_official),
                description = stringResource(R.string.meta_trust_layer_official_desc),
                accentColor = ZonePulseColors.gold,
                borderColor = TacticalPalette.goldBorder,
            )
            TrustLayerCard(
                title = stringResource(R.string.meta_trust_layer_editorial),
                description = stringResource(R.string.meta_trust_layer_editorial_desc),
                accentColor = ZonePulseColors.amber,
                borderColor = TacticalPalette.amberBorder,
            )
            TrustLayerCard(
                title = stringResource(R.string.meta_trust_layer_measured),
                description = stringResource(R.string.meta_trust_layer_measured_desc),
                accentColor = ZonePulseColors.signal,
                borderColor = TacticalPalette.signalBorder,
            )

            HorizontalDivider(color = ZonePulseColors.border)

            // 2. Meta Score v1 formula
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(R.string.arsenal_score_kicker),
                    style = TacticalType.kicker,
                    color = ZonePulseColors.amber,
                )
                StatusPill(
                    text = stringResource(R.string.arsenal_confidence_none),
                    containerColor = ZonePulseColors.raised,
                    borderColor = ZonePulseColors.borderStrong,
                    contentColor = ZonePulseColors.muted,
                    icon = Icons.Rounded.VerifiedUser,
                )
            }
            Text(
                text = stringResource(R.string.arsenal_score_desc),
                style = MaterialTheme.typography.bodySmall,
                color = ZonePulseColors.muted,
                lineHeight = 18.sp,
            )
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                FactorWeightRow(
                    label = stringResource(R.string.arsenal_factor_damage),
                    weightPercent = 35,
                    detail = stringResource(R.string.arsenal_factor_damage_desc),
                    accent = ZonePulseColors.amber,
                )
                FactorWeightRow(
                    label = stringResource(R.string.arsenal_factor_control),
                    weightPercent = 25,
                    detail = stringResource(R.string.arsenal_factor_control_desc),
                    accent = ZonePulseColors.gold,
                )
                FactorWeightRow(
                    label = stringResource(R.string.arsenal_factor_handling),
                    weightPercent = 20,
                    detail = stringResource(R.string.arsenal_factor_handling_desc),
                    accent = ZonePulseColors.amber,
                )
                FactorWeightRow(
                    label = stringResource(R.string.arsenal_factor_uptime),
                    weightPercent = 15,
                    detail = stringResource(R.string.arsenal_factor_uptime_desc),
                    accent = ZonePulseColors.gold,
                )
                FactorWeightRow(
                    label = stringResource(R.string.arsenal_factor_role),
                    weightPercent = 5,
                    detail = stringResource(R.string.arsenal_factor_role_desc),
                    accent = ZonePulseColors.muted,
                )
            }

            HorizontalDivider(color = ZonePulseColors.border)

            // 3. COD glossary
            Text(
                text = stringResource(R.string.meta_trust_glossary_title),
                style = TacticalType.kicker,
                color = ZonePulseColors.amber,
            )
            Surface(
                shape = TacticalShapes.innerTile,
                color = ZonePulseColors.raised,
                border = BorderStroke(1.dp, ZonePulseColors.border),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    GlossaryLine(stringResource(R.string.meta_glossary_ttk))
                    GlossaryLine(stringResource(R.string.meta_glossary_ads))
                    GlossaryLine(stringResource(R.string.meta_glossary_apex))
                    GlossaryLine(stringResource(R.string.meta_glossary_dmz))
                }
            }

            if (sources.isNotEmpty()) {
                HorizontalDivider(color = ZonePulseColors.border)
                Text(
                    text = stringResource(R.string.meta_trust_sources_title),
                    style = TacticalType.kicker,
                    color = ZonePulseColors.gold,
                )
                sources.forEach { source ->
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(TacticalShapes.innerTile)
                            .clickable(enabled = source.url.isNotBlank()) {
                                openExternalUrl(context, source.url)
                            },
                        shape = TacticalShapes.innerTile,
                        color = ZonePulseColors.raised,
                        border = BorderStroke(1.dp, ZonePulseColors.border),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = source.publisher,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = ZonePulseColors.text,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                val checkedLabel = source.checkedAt.takeIf { it.isNotBlank() }
                                    ?: stringResource(R.string.meta_data_date_unknown)
                                Text(
                                    text = "$checkedLabel · ${stringResource(R.string.meta_trust_open_url_hint)}",
                                    style = TacticalType.telemetry,
                                    color = ZonePulseColors.dim,
                                )
                            }
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                                contentDescription = null,
                                tint = ZonePulseColors.amber,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ApexAttachmentDetailSheet(
    item: MetaApexItem,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val resolvedEffect = localizedApexEffect(item.id, item.effect)
    val resolvedAvailability = localizedApexAvailability(item.id, item.availability)
    val blockedLabels = item.blockedSlotIds.map { slotId -> localizedSlotName(slotId) }
    val shareSlotSummary = if (blockedLabels.isEmpty()) {
        stringResource(R.string.meta_apex_slot_free)
    } else {
        blockedLabels.joinToString(", ")
    }
    val checkedLabel = item.checkedAt.takeIf { it.isNotBlank() }
        ?: stringResource(R.string.meta_data_date_unknown)
    val sharePayload = stringResource(
        R.string.meta_detail_share_text,
        item.name,
        item.weapon,
        resolvedEffect,
        resolvedAvailability,
        shareSlotSummary,
        item.sourceUrl,
        checkedLabel,
    )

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
                        text = stringResource(R.string.meta_detail_kicker),
                        style = TacticalType.kicker,
                        color = ZonePulseColors.gold,
                    )
                    Text(
                        text = item.name,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = ZonePulseColors.text,
                    )
                    Text(
                        text = stringResource(R.string.arsenal_weapon_label, item.weapon),
                        style = TacticalType.telemetry,
                        color = ZonePulseColors.amber,
                    )
                }
                StatusPill(
                    text = stringResource(R.string.arsenal_apex_pill),
                    containerColor = TacticalPalette.goldTint,
                    borderColor = TacticalPalette.goldBorder,
                    contentColor = ZonePulseColors.gold,
                    icon = Icons.Rounded.Bolt,
                )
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
                    Text(
                        text = stringResource(R.string.meta_detail_effect_label),
                        style = TacticalType.kicker,
                        color = ZonePulseColors.muted,
                    )
                    Text(
                        text = resolvedEffect,
                        style = MaterialTheme.typography.bodyMedium,
                        color = ZonePulseColors.text,
                        lineHeight = 20.sp,
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = stringResource(R.string.meta_detail_availability_label),
                        style = TacticalType.kicker,
                        color = ZonePulseColors.muted,
                    )
                    Text(
                        text = resolvedAvailability,
                        style = MaterialTheme.typography.bodySmall,
                        color = ZonePulseColors.amber,
                    )
                }
            }

            // Visual Gunsmith Slot Check
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = stringResource(R.string.meta_detail_slots_label),
                    style = TacticalType.kicker,
                    color = ZonePulseColors.amber,
                )
                Text(
                    text = stringResource(R.string.meta_detail_slots_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = ZonePulseColors.muted,
                    lineHeight = 18.sp,
                )
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    GunsmithSlot.entries.chunked(2).forEach { rowSlots ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            rowSlots.forEach { slot ->
                                val isBlocked = item.blockedSlotIds.contains(slot.id)
                                Surface(
                                    modifier = Modifier.weight(1f),
                                    shape = TacticalShapes.innerTile,
                                    color = if (isBlocked) TacticalPalette.dangerTint else ZonePulseColors.raised,
                                    border = BorderStroke(
                                        1.dp,
                                        if (isBlocked) TacticalPalette.dangerBorder else ZonePulseColors.border,
                                    ),
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 9.dp),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Icon(
                                            imageVector = if (isBlocked) Icons.Rounded.Block else Icons.Rounded.CheckCircle,
                                            contentDescription = null,
                                            tint = if (isBlocked) ZonePulseColors.danger else ZonePulseColors.signal,
                                            modifier = Modifier.size(16.dp),
                                        )
                                        Column {
                                            Text(
                                                text = stringResource(slot.labelRes),
                                                style = MaterialTheme.typography.bodySmall,
                                                fontWeight = FontWeight.SemiBold,
                                                color = ZonePulseColors.text,
                                            )
                                            Text(
                                                text = stringResource(
                                                    if (isBlocked) R.string.meta_detail_slot_status_blocked
                                                    else R.string.meta_detail_slot_status_free,
                                                ),
                                                style = TacticalType.kicker.copy(fontSize = 9.5.sp),
                                                color = if (isBlocked) ZonePulseColors.danger else ZonePulseColors.muted,
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Primary source & actions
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
                        text = stringResource(R.string.meta_detail_source_label),
                        style = TacticalType.kicker,
                        color = ZonePulseColors.muted,
                    )
                    Text(
                        text = item.sourcePublisher,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = ZonePulseColors.text,
                    )
                    if (item.checkedAt.isNotBlank()) {
                        Text(
                            text = stringResource(R.string.source_checked_at, item.checkedAt),
                            style = TacticalType.telemetry,
                            color = ZonePulseColors.dim,
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                if (item.sourceUrl.isNotBlank()) {
                    FilledTonalButton(
                        onClick = { openExternalUrl(context, item.sourceUrl) },
                        modifier = Modifier.weight(1f),
                        shape = TacticalShapes.innerTile,
                        colors = ButtonDefaults.filledTonalButtonColors(
                            containerColor = TacticalPalette.amberTint,
                            contentColor = ZonePulseColors.amber,
                        ),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(modifier = Modifier.size(6.dp))
                        Text(
                            text = stringResource(R.string.meta_detail_open_source),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                OutlinedButton(
                    onClick = { shareVerifiedText(context, item.name, sharePayload) },
                    modifier = Modifier.weight(1f),
                    shape = TacticalShapes.innerTile,
                    border = BorderStroke(1.dp, ZonePulseColors.borderStrong),
                    colors = ButtonDefaults.outlinedButtonColors(
                        contentColor = ZonePulseColors.text,
                    ),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Share,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(modifier = Modifier.size(6.dp))
                    Text(
                        text = stringResource(R.string.meta_detail_share_btn),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
internal fun MetaBuildDetailSheet(
    build: MetaBuildItem,
    modeLabel: String,
    isFavorite: Boolean = false,
    onToggleFavorite: (() -> Unit)? = null,
    onExportCopied: (() -> Unit)? = null,
    onEdit: (() -> Unit)? = null,
    onDelete: (() -> Unit)? = null,
    weaponCompatibleAttachments: List<MetaAttachmentOption> = emptyList(),
    onSaveAsCustomSetup: ((setupName: String, slots: List<CatalogRepository.CustomBuildSlotInput>) -> Unit)? = null,
    availableSetups: List<AttachedLoadoutSetup> = emptyList(),
    onAdoptSetup: ((AttachedLoadoutSetup) -> Unit)? = null,
    comments: List<CommunityComment> = emptyList(),
    onAddComment: suspend (text: String, tags: List<String>, attachedSetup: AttachedLoadoutSetup?) -> CommunityCommentSubmitResult = { _, _, _ ->
        CommunityCommentSubmitResult(shouldClearInput = true)
    },
    onToggleCommentUpvote: (commentId: String) -> Unit = {},
    isLoadingComments: Boolean = false,
    cloudSessionActive: Boolean = false,
    activeOperatorName: String? = null,
    activeOperatorAvatarId: String? = null,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val clipboard = LocalClipboard.current
    val coroutineScope = rememberCoroutineScope()
    val haptic = LocalHapticFeedback.current
    val roleLabel = stringResource(build.roleFilter.labelRes)
    val scoreText = build.scoreResult.score?.toString() ?: "—"
    val slotsText = if (build.attachments.isEmpty()) {
        stringResource(R.string.meta_build_no_slots)
    } else {
        build.attachments
            .map { slot -> localizedSlotName(slot.slotId) to slot.attachmentName }
            .joinToString("\n") { (slotName, attachmentName) -> "• $slotName: $attachmentName" }
    }
    val sharePayload = stringResource(
        R.string.meta_build_share_text,
        build.weaponName,
        build.label,
        modeLabel,
        roleLabel,
        scoreText,
        slotsText,
        build.patchId,
    )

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
                        text = stringResource(R.string.meta_build_detail_kicker),
                        style = TacticalType.kicker,
                        color = ZonePulseColors.amber,
                    )
                    Text(
                        text = "${build.weaponName} · ${build.label}",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = ZonePulseColors.text,
                    )
                    Text(
                        text = "${build.weaponClass} · $modeLabel · $roleLabel",
                        style = TacticalType.telemetry,
                        color = ZonePulseColors.muted,
                    )
                }
                Column(
                    horizontalAlignment = Alignment.End,
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    StatusPill(
                        text = when {
                            build.isUserCustom -> stringResource(R.string.meta_build_evidence_custom)
                            build.status == "STALE" -> stringResource(R.string.meta_build_status_stale)
                            else -> stringResource(R.string.meta_build_status_approved)
                        },
                        containerColor = when {
                            build.isUserCustom -> TacticalPalette.amberTint
                            build.status == "STALE" -> TacticalPalette.goldTint
                            else -> TacticalPalette.signalTint
                        },
                        borderColor = when {
                            build.isUserCustom -> TacticalPalette.amberBorder
                            build.status == "STALE" -> TacticalPalette.goldBorder
                            else -> TacticalPalette.signalBorder
                        },
                        contentColor = when {
                            build.isUserCustom -> ZonePulseColors.amber
                            build.status == "STALE" -> ZonePulseColors.gold
                            else -> ZonePulseColors.signal
                        },
                    )
                    if (onToggleFavorite != null) {
                        Surface(
                            onClick = {
                                performTacticalHaptic(haptic)
                                onToggleFavorite()
                            },
                            shape = TacticalShapes.pill,
                            color = if (isFavorite) TacticalPalette.goldTint else ZonePulseColors.raised,
                            border = BorderStroke(
                                1.dp,
                                if (isFavorite) TacticalPalette.goldBorder else ZonePulseColors.borderStrong,
                            ),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                horizontalArrangement = Arrangement.spacedBy(5.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(
                                    imageVector = if (isFavorite) Icons.Rounded.Star else Icons.Rounded.StarBorder,
                                    contentDescription = stringResource(R.string.meta_build_favorite_cd, build.label),
                                    tint = if (isFavorite) TacticalPalette.apexGold else ZonePulseColors.muted,
                                    modifier = Modifier.size(15.dp),
                                )
                                Text(
                                    text = stringResource(
                                        if (isFavorite) R.string.meta_build_favorited_btn
                                        else R.string.meta_build_favorite_btn,
                                    ),
                                    style = TacticalType.kicker.copy(fontSize = 9.5.sp),
                                    color = if (isFavorite) TacticalPalette.apexGold else ZonePulseColors.text,
                                )
                            }
                        }
                    }
                }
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
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.meta_build_score_label),
                            style = TacticalType.kicker,
                            color = ZonePulseColors.muted,
                        )
                        Text(
                            text = if (build.scoreResult.score != null) {
                                stringResource(R.string.meta_build_trust_label, build.scoreResult.trustLevel.name)
                            } else {
                                stringResource(R.string.meta_build_trust_none)
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = ZonePulseColors.muted,
                        )
                    }
                    Text(
                        text = scoreText,
                        style = TacticalType.metricEmpty,
                        color = if (build.scoreResult.score != null) ZonePulseColors.signal else ZonePulseColors.muted,
                    )
                }
            }

            // Interactive Gunsmith Blueprint (live pin inspection & 1-tap customization)
            val blueprintWeapon = remember(build, weaponCompatibleAttachments) {
                MetaWeaponItem(
                    id = build.weaponId,
                    name = build.weaponName,
                    weaponClass = build.weaponClass,
                    defaultRole = build.roleFilter,
                    latestPatchChange = null,
                    allPatchChanges = emptyList(),
                    compatibleApex = emptyList(),
                    compatibleAttachments = weaponCompatibleAttachments,
                    buildCountForMode = 1,
                    sourcePublisher = build.sourcePublisher.orEmpty(),
                    sourceUrl = build.sourceUrl.orEmpty(),
                )
            }
            val initialBuildSlotMap = remember(build.id, build.attachments) {
                build.attachments
                    .filterNot(MetaBuildAttachmentItem::isApex)
                    .associate { att ->
                        att.slotId.uppercase() to CatalogRepository.CustomBuildSlotInput(
                            slotId = att.slotId.uppercase(),
                            attachmentName = att.attachmentName,
                            existingAttachmentId = att.attachmentId.takeIf { it.isNotBlank() },
                        )
                    }
            }
            val draftBuildSlotMap = remember(build.id) {
                mutableStateMapOf<String, CatalogRepository.CustomBuildSlotInput>().apply {
                    putAll(initialBuildSlotMap)
                }
            }
            var savedCustomBuildBanner by remember(build.id) { mutableStateOf<String?>(null) }
            val buildApexBlocked = remember(build.attachments) {
                build.attachments.firstOrNull(MetaBuildAttachmentItem::isApex)?.blockedSlotIds.orEmpty()
            }
            val isBuildDraftModified = remember(draftBuildSlotMap.toMap(), initialBuildSlotMap) {
                val draftNormalized = draftBuildSlotMap.entries.associate { (k, v) ->
                    k.uppercase() to v.attachmentName.trim().lowercase()
                }
                val initialNormalized = initialBuildSlotMap.entries.associate { (k, v) ->
                    k.uppercase() to v.attachmentName.trim().lowercase()
                }
                draftNormalized != initialNormalized
            }

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = stringResource(R.string.meta_dossier_blueprint_kicker),
                    style = TacticalType.kicker.copy(fontSize = 9.5.sp),
                    color = if (build.hasApexAttachment) TacticalPalette.apexGold else BrandColors.primary,
                )
                InteractiveGunsmithBlueprint(
                    weapon = blueprintWeapon,
                    weaponClass = build.weaponClass,
                    selectedSlots = draftBuildSlotMap,
                    extraPresetAttachments = build.attachments,
                    blockedSlotIds = buildApexBlocked,
                    hasApexConversion = build.hasApexAttachment,
                    onSlotSelected = { slotId, selection ->
                        val key = slotId.uppercase()
                        if (selection == null) {
                            draftBuildSlotMap.remove(key)
                        } else {
                            draftBuildSlotMap[key] = selection
                        }
                        savedCustomBuildBanner = null
                    },
                )
                if (onSaveAsCustomSetup != null && isBuildDraftModified) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        if (draftBuildSlotMap.isNotEmpty()) {
                            val customName = "${build.label} Custom"
                            Button(
                                onClick = {
                                    performTacticalHaptic(haptic)
                                    val slotsToSave = draftBuildSlotMap.values
                                        .take(CommunityCommentCodec.MAX_SETUP_ATTACHMENTS)
                                    onSaveAsCustomSetup(customName, slotsToSave)
                                    savedCustomBuildBanner = customName
                                },
                                modifier = Modifier.weight(1f),
                                shape = TacticalShapes.innerTile,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = BrandColors.primary,
                                    contentColor = ZonePulseColors.background,
                                ),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.BookmarkAdd,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp),
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = stringResource(R.string.meta_gunsmith_save_custom_btn),
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                        OutlinedButton(
                            onClick = {
                                performTacticalHaptic(haptic)
                                draftBuildSlotMap.clear()
                                draftBuildSlotMap.putAll(initialBuildSlotMap)
                                savedCustomBuildBanner = null
                            },
                            shape = TacticalShapes.innerTile,
                            border = BorderStroke(1.dp, ZonePulseColors.borderStrong),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = ZonePulseColors.muted),
                        ) {
                            Text(
                                text = stringResource(R.string.meta_gunsmith_reset_draft_btn),
                                maxLines = 1,
                            )
                        }
                    }
                }
                if (!savedCustomBuildBanner.isNullOrBlank()) {
                    Surface(
                        shape = TacticalShapes.innerTile,
                        color = TacticalPalette.signalTint,
                        border = BorderStroke(1.dp, TacticalPalette.signalBorder),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Check,
                                contentDescription = null,
                                tint = ZonePulseColors.signal,
                                modifier = Modifier.size(15.dp),
                            )
                            Text(
                                text = stringResource(
                                    R.string.meta_gunsmith_saved_banner,
                                    savedCustomBuildBanner.orEmpty(),
                                ),
                                style = MaterialTheme.typography.bodySmall,
                                color = ZonePulseColors.signal,
                            )
                        }
                    }
                }
            }

            val measurement = build.measurement
            if (measurement != null && build.scoreResult.score != null) {
                Surface(
                    shape = TacticalShapes.innerTile,
                    color = ZonePulseColors.raised,
                    border = BorderStroke(1.dp, ZonePulseColors.border),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.meta_build_subscores_title),
                            style = TacticalType.kicker,
                            color = ZonePulseColors.amber,
                        )
                        Text(
                            text = stringResource(
                                R.string.meta_build_scenario_info,
                                measurement.scenarioId,
                                measurement.sampleCount,
                                measurement.measuredAt ?: "—",
                            ),
                            style = TacticalType.telemetry.copy(fontSize = 10.5.sp),
                            color = ZonePulseColors.muted,
                        )
                        FactorWeightRow(
                            label = stringResource(R.string.arsenal_factor_damage),
                            weightPercent = 35,
                            detail = "${measurement.damagePressure.toInt()} / 100",
                            accent = ZonePulseColors.amber,
                        )
                        FactorWeightRow(
                            label = stringResource(R.string.arsenal_factor_control),
                            weightPercent = 25,
                            detail = "${measurement.control.toInt()} / 100",
                            accent = ZonePulseColors.gold,
                        )
                        FactorWeightRow(
                            label = stringResource(R.string.arsenal_factor_handling),
                            weightPercent = 20,
                            detail = "${measurement.handling.toInt()} / 100",
                            accent = ZonePulseColors.amber,
                        )
                        FactorWeightRow(
                            label = stringResource(R.string.arsenal_factor_uptime),
                            weightPercent = 15,
                            detail = "${measurement.magazineUptime.toInt()} / 100",
                            accent = ZonePulseColors.gold,
                        )
                        FactorWeightRow(
                            label = stringResource(R.string.arsenal_factor_role),
                            weightPercent = 5,
                            detail = "${measurement.roleFit.toInt()} / 100",
                            accent = ZonePulseColors.muted,
                        )
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = stringResource(R.string.meta_build_slots_title),
                    style = TacticalType.kicker,
                    color = ZonePulseColors.amber,
                )
                if (build.attachments.isEmpty()) {
                    Text(
                        text = stringResource(R.string.meta_build_no_slots),
                        style = MaterialTheme.typography.bodySmall,
                        color = ZonePulseColors.muted,
                    )
                } else {
                    build.attachments.forEach { slot ->
                        Surface(
                            shape = TacticalShapes.innerTile,
                            color = ZonePulseColors.raised,
                            border = BorderStroke(
                                1.dp,
                                if (slot.isApex) TacticalPalette.goldBorder else ZonePulseColors.border,
                            ),
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = localizedSlotName(slot.slotId),
                                        style = TacticalType.kicker.copy(fontSize = 10.sp),
                                        color = if (slot.isApex) ZonePulseColors.gold else ZonePulseColors.muted,
                                    )
                                    Text(
                                        text = slot.attachmentName,
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        color = ZonePulseColors.text,
                                    )
                                }
                                if (slot.blockedSlotIds.isNotEmpty()) {
                                    val blockedText = slot.blockedSlotIds.map { localizedSlotName(it) }.joinToString(", ")
                                    StatusPill(
                                        text = stringResource(R.string.meta_apex_slot_blocked_badge, blockedText),
                                        containerColor = TacticalPalette.dangerTint,
                                        borderColor = TacticalPalette.dangerBorder,
                                        contentColor = ZonePulseColors.danger,
                                    )
                                }
                            }
                        }
                    }
                }
            }

            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                val url = build.sourceUrl
                if (!url.isNullOrBlank()) {
                    FilledTonalButton(
                        onClick = { openExternalUrl(context, url) },
                        shape = TacticalShapes.innerTile,
                        colors = ButtonDefaults.filledTonalButtonColors(
                            containerColor = TacticalPalette.amberTint,
                            contentColor = ZonePulseColors.amber,
                        ),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(modifier = Modifier.size(6.dp))
                        Text(
                            text = stringResource(R.string.meta_detail_open_source),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                OutlinedButton(
                    onClick = {
                        val exportText = LoadoutExportCodec.buildShareText(build)
                        coroutineScope.launch {
                            clipboard.setClipEntry(
                                ClipEntry(ClipData.newPlainText("ZonePulse Loadout ${build.label}", exportText)),
                            )
                            onExportCopied?.invoke()
                        }
                    },
                    shape = TacticalShapes.innerTile,
                    border = BorderStroke(1.dp, BrandColors.primaryBorder),
                    colors = ButtonDefaults.outlinedButtonColors(
                        contentColor = BrandColors.primary,
                    ),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.ContentCopy,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(modifier = Modifier.size(6.dp))
                    Text(
                        text = stringResource(R.string.meta_loadouts_export_code_btn),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                OutlinedButton(
                    onClick = { shareVerifiedText(context, "${build.weaponName} · ${build.label}", sharePayload) },
                    shape = TacticalShapes.innerTile,
                    border = BorderStroke(1.dp, ZonePulseColors.borderStrong),
                    colors = ButtonDefaults.outlinedButtonColors(
                        contentColor = ZonePulseColors.text,
                    ),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Share,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(modifier = Modifier.size(6.dp))
                    Text(
                        text = stringResource(R.string.meta_build_share_btn),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            if (build.isUserCustom && (onEdit != null || onDelete != null)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    if (onEdit != null) {
                        FilledTonalButton(
                            onClick = onEdit,
                            modifier = Modifier.weight(1f),
                            shape = TacticalShapes.innerTile,
                            colors = ButtonDefaults.filledTonalButtonColors(
                                containerColor = TacticalPalette.amberTint,
                                contentColor = ZonePulseColors.amber,
                            ),
                        ) {
                            Text(
                                text = stringResource(R.string.meta_build_edit_btn),
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                    }
                    if (onDelete != null) {
                        OutlinedButton(
                            onClick = onDelete,
                            modifier = Modifier.weight(1f),
                            shape = TacticalShapes.innerTile,
                            border = BorderStroke(1.dp, TacticalPalette.dangerBorder),
                            colors = ButtonDefaults.outlinedButtonColors(
                                contentColor = ZonePulseColors.danger,
                            ),
                        ) {
                            Text(
                                text = stringResource(R.string.meta_build_delete_btn),
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                    }
                }
            }

            HorizontalDivider(color = ZonePulseColors.border)

            CommunityCommentsSection(
                weaponId = build.weaponId,
                weaponName = build.weaponName,
                comments = comments,
                onAddComment = onAddComment,
                onToggleUpvote = onToggleCommentUpvote,
                isLoadingComments = isLoadingComments,
                cloudSessionActive = cloudSessionActive,
                activeOperatorName = activeOperatorName,
                activeOperatorAvatarId = activeOperatorAvatarId,
                availableSetups = availableSetups,
                onAdoptSetup = onAdoptSetup,
            )
        }
    }
}

@Composable
internal fun localizedSlotName(slotId: String): String {
    val match = GunsmithSlot.entries.firstOrNull { it.id == slotId }
    return if (match != null) {
        stringResource(match.labelRes)
    } else if (slotId.equals("APEX", ignoreCase = true)) {
        stringResource(R.string.arsenal_apex_pill)
    } else {
        slotId.lowercase().replaceFirstChar { it.uppercase() }
    }
}

@Composable
private fun TrustLayerCard(
    title: String,
    description: String,
    accentColor: androidx.compose.ui.graphics.Color,
    borderColor: androidx.compose.ui.graphics.Color,
) {
    Surface(
        shape = TacticalShapes.innerTile,
        color = ZonePulseColors.raised,
        border = BorderStroke(1.dp, borderColor),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = accentColor,
            )
            Text(
                text = description,
                style = MaterialTheme.typography.bodySmall,
                color = ZonePulseColors.muted,
                lineHeight = 18.sp,
            )
        }
    }
}

@Composable
private fun GlossaryLine(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodySmall,
        color = ZonePulseColors.text.copy(alpha = 0.9f),
        lineHeight = 18.sp,
    )
}

internal fun openExternalUrl(context: Context, url: String) {
    if (url.isBlank()) return
    runCatching {
        val intent = Intent(Intent.ACTION_VIEW, url.toUri()).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    }
}

internal fun shareVerifiedText(context: Context, title: String, body: String) {
    runCatching {
        val sendIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, title)
            putExtra(Intent.EXTRA_TEXT, body)
        }
        val chooser = Intent.createChooser(sendIntent, title).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(chooser)
    }
}
