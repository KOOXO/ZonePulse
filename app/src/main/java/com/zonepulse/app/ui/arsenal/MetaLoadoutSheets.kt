package com.zonepulse.app.ui.arsenal

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.material.icons.automirrored.rounded.CompareArrows
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.ChatBubbleOutline
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarBorder
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.ui.platform.LocalHapticFeedback
import com.zonepulse.app.ui.components.EmptyIntelState
import com.zonepulse.app.ui.components.performTacticalHaptic
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zonepulse.app.R
import com.zonepulse.app.arsenal.MetaScoreInputs
import com.zonepulse.app.arsenal.MetaScoreScenario
import com.zonepulse.app.arsenal.TrustLevel
import com.zonepulse.app.arsenal.evaluateMetaScore
import com.zonepulse.app.data.CatalogRepository
import com.zonepulse.app.data.GameMode
import com.zonepulse.app.data.OfficialCatalogSeeder
import com.zonepulse.app.ui.components.StatusPill
import com.zonepulse.app.ui.components.TacticalCard
import com.zonepulse.app.ui.theme.BrandColors
import com.zonepulse.app.ui.theme.TacticalPalette
import com.zonepulse.app.ui.theme.TacticalShapes
import com.zonepulse.app.ui.theme.TacticalType
import com.zonepulse.app.ui.theme.TrustSemanticColors
import com.zonepulse.app.ui.theme.ZonePulseColors
import java.time.LocalDate
import java.util.UUID
import kotlin.math.roundToInt
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
internal fun WeaponDossierSheet(
    weapon: MetaWeaponItem,
    buildsForWeapon: List<MetaBuildItem>,
    modeLabel: String,
    onCustomizeCopy: (MetaBuildItem) -> Unit,
    onCreateLoadoutForWeapon: (MetaWeaponItem) -> Unit,
    onOpenApexDetail: (MetaApexItem) -> Unit,
    onDismiss: () -> Unit,
    isWatched: Boolean = false,
    onToggleWatched: (() -> Unit)? = null,
    weaponPulseVotes: Map<String, Int> = emptyMap(),
    onSetWeaponPulseVote: ((Int) -> Unit)? = null,
    comments: List<CommunityComment> = emptyList(),
    onAddComment: (text: String, tags: List<String>) -> Unit = { _, _ -> },
    onToggleCommentUpvote: (commentId: String) -> Unit = {},
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val coroutineScope = rememberCoroutineScope()
    var isSharingCard by remember { mutableStateOf(false) }
    var selectedBuildIdx by remember(weapon.id, buildsForWeapon.size) { mutableIntStateOf(0) }
    val activeBuild = buildsForWeapon.getOrNull(selectedBuildIdx) ?: buildsForWeapon.firstOrNull()
    val nonApexCompatibleAttachments = remember(weapon.compatibleAttachments) {
        weapon.compatibleAttachments.filterNot(MetaAttachmentOption::isApex)
    }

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
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top,
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(
                        text = stringResource(R.string.meta_dossier_kicker),
                        style = TacticalType.kicker,
                        color = ZonePulseColors.amber,
                    )
                    Text(
                        text = weapon.name,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = ZonePulseColors.text,
                    )
                    Text(
                        text = "${weapon.weaponClass} · ${stringResource(weapon.defaultRole.labelRes)}",
                        style = TacticalType.telemetry,
                        color = ZonePulseColors.muted,
                    )
                }
                Column(
                    horizontalAlignment = Alignment.End,
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    if (onToggleWatched != null) {
                        Surface(
                            onClick = {
                                performTacticalHaptic(haptic)
                                onToggleWatched()
                            },
                            shape = TacticalShapes.pill,
                            color = if (isWatched) TacticalPalette.goldTint else ZonePulseColors.raised,
                            border = BorderStroke(
                                1.dp,
                                if (isWatched) TacticalPalette.goldBorder else ZonePulseColors.borderStrong,
                            ),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                horizontalArrangement = Arrangement.spacedBy(5.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(
                                    imageVector = if (isWatched) Icons.Rounded.Star else Icons.Rounded.StarBorder,
                                    contentDescription = stringResource(R.string.meta_watch_cd, weapon.name),
                                    tint = if (isWatched) TacticalPalette.apexGold else ZonePulseColors.muted,
                                    modifier = Modifier.size(16.dp),
                                )
                                Text(
                                    text = stringResource(
                                        if (isWatched) R.string.meta_watching_btn else R.string.meta_watch_btn,
                                    ),
                                    style = TacticalType.kicker.copy(fontSize = 10.sp),
                                    color = if (isWatched) TacticalPalette.apexGold else ZonePulseColors.text,
                                )
                            }
                        }
                    }
                    if (weapon.compatibleApex.isNotEmpty() || activeBuild?.hasApexAttachment == true) {
                        StatusPill(
                            text = stringResource(R.string.meta_apex_conversion_badge),
                            containerColor = TacticalPalette.goldTint,
                            borderColor = TacticalPalette.goldBorder,
                            contentColor = TacticalPalette.apexGold,
                            icon = Icons.Rounded.Bolt,
                        )
                    }
                }
            }

            // Prominent Gunsmith Blueprint Silhouette Header (reflects active build attachments live)
            val activeBlueprintAttachments = remember(activeBuild) {
                if (activeBuild != null) {
                    WeaponBlueprintAttachments.fromBuildAttachments(activeBuild.attachments)
                } else {
                    WeaponBlueprintAttachments()
                }
            }
            val blueprintAccent = if (weapon.compatibleApex.isNotEmpty() || activeBuild?.hasApexAttachment == true) {
                TacticalPalette.apexGold
            } else {
                BrandColors.primary
            }
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = stringResource(R.string.meta_dossier_blueprint_kicker),
                    style = TacticalType.kicker.copy(fontSize = 9.5.sp),
                    color = blueprintAccent,
                )
                WeaponClassSilhouette(
                    weaponClass = weapon.weaponClass,
                    accentColor = blueprintAccent,
                    showGrid = true,
                    showBlueprintFrame = true,
                    blueprintAttachments = activeBlueprintAttachments,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(86.dp),
                )
            }

            // Community Pulse (strictly separated from objective MetaScore)
            CommunityPulseBar(
                weaponId = weapon.id,
                weaponName = weapon.name,
                userVotes = weaponPulseVotes,
                onSetVote = onSetWeaponPulseVote,
                compact = false,
            )

            HorizontalDivider(color = ZonePulseColors.border)

            // 1. Verified Meta Loadouts & Equipped Attachments (Top Priority)
            Text(
                text = stringResource(R.string.meta_dossier_loadouts_title),
                style = TacticalType.kicker,
                color = ZonePulseColors.amber,
            )

            if (activeBuild != null) {
                if (buildsForWeapon.size > 1) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        buildsForWeapon.forEachIndexed { index, candidate ->
                            val isSelected = index == selectedBuildIdx
                            FilterChip(
                                selected = isSelected,
                                onClick = { selectedBuildIdx = index },
                                shape = TacticalShapes.innerTile,
                                label = { Text(candidate.label, maxLines = 1) },
                                colors = FilterChipDefaults.filterChipColors(
                                    containerColor = ZonePulseColors.raised,
                                    labelColor = ZonePulseColors.muted,
                                    selectedContainerColor = TacticalPalette.amberTint,
                                    selectedLabelColor = ZonePulseColors.amber,
                                ),
                                border = FilterChipDefaults.filterChipBorder(
                                    enabled = true,
                                    selected = isSelected,
                                    borderColor = ZonePulseColors.border,
                                    selectedBorderColor = TacticalPalette.amberBorder,
                                ),
                            )
                        }
                    }
                }

                val tierRes = when {
                    activeBuild.isUserCustom -> R.string.meta_build_evidence_custom
                    activeBuild.recommendationTier.equals("RECOMMENDED", ignoreCase = true) ->
                        R.string.meta_tier_recommended
                    activeBuild.recommendationTier.equals("ALTERNATIVE", ignoreCase = true) ->
                        R.string.meta_tier_alternative
                    else -> R.string.meta_build_evidence_editorial
                }
                val activeScoreText = activeBuild.scoreResult.score?.toString() ?: "—"
                val activeRoleLabel = stringResource(activeBuild.roleFilter.labelRes)
                val activeSlotsShare = if (activeBuild.attachments.isEmpty()) {
                    stringResource(R.string.meta_build_no_slots)
                } else {
                    activeBuild.attachments
                        .map { slot -> localizedSlotName(slot.slotId) to slot.attachmentName }
                        .joinToString("\n") { (slotName, attName) -> "• $slotName: $attName" }
                }
                val shareBuildBody = stringResource(
                    R.string.meta_build_share_text,
                    activeBuild.weaponName,
                    activeBuild.label,
                    modeLabel,
                    activeRoleLabel,
                    activeScoreText,
                    activeSlotsShare,
                    activeBuild.patchId,
                )

                Surface(
                    shape = TacticalShapes.innerTile,
                    color = ZonePulseColors.raised,
                    border = BorderStroke(1.dp, TacticalPalette.amberBorder),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.Top,
                        ) {
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(3.dp),
                            ) {
                                Text(
                                    text = activeBuild.label,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = ZonePulseColors.text,
                                )
                                val slotCountText = pluralStringResource(
                                    R.plurals.meta_build_slots_count,
                                    activeBuild.attachments.size,
                                    activeBuild.attachments.size,
                                )
                                Text(
                                    text = "$modeLabel · $activeRoleLabel · $slotCountText",
                                    style = TacticalType.telemetry.copy(fontSize = 10.5.sp),
                                    color = ZonePulseColors.muted,
                                )
                            }
                            Column(
                                horizontalAlignment = Alignment.End,
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                StatusPill(
                                    text = stringResource(tierRes),
                                    containerColor = if (activeBuild.isUserCustom) {
                                        TacticalPalette.amberTint
                                    } else {
                                        TacticalPalette.signalTint
                                    },
                                    borderColor = if (activeBuild.isUserCustom) {
                                        TacticalPalette.amberBorder
                                    } else {
                                        TacticalPalette.signalBorder
                                    },
                                    contentColor = if (activeBuild.isUserCustom) {
                                        ZonePulseColors.amber
                                    } else {
                                        ZonePulseColors.signal
                                    },
                                )
                                Text(
                                    text = stringResource(R.string.meta_top5_score_badge, activeScoreText),
                                    style = TacticalType.telemetry.copy(fontSize = 10.5.sp),
                                    color = if (activeBuild.scoreResult.score != null) {
                                        ZonePulseColors.signal
                                    } else {
                                        ZonePulseColors.muted
                                    },
                                )
                            }
                        }

                        if (activeBuild.focusLabel.isNotBlank() || activeBuild.rationale.isNotBlank()) {
                            Surface(
                                shape = TacticalShapes.innerTile,
                                color = ZonePulseColors.surface,
                                border = BorderStroke(1.dp, ZonePulseColors.border),
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(10.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    Text(
                                        text = activeBuild.focusLabel.ifBlank {
                                            stringResource(R.string.meta_dossier_rationale_label)
                                        },
                                        style = TacticalType.kicker.copy(fontSize = 10.sp),
                                        color = ZonePulseColors.amber,
                                    )
                                    if (activeBuild.rationale.isNotBlank()) {
                                        Text(
                                            text = activeBuild.rationale,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = ZonePulseColors.text.copy(alpha = 0.9f),
                                            lineHeight = 18.sp,
                                        )
                                    }
                                }
                            }
                        }

                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                text = stringResource(R.string.meta_build_slots_title),
                                style = TacticalType.kicker.copy(fontSize = 10.sp),
                                color = ZonePulseColors.muted,
                            )
                            if (activeBuild.attachments.isEmpty()) {
                                Text(
                                    text = stringResource(R.string.meta_build_no_slots),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = ZonePulseColors.muted,
                                )
                            } else {
                                activeBuild.attachments.forEach { slot ->
                                    Surface(
                                        shape = TacticalShapes.innerTile,
                                        color = if (slot.isApex) TacticalPalette.goldTint.copy(alpha = 0.3f) else ZonePulseColors.surface,
                                        border = BorderStroke(
                                            1.dp,
                                            if (slot.isApex) TacticalPalette.goldBorder else ZonePulseColors.border,
                                        ),
                                    ) {
                                        Column(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = 10.dp, vertical = 8.dp),
                                            verticalArrangement = Arrangement.spacedBy(6.dp),
                                        ) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically,
                                            ) {
                                                Column(
                                                    modifier = Modifier.weight(1f),
                                                    verticalArrangement = Arrangement.spacedBy(2.dp),
                                                ) {
                                                    Text(
                                                        text = if (slot.isApex) {
                                                            "⚡ ${stringResource(R.string.meta_apex_conversion_badge)}"
                                                        } else {
                                                            localizedSlotName(slot.slotId)
                                                        },
                                                        style = TacticalType.kicker.copy(fontSize = 9.5.sp),
                                                        color = if (slot.isApex) TacticalPalette.apexGold else ZonePulseColors.amber,
                                                    )
                                                    Text(
                                                        text = slot.attachmentName,
                                                        style = MaterialTheme.typography.bodyMedium,
                                                        fontWeight = FontWeight.SemiBold,
                                                        color = ZonePulseColors.text,
                                                    )
                                                    if (slot.effect.isNotBlank()) {
                                                        Text(
                                                            text = slot.effect,
                                                            style = MaterialTheme.typography.bodySmall,
                                                            color = ZonePulseColors.muted,
                                                        )
                                                    }
                                                }
                                            }
                                            if (slot.blockedSlotIds.isNotEmpty()) {
                                                FlowRow(
                                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                                    verticalArrangement = Arrangement.spacedBy(4.dp),
                                                ) {
                                                    slot.blockedSlotIds.sorted().forEach { blockedId ->
                                                        StatusPill(
                                                            text = stringResource(
                                                                R.string.meta_apex_slot_blocked_badge,
                                                                localizedSlotName(blockedId),
                                                            ),
                                                            containerColor = TacticalPalette.dangerTint,
                                                            borderColor = TacticalPalette.dangerBorder,
                                                            contentColor = ZonePulseColors.danger,
                                                            icon = Icons.Rounded.Block,
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        Button(
                            onClick = {
                                performTacticalHaptic(haptic)
                                isSharingCard = true
                                coroutineScope.launch {
                                    val spec = LoadoutShareHelper.createSpecFromBuild(activeBuild, modeLabel)
                                    LoadoutShareHelper.shareLoadoutCard(context, spec)
                                    isSharingCard = false
                                }
                            },
                            enabled = !isSharingCard,
                            modifier = Modifier.fillMaxWidth(),
                            shape = TacticalShapes.innerTile,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = BrandColors.primary,
                                contentColor = ZonePulseColors.background,
                            ),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Share,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = if (isSharingCard) stringResource(R.string.meta_share_card_rendering) else stringResource(R.string.meta_share_card_btn),
                                fontWeight = FontWeight.Bold,
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Button(
                                onClick = { onCustomizeCopy(activeBuild) },
                                modifier = Modifier.weight(1f),
                                shape = TacticalShapes.innerTile,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = TacticalPalette.amberTint,
                                    contentColor = ZonePulseColors.amber,
                                ),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.ContentCopy,
                                    contentDescription = null,
                                    modifier = Modifier.size(15.dp),
                                )
                                Spacer(modifier = Modifier.size(6.dp))
                                Text(
                                    text = stringResource(R.string.meta_dossier_copy_to_custom),
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            OutlinedButton(
                                onClick = {
                                    shareVerifiedText(
                                        context,
                                        "${activeBuild.weaponName} · ${activeBuild.label}",
                                        shareBuildBody,
                                    )
                                },
                                shape = TacticalShapes.innerTile,
                                border = BorderStroke(1.dp, ZonePulseColors.borderStrong),
                                colors = ButtonDefaults.outlinedButtonColors(
                                    contentColor = ZonePulseColors.text,
                                ),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Share,
                                    contentDescription = stringResource(R.string.meta_build_share_btn),
                                    modifier = Modifier.size(15.dp),
                                )
                            }
                        }
                    }
                }
            } else {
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
                            text = stringResource(R.string.meta_dossier_no_loadout_title),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = ZonePulseColors.gold,
                        )
                        Text(
                            text = stringResource(R.string.meta_dossier_no_loadout_desc, weapon.name, modeLabel),
                            style = MaterialTheme.typography.bodySmall,
                            color = ZonePulseColors.muted,
                            lineHeight = 18.sp,
                        )
                    }
                }
            }

            HorizontalDivider(color = ZonePulseColors.border)

            // Community Field Reports / Comments Section (always available, incl. DMZ without active build)
            CommunityCommentsSection(
                weaponId = weapon.id,
                weaponName = weapon.name,
                comments = comments,
                onAddComment = onAddComment,
                onToggleUpvote = onToggleCommentUpvote,
            )

            if (nonApexCompatibleAttachments.isNotEmpty()) {
                HorizontalDivider(color = ZonePulseColors.border)
                Text(
                    text = stringResource(R.string.meta_dossier_compatible_attachments_title),
                    style = TacticalType.kicker,
                    color = ZonePulseColors.amber,
                )
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    nonApexCompatibleAttachments.forEach { option ->
                        Surface(
                            shape = TacticalShapes.innerTile,
                            color = ZonePulseColors.raised,
                            border = BorderStroke(1.dp, ZonePulseColors.border),
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 10.dp, vertical = 8.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(2.dp),
                                ) {
                                    Text(
                                        text = localizedSlotName(option.slotId),
                                        style = TacticalType.kicker.copy(fontSize = 9.5.sp),
                                        color = ZonePulseColors.amber,
                                    )
                                    Text(
                                        text = option.name,
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        color = ZonePulseColors.text,
                                    )
                                    if (option.effect.isNotBlank()) {
                                        Text(
                                            text = option.effect,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = ZonePulseColors.muted,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            if (weapon.compatibleApex.isNotEmpty()) {
                HorizontalDivider(color = ZonePulseColors.border)
                Text(
                    text = stringResource(R.string.meta_dossier_apex_title),
                    style = TacticalType.kicker,
                    color = ZonePulseColors.gold,
                )
                weapon.compatibleApex.forEach { apex ->
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(TacticalShapes.innerTile)
                            .clickable { onOpenApexDetail(apex) },
                        shape = TacticalShapes.innerTile,
                        color = ZonePulseColors.raised,
                        border = BorderStroke(1.dp, TacticalPalette.goldBorder),
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(3.dp),
                                ) {
                                    Text(
                                        text = apex.name,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = ZonePulseColors.text,
                                    )
                                    Text(
                                        text = localizedApexEffect(apex.id, apex.effect),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = ZonePulseColors.muted,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                Icon(
                                    imageVector = Icons.Rounded.ChevronRight,
                                    contentDescription = null,
                                    tint = ZonePulseColors.gold,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                            if (apex.blockedSlotIds.isNotEmpty()) {
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    apex.blockedSlotIds.sorted().forEach { blockedId ->
                                        StatusPill(
                                            text = stringResource(
                                                R.string.meta_apex_slot_blocked_badge,
                                                localizedSlotName(blockedId),
                                            ),
                                            containerColor = TacticalPalette.dangerTint,
                                            borderColor = TacticalPalette.dangerBorder,
                                            contentColor = ZonePulseColors.danger,
                                            icon = Icons.Rounded.Block,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            HorizontalDivider(color = ZonePulseColors.border)

            Text(
                text = stringResource(R.string.meta_dossier_patches_title),
                style = TacticalType.kicker,
                color = ZonePulseColors.gold,
            )

            if (weapon.allPatchChanges.isEmpty()) {
                Surface(
                    shape = TacticalShapes.innerTile,
                    color = ZonePulseColors.raised,
                    border = BorderStroke(1.dp, ZonePulseColors.border),
                ) {
                    Text(
                        text = stringResource(R.string.meta_dossier_no_patches),
                        style = MaterialTheme.typography.bodySmall,
                        color = ZonePulseColors.muted,
                        lineHeight = 18.sp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                    )
                }
            } else {
                weapon.allPatchChanges.forEach { change ->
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
                                    text = "${change.patchLabel} · ${change.publishedAt}",
                                    style = TacticalType.telemetry.copy(fontSize = 10.5.sp),
                                    color = ZonePulseColors.amber,
                                )
                                PatchTypeBadge(changeType = change.changeType)
                            }
                            Text(
                                text = localizedPatchSummary(change.id, change.summary),
                                style = MaterialTheme.typography.bodySmall,
                                color = ZonePulseColors.text.copy(alpha = 0.92f),
                                lineHeight = 18.sp,
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(4.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Button(
                    onClick = { onCreateLoadoutForWeapon(weapon) },
                    modifier = Modifier.weight(1f),
                    shape = TacticalShapes.innerTile,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = ZonePulseColors.amber,
                        contentColor = ZonePulseColors.background,
                    ),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(modifier = Modifier.size(6.dp))
                    Text(
                        text = stringResource(R.string.meta_dossier_build_for_weapon_btn, weapon.name),
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                if (weapon.sourceUrl.isNotBlank()) {
                    OutlinedButton(
                        onClick = { openExternalUrl(context, weapon.sourceUrl) },
                        shape = TacticalShapes.innerTile,
                        border = BorderStroke(1.dp, ZonePulseColors.borderStrong),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = ZonePulseColors.text),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                            contentDescription = stringResource(R.string.meta_detail_open_source),
                            modifier = Modifier.size(16.dp),
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
internal fun CustomLoadoutEditorSheet(
    weapons: List<MetaWeaponItem>,
    initialWeaponId: String?,
    initialMode: GameMode,
    initialRole: MetaRoleFilter,
    editingBuild: MetaBuildItem?,
    templateBuild: MetaBuildItem? = null,
    isSaving: Boolean,
    errorMessage: String? = null,
    onSave: (
        buildId: String,
        weaponId: String,
        modeId: String,
        roleId: String,
        label: String,
        slots: List<CatalogRepository.CustomBuildSlotInput>,
        measurement: CatalogRepository.CustomBuildMeasurementInput?,
    ) -> Unit,
    onDismiss: () -> Unit,
) {
    val seedBuild = editingBuild ?: templateBuild
    val defaultWeapon = remember(weapons, seedBuild, initialWeaponId) {
        val targetId = seedBuild?.weaponId ?: initialWeaponId
        weapons.firstOrNull { it.id == targetId } ?: weapons.firstOrNull()
    }
    var selectedWeaponId by remember(defaultWeapon?.id) {
        mutableStateOf(defaultWeapon?.id.orEmpty())
    }
    val selectedWeapon = remember(weapons, selectedWeaponId) {
        weapons.firstOrNull { it.id == selectedWeaponId } ?: weapons.firstOrNull()
    }

    var selectedMode by remember(seedBuild, initialMode) {
        mutableStateOf(
            when (seedBuild?.modeId) {
                "BATTLE_ROYALE" -> GameMode.BattleRoyale
                "RESURGENCE" -> GameMode.Resurgence
                "DMZ" -> GameMode.Dmz
                else -> initialMode
            },
        )
    }

    var selectedRole by remember(seedBuild, initialRole, defaultWeapon?.defaultRole) {
        mutableStateOf(
            seedBuild?.roleFilter
                ?: initialRole.takeIf { it != MetaRoleFilter.ALL }
                ?: defaultWeapon?.defaultRole
                ?: MetaRoleFilter.LONG_RANGE,
        )
    }

    var labelText by remember(editingBuild, templateBuild) {
        mutableStateOf(
            when {
                editingBuild != null -> editingBuild.label
                templateBuild != null -> "${templateBuild.label} Custom"
                else -> ""
            },
        )
    }

    var selectedApexId by remember(seedBuild) {
        mutableStateOf(
            seedBuild?.attachments?.firstOrNull(MetaBuildAttachmentItem::isApex)?.attachmentId,
        )
    }

    val slotValues = remember(seedBuild) {
        mutableStateMapOf<String, String>().apply {
            GunsmithSlot.entries.forEach { slot ->
                val existing = seedBuild?.attachments
                    ?.firstOrNull { !it.isApex && it.slotId.equals(slot.id, ignoreCase = true) }
                    ?.attachmentName
                    .orEmpty()
                put(slot.id, existing)
            }
        }
    }

    val existingMeasurement = editingBuild?.measurement
    var includeMeasurement by remember(editingBuild) {
        mutableStateOf(existingMeasurement != null)
    }
    var armorProfile by remember(editingBuild) {
        mutableStateOf(existingMeasurement?.scenarioId ?: "3-plates-warzone")
    }
    var trustLevel by remember(editingBuild) {
        mutableStateOf(
            existingMeasurement?.confidence?.takeIf { it != TrustLevel.NONE } ?: TrustLevel.B,
        )
    }
    var sampleCount by remember(editingBuild) {
        mutableFloatStateOf((existingMeasurement?.sampleCount ?: 3).toFloat())
    }
    var damagePressure by remember(editingBuild) {
        mutableFloatStateOf((existingMeasurement?.damagePressure ?: 75.0).toFloat())
    }
    var control by remember(editingBuild) {
        mutableFloatStateOf((existingMeasurement?.control ?: 75.0).toFloat())
    }
    var handling by remember(editingBuild) {
        mutableFloatStateOf((existingMeasurement?.handling ?: 75.0).toFloat())
    }
    var magazineUptime by remember(editingBuild) {
        mutableFloatStateOf((existingMeasurement?.magazineUptime ?: 75.0).toFloat())
    }
    var roleFit by remember(editingBuild) {
        mutableFloatStateOf((existingMeasurement?.roleFit ?: 80.0).toFloat())
    }

    val selectedApex = remember(selectedWeapon, selectedApexId) {
        selectedWeapon?.compatibleApex?.firstOrNull { it.id == selectedApexId }
    }
    val blockedSlots = selectedApex?.blockedSlotIds ?: emptySet()

    val previewScoreResult = remember(
        includeMeasurement,
        selectedMode,
        armorProfile,
        trustLevel,
        damagePressure,
        control,
        handling,
        magazineUptime,
        roleFit,
    ) {
        if (!includeMeasurement) {
            evaluateMetaScore(
                inputs = MetaScoreInputs(null, null, null, null, null),
                trustLevel = TrustLevel.NONE,
                scenario = null,
            )
        } else {
            evaluateMetaScore(
                inputs = MetaScoreInputs(
                    damagePressure = damagePressure.roundToInt().toDouble(),
                    control = control.roundToInt().toDouble(),
                    handling = handling.roundToInt().toDouble(),
                    magazineUptime = magazineUptime.roundToInt().toDouble(),
                    roleFit = roleFit.roundToInt().toDouble(),
                ),
                trustLevel = trustLevel,
                scenario = MetaScoreScenario(
                    modeId = modeStorageId(selectedMode),
                    patchVersion = OfficialCatalogSeeder.CURRENT_PATCH_ID,
                    armorProfile = armorProfile,
                    testProtocol = "user-firing-range",
                ),
            )
        }
    }

    val textFieldColors = OutlinedTextFieldDefaults.colors(
        focusedBorderColor = ZonePulseColors.amber,
        unfocusedBorderColor = ZonePulseColors.borderStrong,
        disabledBorderColor = TacticalPalette.dangerBorder,
        focusedTextColor = ZonePulseColors.text,
        unfocusedTextColor = ZonePulseColors.text,
        disabledTextColor = ZonePulseColors.dim,
        focusedLabelColor = ZonePulseColors.amber,
        unfocusedLabelColor = ZonePulseColors.muted,
        disabledLabelColor = ZonePulseColors.danger,
        cursorColor = ZonePulseColors.amber,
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
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = stringResource(
                        if (editingBuild != null) R.string.meta_editor_kicker_edit
                        else R.string.meta_editor_kicker_new,
                    ),
                    style = TacticalType.kicker,
                    color = ZonePulseColors.amber,
                )
                Text(
                    text = selectedWeapon?.name ?: stringResource(R.string.meta_header_title),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = ZonePulseColors.text,
                )
            }

            // Weapon chips
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = stringResource(R.string.meta_editor_weapon_label),
                    style = TacticalType.kicker,
                    color = ZonePulseColors.muted,
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    weapons.forEach { weapon ->
                        val isSelected = weapon.id == selectedWeapon?.id
                        FilterChip(
                            selected = isSelected,
                            onClick = {
                                selectedWeaponId = weapon.id
                                if (editingBuild == null) {
                                    selectedRole = weapon.defaultRole
                                }
                                if (weapon.compatibleApex.none { it.id == selectedApexId }) {
                                    selectedApexId = null
                                }
                            },
                            shape = TacticalShapes.innerTile,
                            label = {
                                Text(
                                    text = "${weapon.name} (${weapon.weaponClass})",
                                    maxLines = 1,
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                containerColor = ZonePulseColors.raised,
                                labelColor = ZonePulseColors.muted,
                                selectedContainerColor = TacticalPalette.amberTint,
                                selectedLabelColor = ZonePulseColors.amber,
                            ),
                            border = FilterChipDefaults.filterChipBorder(
                                enabled = true,
                                selected = isSelected,
                                borderColor = ZonePulseColors.border,
                                selectedBorderColor = TacticalPalette.amberBorder,
                            ),
                        )
                    }
                }
            }

            // Mode selector
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = stringResource(R.string.meta_editor_mode_label),
                    style = TacticalType.kicker,
                    color = ZonePulseColors.muted,
                )
                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    GameMode.entries.forEachIndexed { index, mode ->
                        val selected = mode == selectedMode
                        SegmentedButton(
                            selected = selected,
                            onClick = { selectedMode = mode },
                            shape = SegmentedButtonDefaults.itemShape(
                                index = index,
                                count = GameMode.entries.size,
                                baseShape = TacticalShapes.innerTile,
                            ),
                            colors = SegmentedButtonDefaults.colors(
                                activeContainerColor = TacticalPalette.amberTint,
                                activeContentColor = ZonePulseColors.amber,
                                activeBorderColor = TacticalPalette.amberBorder,
                                inactiveContainerColor = ZonePulseColors.raised,
                                inactiveContentColor = ZonePulseColors.muted,
                                inactiveBorderColor = ZonePulseColors.border,
                            ),
                            icon = {},
                        ) {
                            Text(
                                text = mode.label,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }

            // Role selector
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = stringResource(R.string.meta_editor_role_label),
                    style = TacticalType.kicker,
                    color = ZonePulseColors.muted,
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    listOf(
                        MetaRoleFilter.CLOSE,
                        MetaRoleFilter.LONG_RANGE,
                        MetaRoleFilter.SNIPER_SUPPORT,
                    ).forEach { role ->
                        val selected = role == selectedRole
                        FilterChip(
                            selected = selected,
                            onClick = { selectedRole = role },
                            shape = TacticalShapes.innerTile,
                            label = { Text(text = stringResource(role.labelRes)) },
                            colors = FilterChipDefaults.filterChipColors(
                                containerColor = ZonePulseColors.raised,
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

            // Loadout label
            OutlinedTextField(
                value = labelText,
                onValueChange = { labelText = it },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                shape = TacticalShapes.innerTile,
                label = { Text(stringResource(R.string.meta_editor_name_label)) },
                placeholder = { Text(stringResource(R.string.meta_editor_name_placeholder)) },
                colors = textFieldColors,
            )

            // Optional compatible Apex conversion
            val compatibleApex = selectedWeapon?.compatibleApex.orEmpty()
            if (compatibleApex.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = stringResource(R.string.meta_editor_apex_label),
                        style = TacticalType.kicker,
                        color = ZonePulseColors.gold,
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        compatibleApex.forEach { apex ->
                            val selected = selectedApexId == apex.id
                            FilterChip(
                                selected = selected,
                                onClick = {
                                    selectedApexId = if (selected) null else apex.id
                                },
                                shape = TacticalShapes.innerTile,
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Rounded.Bolt,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp),
                                    )
                                },
                                label = { Text(apex.name) },
                                colors = FilterChipDefaults.filterChipColors(
                                    containerColor = ZonePulseColors.raised,
                                    labelColor = ZonePulseColors.muted,
                                    selectedContainerColor = TacticalPalette.goldTint,
                                    selectedLabelColor = ZonePulseColors.gold,
                                    selectedLeadingIconColor = ZonePulseColors.gold,
                                ),
                                border = FilterChipDefaults.filterChipBorder(
                                    enabled = true,
                                    selected = selected,
                                    borderColor = ZonePulseColors.border,
                                    selectedBorderColor = TacticalPalette.goldBorder,
                                ),
                            )
                        }
                    }
                }
            }

            // Gunsmith slots
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = stringResource(R.string.meta_editor_slots_label),
                    style = TacticalType.kicker,
                    color = ZonePulseColors.amber,
                )
                GunsmithSlot.entries.forEach { slot ->
                    val isBlocked = slot.id in blockedSlots
                    val quickPicks = remember(selectedWeapon, slot.id) {
                        selectedWeapon?.compatibleAttachments
                            ?.filter { !it.isApex && it.slotId.equals(slot.id, ignoreCase = true) }
                            .orEmpty()
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        OutlinedTextField(
                            value = if (isBlocked) "" else slotValues[slot.id].orEmpty(),
                            onValueChange = { if (!isBlocked) slotValues[slot.id] = it },
                            enabled = !isBlocked,
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true,
                            shape = TacticalShapes.innerTile,
                            label = { Text(stringResource(slot.labelRes)) },
                            placeholder = {
                                Text(
                                    text = if (isBlocked) {
                                        stringResource(
                                            R.string.meta_editor_slot_blocked_hint,
                                            selectedApex?.name.orEmpty(),
                                        )
                                    } else {
                                        stringResource(R.string.meta_editor_slot_hint)
                                    },
                                )
                            },
                            leadingIcon = if (isBlocked) {
                                {
                                    Icon(
                                        imageVector = Icons.Rounded.Block,
                                        contentDescription = null,
                                        tint = ZonePulseColors.danger,
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                            } else {
                                null
                            },
                            colors = textFieldColors,
                        )
                        if (!isBlocked && quickPicks.isNotEmpty()) {
                            Text(
                                text = stringResource(R.string.meta_editor_quick_pick_hint),
                                style = TacticalType.telemetry.copy(fontSize = 10.sp),
                                color = ZonePulseColors.muted,
                            )
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                quickPicks.forEach { option ->
                                    val current = slotValues[slot.id].orEmpty().trim()
                                    val isPicked = current.equals(option.name, ignoreCase = true)
                                    FilterChip(
                                        selected = isPicked,
                                        onClick = {
                                            slotValues[slot.id] = if (isPicked) "" else option.name
                                        },
                                        shape = TacticalShapes.innerTile,
                                        label = {
                                            Text(
                                                text = option.name,
                                                maxLines = 1,
                                            )
                                        },
                                        colors = FilterChipDefaults.filterChipColors(
                                            containerColor = ZonePulseColors.raised,
                                            labelColor = ZonePulseColors.muted,
                                            selectedContainerColor = TacticalPalette.signalTint,
                                            selectedLabelColor = ZonePulseColors.signal,
                                        ),
                                        border = FilterChipDefaults.filterChipBorder(
                                            enabled = true,
                                            selected = isPicked,
                                            borderColor = ZonePulseColors.border,
                                            selectedBorderColor = TacticalPalette.signalBorder,
                                        ),
                                    )
                                }
                            }
                        }
                    }
                }
            }

            HorizontalDivider(color = ZonePulseColors.border)

            // Optional Firing-Range Score Inputs
            Surface(
                shape = TacticalShapes.innerTile,
                color = ZonePulseColors.raised,
                border = BorderStroke(1.dp, ZonePulseColors.border),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(R.string.meta_editor_score_toggle),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = ZonePulseColors.text,
                            )
                            Text(
                                text = stringResource(R.string.meta_editor_score_toggle_hint),
                                style = MaterialTheme.typography.bodySmall,
                                color = ZonePulseColors.muted,
                            )
                        }
                        Switch(
                            checked = includeMeasurement,
                            onCheckedChange = { includeMeasurement = it },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = ZonePulseColors.background,
                                checkedTrackColor = ZonePulseColors.amber,
                                uncheckedThumbColor = ZonePulseColors.muted,
                                uncheckedTrackColor = ZonePulseColors.surface,
                            ),
                        )
                    }

                    if (includeMeasurement) {
                        Text(
                            text = stringResource(R.string.meta_editor_scenario_label),
                            style = TacticalType.kicker,
                            color = ZonePulseColors.muted,
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf(
                                "3-plates-warzone" to R.string.meta_editor_scenario_3plates,
                                "2-plates" to R.string.meta_editor_scenario_2plates,
                            ).forEach { (id, labelRes) ->
                                val selected = armorProfile == id
                                FilterChip(
                                    selected = selected,
                                    onClick = { armorProfile = id },
                                    shape = TacticalShapes.innerTile,
                                    label = { Text(stringResource(labelRes)) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        containerColor = ZonePulseColors.surface,
                                        labelColor = ZonePulseColors.muted,
                                        selectedContainerColor = TacticalPalette.amberTint,
                                        selectedLabelColor = ZonePulseColors.amber,
                                    ),
                                )
                            }
                        }

                        Text(
                            text = stringResource(R.string.meta_editor_trust_label),
                            style = TacticalType.kicker,
                            color = ZonePulseColors.muted,
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf(TrustLevel.A, TrustLevel.B, TrustLevel.C).forEach { level ->
                                val selected = trustLevel == level
                                FilterChip(
                                    selected = selected,
                                    onClick = { trustLevel = level },
                                    shape = TacticalShapes.innerTile,
                                    label = { Text(level.name) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        containerColor = ZonePulseColors.surface,
                                        labelColor = ZonePulseColors.muted,
                                        selectedContainerColor = TacticalPalette.signalTint,
                                        selectedLabelColor = ZonePulseColors.signal,
                                    ),
                                )
                            }
                        }

                        EditorSliderRow(
                            label = stringResource(R.string.meta_editor_samples_label, sampleCount.roundToInt()),
                            value = sampleCount,
                            range = 1f..10f,
                            steps = 8,
                            onValueChange = { sampleCount = it },
                        )
                        EditorSliderRow(
                            label = stringResource(
                                R.string.meta_editor_factor_value,
                                stringResource(R.string.arsenal_factor_damage),
                                damagePressure.roundToInt(),
                            ),
                            value = damagePressure,
                            range = 0f..100f,
                            steps = 19,
                            onValueChange = { damagePressure = it },
                        )
                        EditorSliderRow(
                            label = stringResource(
                                R.string.meta_editor_factor_value,
                                stringResource(R.string.arsenal_factor_control),
                                control.roundToInt(),
                            ),
                            value = control,
                            range = 0f..100f,
                            steps = 19,
                            onValueChange = { control = it },
                        )
                        EditorSliderRow(
                            label = stringResource(
                                R.string.meta_editor_factor_value,
                                stringResource(R.string.arsenal_factor_handling),
                                handling.roundToInt(),
                            ),
                            value = handling,
                            range = 0f..100f,
                            steps = 19,
                            onValueChange = { handling = it },
                        )
                        EditorSliderRow(
                            label = stringResource(
                                R.string.meta_editor_factor_value,
                                stringResource(R.string.arsenal_factor_uptime),
                                magazineUptime.roundToInt(),
                            ),
                            value = magazineUptime,
                            range = 0f..100f,
                            steps = 19,
                            onValueChange = { magazineUptime = it },
                        )
                        EditorSliderRow(
                            label = stringResource(
                                R.string.meta_editor_factor_value,
                                stringResource(R.string.arsenal_factor_role),
                                roleFit.roundToInt(),
                            ),
                            value = roleFit,
                            range = 0f..100f,
                            steps = 19,
                            onValueChange = { roleFit = it },
                        )

                        Text(
                            text = stringResource(
                                R.string.meta_editor_preview_score,
                                previewScoreResult.score?.toString() ?: "—",
                            ),
                            style = TacticalType.telemetry,
                            color = ZonePulseColors.signal,
                        )
                    }
                }
            }

            if (!errorMessage.isNullOrBlank()) {
                Surface(
                    shape = TacticalShapes.innerTile,
                    color = TacticalPalette.dangerTint,
                    border = BorderStroke(1.dp, TacticalPalette.dangerBorder),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = errorMessage,
                        style = MaterialTheme.typography.bodySmall,
                        color = TrustSemanticColors.revokedRed,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                OutlinedButton(
                    onClick = onDismiss,
                    modifier = Modifier.weight(1f),
                    shape = TacticalShapes.innerTile,
                    border = BorderStroke(1.dp, ZonePulseColors.borderStrong),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = ZonePulseColors.text),
                ) {
                    Text(stringResource(R.string.meta_editor_cancel_btn))
                }
                Button(
                    onClick = {
                        val weapon = selectedWeapon ?: return@Button
                        val buildId = editingBuild?.id ?: "custom-${UUID.randomUUID()}"
                        val chosenSlots = buildList {
                            if (selectedApex != null) {
                                add(
                                    CatalogRepository.CustomBuildSlotInput(
                                        slotId = "APEX",
                                        attachmentName = selectedApex.name,
                                        existingAttachmentId = selectedApex.id,
                                    ),
                                )
                            }
                            GunsmithSlot.entries.forEach { slot ->
                                if (slot.id !in blockedSlots) {
                                    val name = slotValues[slot.id].orEmpty().trim()
                                    if (name.isNotEmpty()) {
                                        val matchedCatalogId = weapon.compatibleAttachments
                                            .firstOrNull {
                                                !it.isApex &&
                                                    it.slotId.equals(slot.id, ignoreCase = true) &&
                                                    it.name.equals(name, ignoreCase = true)
                                            }
                                            ?.id
                                        add(
                                            CatalogRepository.CustomBuildSlotInput(
                                                slotId = slot.id,
                                                attachmentName = name,
                                                existingAttachmentId = matchedCatalogId,
                                            ),
                                        )
                                    }
                                }
                            }
                        }
                        val today = LocalDate.now().toString()
                        val measurementInput = if (includeMeasurement) {
                            CatalogRepository.CustomBuildMeasurementInput(
                                scenarioId = armorProfile,
                                damagePressure = damagePressure.roundToInt().toDouble(),
                                control = control.roundToInt().toDouble(),
                                handling = handling.roundToInt().toDouble(),
                                magazineUptime = magazineUptime.roundToInt().toDouble(),
                                roleFit = roleFit.roundToInt().toDouble(),
                                confidence = trustLevel.name,
                                sampleCount = sampleCount.roundToInt().coerceAtLeast(1),
                                measuredAt = today,
                            )
                        } else {
                            null
                        }
                        onSave(
                            buildId,
                            weapon.id,
                            modeStorageId(selectedMode),
                            roleStorageId(selectedRole),
                            labelText.trim(),
                            chosenSlots,
                            measurementInput,
                        )
                    },
                    enabled = labelText.trim().isNotEmpty() && selectedWeapon != null && !isSaving,
                    modifier = Modifier.weight(1f),
                    shape = TacticalShapes.innerTile,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = ZonePulseColors.amber,
                        contentColor = ZonePulseColors.background,
                    ),
                ) {
                    Text(
                        text = stringResource(R.string.meta_editor_save_btn),
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
        }
    }
}

@Composable
private fun EditorSliderRow(
    label: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    steps: Int,
    onValueChange: (Float) -> Unit,
) {
    Column {
        Text(
            text = label,
            style = TacticalType.telemetry.copy(fontSize = 11.sp),
            color = ZonePulseColors.text,
        )
        Slider(
            value = value,
            onValueChange = onValueChange,
            valueRange = range,
            steps = steps,
            colors = SliderDefaults.colors(
                thumbColor = ZonePulseColors.amber,
                activeTrackColor = ZonePulseColors.amber,
                inactiveTrackColor = ZonePulseColors.borderStrong,
            ),
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun MetaBuildCompareSheet(
    buildA: MetaBuildItem,
    buildB: MetaBuildItem,
    onClearCompare: () -> Unit,
    onDismiss: () -> Unit,
) {
    val scenarioMismatch = buildA.modeId != buildB.modeId ||
        buildA.patchId != buildB.patchId ||
        buildA.scoreResult.trustLevel != buildB.scoreResult.trustLevel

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
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.meta_compare_kicker),
                        style = TacticalType.kicker,
                        color = ZonePulseColors.amber,
                    )
                    Text(
                        text = stringResource(R.string.meta_compare_title),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = ZonePulseColors.text,
                    )
                }
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.CompareArrows,
                    contentDescription = null,
                    tint = ZonePulseColors.amber,
                    modifier = Modifier.size(24.dp),
                )
            }

            if (scenarioMismatch) {
                Surface(
                    shape = TacticalShapes.innerTile,
                    color = TacticalPalette.goldTint,
                    border = BorderStroke(1.dp, TacticalPalette.goldBorder),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(10.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Warning,
                            contentDescription = null,
                            tint = ZonePulseColors.gold,
                            modifier = Modifier.size(18.dp),
                        )
                        Text(
                            text = stringResource(R.string.meta_compare_mismatch_warning),
                            style = MaterialTheme.typography.bodySmall,
                            color = ZonePulseColors.gold,
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                CompareHeaderCard(build = buildA, modifier = Modifier.weight(1f))
                CompareHeaderCard(build = buildB, modifier = Modifier.weight(1f))
            }

            CompareMetricRow(
                label = stringResource(R.string.meta_compare_score_row),
                left = buildA.scoreResult.score?.toString() ?: "—",
                right = buildB.scoreResult.score?.toString() ?: "—",
            )
            CompareMetricRow(
                label = stringResource(R.string.meta_compare_trust_row),
                left = buildA.scoreResult.trustLevel.name,
                right = buildB.scoreResult.trustLevel.name,
            )
            CompareMetricRow(
                label = stringResource(R.string.meta_compare_mode_row),
                left = "${buildA.modeId} · ${stringResource(buildA.roleFilter.labelRes)}",
                right = "${buildB.modeId} · ${stringResource(buildB.roleFilter.labelRes)}",
            )

            if (buildA.measurement != null || buildB.measurement != null) {
                HorizontalDivider(color = ZonePulseColors.border)
                Text(
                    text = stringResource(R.string.meta_build_subscores_title),
                    style = TacticalType.kicker,
                    color = ZonePulseColors.amber,
                )
                CompareMetricRow(
                    label = stringResource(R.string.arsenal_factor_damage),
                    left = buildA.measurement?.damagePressure?.roundToInt()?.toString() ?: "—",
                    right = buildB.measurement?.damagePressure?.roundToInt()?.toString() ?: "—",
                )
                CompareMetricRow(
                    label = stringResource(R.string.arsenal_factor_control),
                    left = buildA.measurement?.control?.roundToInt()?.toString() ?: "—",
                    right = buildB.measurement?.control?.roundToInt()?.toString() ?: "—",
                )
                CompareMetricRow(
                    label = stringResource(R.string.arsenal_factor_handling),
                    left = buildA.measurement?.handling?.roundToInt()?.toString() ?: "—",
                    right = buildB.measurement?.handling?.roundToInt()?.toString() ?: "—",
                )
                CompareMetricRow(
                    label = stringResource(R.string.arsenal_factor_uptime),
                    left = buildA.measurement?.magazineUptime?.roundToInt()?.toString() ?: "—",
                    right = buildB.measurement?.magazineUptime?.roundToInt()?.toString() ?: "—",
                )
                CompareMetricRow(
                    label = stringResource(R.string.arsenal_factor_role),
                    left = buildA.measurement?.roleFit?.roundToInt()?.toString() ?: "—",
                    right = buildB.measurement?.roleFit?.roundToInt()?.toString() ?: "—",
                )
            }

            HorizontalDivider(color = ZonePulseColors.border)
            Text(
                text = stringResource(R.string.meta_build_slots_title),
                style = TacticalType.kicker,
                color = ZonePulseColors.amber,
            )

            val apexA = buildA.attachments.firstOrNull(MetaBuildAttachmentItem::isApex)?.attachmentName ?: "—"
            val apexB = buildB.attachments.firstOrNull(MetaBuildAttachmentItem::isApex)?.attachmentName ?: "—"
            if (apexA != "—" || apexB != "—") {
                CompareMetricRow(
                    label = stringResource(R.string.arsenal_apex_pill),
                    left = apexA,
                    right = apexB,
                )
            }
            GunsmithSlot.entries.forEach { slot ->
                val left = buildA.attachments.firstOrNull { it.slotId.equals(slot.id, ignoreCase = true) }?.attachmentName ?: "—"
                val right = buildB.attachments.firstOrNull { it.slotId.equals(slot.id, ignoreCase = true) }?.attachmentName ?: "—"
                if (left != "—" || right != "—") {
                    CompareMetricRow(
                        label = stringResource(slot.labelRes),
                        left = left,
                        right = right,
                    )
                }
            }

            TextButton(
                onClick = {
                    onClearCompare()
                    onDismiss()
                },
                modifier = Modifier.align(Alignment.End),
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
            ) {
                Text(
                    text = stringResource(R.string.meta_compare_clear_btn),
                    color = ZonePulseColors.amber,
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ImportLoadoutSheet(
    onImportLoadout: (ZonePulseLoadoutExport) -> Unit,
    onDismiss: () -> Unit,
    isImporting: Boolean = false,
    errorMessage: String? = null,
) {
    val clipboardManager = androidx.compose.ui.platform.LocalClipboardManager.current
    var inputText by remember { mutableStateOf("") }
    val parsedExport = remember(inputText) { LoadoutExportCodec.parseLoadoutJson(inputText) }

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
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.meta_import_kicker),
                        style = TacticalType.kicker,
                        color = BrandColors.primary,
                    )
                    Text(
                        text = stringResource(R.string.meta_import_title),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = ZonePulseColors.text,
                    )
                }
                OutlinedButton(
                    onClick = {
                        val clipText = clipboardManager.getText()?.text.orEmpty()
                        if (clipText.isNotBlank()) {
                            inputText = clipText
                        }
                    },
                    shape = TacticalShapes.pill,
                    border = BorderStroke(1.dp, BrandColors.primaryBorder),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.ContentCopy,
                        contentDescription = null,
                        tint = BrandColors.primary,
                        modifier = Modifier.size(14.dp),
                    )
                    Spacer(modifier = Modifier.size(4.dp))
                    Text(
                        text = stringResource(R.string.meta_import_paste_btn),
                        style = TacticalType.kicker.copy(fontSize = 10.sp),
                        color = BrandColors.primary,
                    )
                }
            }

            OutlinedTextField(
                value = inputText,
                onValueChange = { inputText = it },
                placeholder = { Text(stringResource(R.string.meta_import_hint), fontSize = 12.sp, color = ZonePulseColors.muted) },
                minLines = 4,
                maxLines = 8,
                shape = TacticalShapes.innerTile,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = ZonePulseColors.raised,
                    unfocusedContainerColor = ZonePulseColors.raised,
                    focusedBorderColor = BrandColors.primaryBorder,
                    unfocusedBorderColor = ZonePulseColors.border,
                    focusedTextColor = ZonePulseColors.text,
                    unfocusedTextColor = ZonePulseColors.text,
                ),
                modifier = Modifier.fillMaxWidth(),
            )

            if (inputText.isNotBlank() && parsedExport == null) {
                Text(
                    text = stringResource(R.string.meta_import_invalid),
                    style = MaterialTheme.typography.bodySmall,
                    color = TrustSemanticColors.revokedRed,
                )
            }

            if (parsedExport != null) {
                Surface(
                    shape = TacticalShapes.innerTile,
                    color = ZonePulseColors.raised,
                    border = BorderStroke(1.dp, BrandColors.primaryBorder),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            text = "Vorschau: ${parsedExport.weaponName} — ${parsedExport.label}",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = ZonePulseColors.text,
                        )
                        Text(
                            text = "Modus: ${parsedExport.modeId} • Aufsätze: ${parsedExport.slots.size}",
                            style = TacticalType.telemetry.copy(fontSize = 11.sp),
                            color = BrandColors.primary,
                        )
                        parsedExport.slots.forEach { slot ->
                            Text(
                                text = "• ${slot.slotId}: ${slot.attachmentName}",
                                style = MaterialTheme.typography.bodySmall,
                                color = ZonePulseColors.muted,
                            )
                        }
                    }
                }

                if (!errorMessage.isNullOrBlank()) {
                    Surface(
                        shape = TacticalShapes.innerTile,
                        color = TacticalPalette.dangerTint,
                        border = BorderStroke(1.dp, TacticalPalette.dangerBorder),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = errorMessage,
                            style = MaterialTheme.typography.bodySmall,
                            color = TrustSemanticColors.revokedRed,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        )
                    }
                }

                Button(
                    onClick = { onImportLoadout(parsedExport) },
                    enabled = !isImporting,
                    shape = TacticalShapes.pill,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = BrandColors.primary,
                        contentColor = ZonePulseColors.background,
                    ),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = stringResource(R.string.meta_import_save_btn),
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
        }
    }
}

@Composable
private fun CompareHeaderCard(
    build: MetaBuildItem,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier,
        shape = TacticalShapes.innerTile,
        color = ZonePulseColors.raised,
        border = BorderStroke(1.dp, TacticalPalette.amberBorder),
    ) {
        Column(
            modifier = Modifier.padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = build.weaponName,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = ZonePulseColors.text,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = build.label,
                style = MaterialTheme.typography.bodySmall,
                color = ZonePulseColors.amber,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun CompareMetricRow(
    label: String,
    left: String,
    right: String,
) {
    Surface(
        shape = TacticalShapes.innerTile,
        color = ZonePulseColors.raised,
        border = BorderStroke(1.dp, ZonePulseColors.border),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                text = label,
                style = TacticalType.kicker.copy(fontSize = 10.sp),
                color = ZonePulseColors.muted,
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = left,
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.SemiBold,
                    color = ZonePulseColors.text,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    text = right,
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.SemiBold,
                    color = ZonePulseColors.text,
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun MetaFilterSheet(
    trendFilter: WeaponTrendFilter,
    onSelectTrendFilter: (WeaponTrendFilter) -> Unit,
    onlySlotBlocks: Boolean,
    onToggleOnlySlotBlocks: (Boolean) -> Unit,
    onlyWeaponPatches: Boolean,
    onToggleOnlyWeaponPatches: (Boolean) -> Unit,
    onDismiss: () -> Unit,
) {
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
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Text(
                text = "TAKTISCHE FILTER",
                style = TacticalType.kicker,
                color = BrandColors.primary,
            )

            Text(
                text = "PATCH TREND FILTER",
                style = TacticalType.kicker.copy(fontSize = 10.sp),
                color = ZonePulseColors.muted,
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                WeaponTrendFilter.entries.forEach { trend ->
                    val selected = trend == trendFilter
                    FilterChip(
                        selected = selected,
                        onClick = { onSelectTrendFilter(trend) },
                        shape = TacticalShapes.innerTile,
                        label = { Text(trend.name, fontSize = 11.5.sp) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = TacticalPalette.amberTint,
                            selectedLabelColor = ZonePulseColors.amber,
                        ),
                    )
                }
            }

            HorizontalDivider(color = ZonePulseColors.border)

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "Nur Apex-Aufsatz-Sperren anzeigen",
                    style = MaterialTheme.typography.bodyMedium,
                    color = ZonePulseColors.text,
                )
                Switch(
                    checked = onlySlotBlocks,
                    onCheckedChange = onToggleOnlySlotBlocks,
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = BrandColors.primary,
                        checkedTrackColor = BrandColors.primaryTint,
                    ),
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "Nur Waffen mit Patch-Änderungen",
                    style = MaterialTheme.typography.bodyMedium,
                    color = ZonePulseColors.text,
                )
                Switch(
                    checked = onlyWeaponPatches,
                    onCheckedChange = onToggleOnlyWeaponPatches,
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = BrandColors.primary,
                        checkedTrackColor = BrandColors.primaryTint,
                    ),
                )
            }

            Button(
                onClick = onDismiss,
                shape = TacticalShapes.pill,
                colors = ButtonDefaults.buttonColors(
                    containerColor = BrandColors.primary,
                    contentColor = ZonePulseColors.background,
                ),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text("Filter anwenden", fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
internal fun CommunityCommentsSection(
    weaponId: String,
    weaponName: String,
    comments: List<CommunityComment>,
    onAddComment: (text: String, tags: List<String>) -> Unit,
    onToggleUpvote: (commentId: String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val haptic = LocalHapticFeedback.current
    val locale = androidx.compose.ui.platform.LocalLocale.current.platformLocale
    var sortOrder by rememberSaveable(weaponId) { mutableStateOf(CommentSortOrder.TOP) }
    var selectedTags by remember(weaponId) { mutableStateOf(setOf<String>()) }
    var newCommentText by rememberSaveable(weaponId) { mutableStateOf("") }

    val sortedComments = remember(comments, sortOrder) {
        CommunityCommentCodec.sortComments(comments, sortOrder)
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = stringResource(R.string.meta_comments_section_title),
                style = TacticalType.kicker,
                color = ZonePulseColors.amber,
            )

            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                FilterChip(
                    selected = sortOrder == CommentSortOrder.TOP,
                    onClick = {
                        performTacticalHaptic(haptic)
                        sortOrder = CommentSortOrder.TOP
                    },
                    shape = TacticalShapes.innerTile,
                    label = { Text(stringResource(R.string.meta_comments_sort_top), fontSize = 10.sp) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = TacticalPalette.amberTint,
                        selectedLabelColor = ZonePulseColors.amber,
                    ),
                )
                FilterChip(
                    selected = sortOrder == CommentSortOrder.NEWEST,
                    onClick = {
                        performTacticalHaptic(haptic)
                        sortOrder = CommentSortOrder.NEWEST
                    },
                    shape = TacticalShapes.innerTile,
                    label = { Text(stringResource(R.string.meta_comments_sort_newest), fontSize = 10.sp) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = TacticalPalette.amberTint,
                        selectedLabelColor = ZonePulseColors.amber,
                    ),
                )
            }
        }

        if (sortedComments.isEmpty()) {
            EmptyIntelState(
                icon = Icons.Rounded.ChatBubbleOutline,
                title = stringResource(R.string.meta_comments_empty_title),
                badgeText = weaponName,
                description = stringResource(R.string.meta_comments_empty_desc),
                accentColor = BrandColors.primary,
            )
        } else {
            sortedComments.forEach { comment ->
                val formattedTime = remember(comment.createdAtEpochMs, locale) {
                    CommunityCommentCodec.formatTimestamp(comment.createdAtEpochMs, locale)
                }
                TacticalCard(
                    borderColor = ZonePulseColors.borderStrong,
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "${comment.author} · $formattedTime",
                                style = TacticalType.kicker.copy(fontSize = 10.sp),
                                color = BrandColors.primary,
                            )
                            Surface(
                                onClick = {
                                    performTacticalHaptic(haptic)
                                    onToggleUpvote(comment.id)
                                },
                                shape = TacticalShapes.pill,
                                color = if (comment.isUpvotedByMe) TacticalPalette.signalTint else ZonePulseColors.surface,
                                border = BorderStroke(
                                    1.dp,
                                    if (comment.isUpvotedByMe) TacticalPalette.signalBorder else ZonePulseColors.border,
                                ),
                            ) {
                                Text(
                                    text = "👍 ${stringResource(R.string.meta_comments_upvote_btn, comment.upvotes)}",
                                    style = TacticalType.kicker.copy(fontSize = 9.5.sp),
                                    color = if (comment.isUpvotedByMe) ZonePulseColors.signal else ZonePulseColors.muted,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                )
                            }
                        }

                        if (comment.tags.isNotEmpty()) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                comment.tags.forEach { tag ->
                                    val displayTag = if (tag == CommunityCommentCodec.TAG_APEX_CONVERSION) {
                                        stringResource(R.string.meta_comment_tag_apex_conversion)
                                    } else {
                                        tag
                                    }
                                    StatusPill(
                                        text = displayTag,
                                        containerColor = TacticalPalette.amberTint,
                                        borderColor = TacticalPalette.amberBorder,
                                        contentColor = ZonePulseColors.amber,
                                    )
                                }
                            }
                        }

                        if (comment.text.isNotBlank()) {
                            Text(
                                text = comment.text,
                                style = MaterialTheme.typography.bodyMedium,
                                color = ZonePulseColors.text,
                                lineHeight = 18.sp,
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
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier.padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = stringResource(R.string.meta_comments_tags_label),
                    style = TacticalType.kicker.copy(fontSize = 9.5.sp),
                    color = ZonePulseColors.muted,
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    CommunityCommentCodec.QUICK_TAGS.forEach { tag ->
                        val selected = tag in selectedTags
                        val labelText = if (tag == CommunityCommentCodec.TAG_APEX_CONVERSION) {
                            stringResource(R.string.meta_comment_tag_apex_conversion)
                        } else {
                            tag
                        }
                        FilterChip(
                            selected = selected,
                            onClick = {
                                performTacticalHaptic(haptic)
                                selectedTags = if (selected) selectedTags - tag else selectedTags + tag
                            },
                            shape = TacticalShapes.pill,
                            label = { Text(labelText, fontSize = 10.sp) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = TacticalPalette.amberTint,
                                selectedLabelColor = ZonePulseColors.amber,
                            ),
                        )
                    }
                }

                OutlinedTextField(
                    value = newCommentText,
                    onValueChange = { newCommentText = it },
                    placeholder = {
                        Text(
                            text = stringResource(R.string.meta_comments_input_placeholder),
                            fontSize = 11.5.sp,
                            color = ZonePulseColors.muted,
                        )
                    },
                    minLines = 2,
                    maxLines = 4,
                    shape = TacticalShapes.innerTile,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = ZonePulseColors.surface,
                        unfocusedContainerColor = ZonePulseColors.surface,
                        focusedBorderColor = BrandColors.primaryBorder,
                        unfocusedBorderColor = ZonePulseColors.border,
                        focusedTextColor = ZonePulseColors.text,
                        unfocusedTextColor = ZonePulseColors.text,
                    ),
                    modifier = Modifier.fillMaxWidth(),
                )

                Button(
                    onClick = {
                        val trimmed = newCommentText.trim()
                        if (trimmed.isNotEmpty()) {
                            performTacticalHaptic(haptic)
                            onAddComment(trimmed, selectedTags.toList())
                            newCommentText = ""
                            selectedTags = emptySet()
                        }
                    },
                    enabled = newCommentText.isNotBlank(),
                    shape = TacticalShapes.pill,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = BrandColors.primary,
                        contentColor = ZonePulseColors.background,
                        disabledContainerColor = ZonePulseColors.surface,
                        disabledContentColor = ZonePulseColors.muted,
                    ),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(stringResource(R.string.meta_comments_add_btn), fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}
