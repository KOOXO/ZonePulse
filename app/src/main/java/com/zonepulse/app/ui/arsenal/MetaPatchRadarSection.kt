package com.zonepulse.app.ui.arsenal

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.automirrored.rounded.TrendingDown
import androidx.compose.material.icons.automirrored.rounded.TrendingUp
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Forum
import androidx.compose.material.icons.rounded.Newspaper
import androidx.compose.material.icons.rounded.ThumbUp
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zonepulse.app.R
import com.zonepulse.app.ui.components.SourceStampRow
import com.zonepulse.app.ui.components.StatusPill
import com.zonepulse.app.ui.components.TacticalCard
import com.zonepulse.app.ui.components.TacticalCardHeader
import com.zonepulse.app.ui.components.performTacticalHaptic
import com.zonepulse.app.ui.theme.BrandColors
import com.zonepulse.app.ui.theme.TacticalPalette
import com.zonepulse.app.ui.theme.TacticalShapes
import com.zonepulse.app.ui.theme.TacticalSpacing
import com.zonepulse.app.ui.theme.TacticalType
import com.zonepulse.app.ui.theme.ZonePulseColors

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun MetaPatchRadarSection(
    listState: LazyListState,
    catalogData: MetaCatalogUiData,
    onlyWeaponPatches: Boolean,
    onSelectOnlyWeaponPatches: (Boolean) -> Unit,
    expandAllPatches: Boolean,
    onToggleExpandAllPatches: () -> Unit,
    onlySlotBlocks: Boolean,
    onSelectOnlySlotBlocks: (Boolean) -> Unit,
    weaponPulseVotes: Map<String, Int>,
    onSetWeaponPulseVote: (String, Int) -> Unit,
    weaponComments: Map<String, List<CommunityComment>>,
    onToggleWeaponCommentUpvote: (weaponId: String, commentId: String) -> Unit,
    onOpenWeaponDossier: (String) -> Unit,
    onOpenApexDetail: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val haptic = LocalHapticFeedback.current
    var expandAllAttachments by rememberSaveable { mutableStateOf(false) }

    val totalPatchCount = catalogData.patchChanges.size
    val weaponPatchCount = remember(catalogData.patchChanges) {
        catalogData.patchChanges.count { !it.weaponId.isNullOrBlank() }
    }
    val filteredPatchChanges = remember(catalogData.patchChanges, onlyWeaponPatches) {
        if (onlyWeaponPatches) {
            catalogData.patchChanges.filter { !it.weaponId.isNullOrBlank() }
        } else {
            catalogData.patchChanges
        }
    }
    val visiblePatchChanges = remember(filteredPatchChanges, expandAllPatches) {
        if (expandAllPatches) filteredPatchChanges else filteredPatchChanges.take(5)
    }

    val patchedWeapons = remember(catalogData.weapons) {
        catalogData.weapons.filter { weapon ->
            val type = weapon.latestPatchChange?.changeType
            type.equals("BUFF", ignoreCase = true) || type.equals("NERF", ignoreCase = true)
        }
    }

    val totalApexCount = catalogData.apexItems.size
    val lockedApexCount = remember(catalogData.apexItems) {
        catalogData.apexItems.count(MetaApexItem::hasSlotRestrictions)
    }
    val visibleApexItems = remember(catalogData.apexItems, onlySlotBlocks) {
        if (onlySlotBlocks) {
            catalogData.apexItems.filter(MetaApexItem::hasSlotRestrictions)
        } else {
            catalogData.apexItems
        }
    }

    val weaponsWithAttachments = remember(catalogData.weapons) {
        catalogData.weapons.filter { weapon ->
            weapon.compatibleAttachments.any { !it.isApex }
        }
    }
    val totalCompatibleAttachmentCount = remember(weaponsWithAttachments) {
        weaponsWithAttachments.sumOf { weapon ->
            weapon.compatibleAttachments.count { !it.isApex }
        }
    }
    val visibleAttachmentWeapons = remember(weaponsWithAttachments, expandAllAttachments) {
        if (expandAllAttachments) weaponsWithAttachments else weaponsWithAttachments.take(4)
    }

    val feedbackWeapons = remember(catalogData.weapons, weaponComments, weaponPulseVotes) {
        rankWeaponsWithCommunityFeedback(
            weapons = catalogData.weapons,
            weaponComments = weaponComments,
            weaponPulseVotes = weaponPulseVotes,
        ).take(6)
    }

    LazyColumn(
        state = listState,
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            horizontal = TacticalSpacing.screenHorizontal,
            vertical = 10.dp,
        ),
        verticalArrangement = Arrangement.spacedBy(TacticalSpacing.sectionGap),
    ) {
        // 1. Buffs & Nerfs Fokus (Quick Jump to Weapon Dossiers)
        if (patchedWeapons.isNotEmpty()) {
            item(key = "radar_buffs_nerfs_focus") {
                TacticalCard(
                    borderColor = ZonePulseColors.borderStrong,
                    bracketColor = ZonePulseColors.signal.copy(alpha = 0.7f),
                ) {
                    TacticalCardHeader(
                        title = stringResource(R.string.meta_radar_deltas_kicker, patchedWeapons.size),
                        titleColor = ZonePulseColors.signal,
                    ) {
                        StatusPill(
                            text = catalogData.activePatchLabel,
                            containerColor = TacticalPalette.signalTint,
                            borderColor = TacticalPalette.signalBorder,
                            contentColor = ZonePulseColors.signal,
                        )
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = stringResource(R.string.meta_radar_deltas_subtitle),
                        style = MaterialTheme.typography.bodySmall,
                        color = ZonePulseColors.muted,
                    )
                    Spacer(modifier = Modifier.height(10.dp))

                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        patchedWeapons.forEach { weapon ->
                            val patch = weapon.latestPatchChange ?: return@forEach
                            Surface(
                                onClick = {
                                    performTacticalHaptic(haptic)
                                    onOpenWeaponDossier(weapon.id)
                                },
                                shape = TacticalShapes.innerTile,
                                color = ZonePulseColors.raised,
                                border = BorderStroke(1.dp, ZonePulseColors.border),
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(10.dp),
                                    verticalArrangement = Arrangement.spacedBy(5.dp),
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Text(
                                            text = "${weapon.name} · ${weapon.weaponClass}",
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = ZonePulseColors.text,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f),
                                        )
                                        Spacer(modifier = Modifier.size(6.dp))
                                        PatchTypeBadge(changeType = patch.changeType)
                                    }
                                    Text(
                                        text = localizedPatchSummary(patch.id, patch.summary),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = ZonePulseColors.text.copy(alpha = 0.88f),
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // 2. Offizielles Patch-Briefing (Patch-Verlauf)
        if (catalogData.patchChanges.isNotEmpty()) {
            item(key = "radar_official_patch_briefing") {
                OfficialPatchBriefingCard(
                    changes = visiblePatchChanges,
                    totalFilteredCount = filteredPatchChanges.size,
                    totalCount = totalPatchCount,
                    weaponCount = weaponPatchCount,
                    onlyWeapons = onlyWeaponPatches,
                    expanded = expandAllPatches,
                    onSelectOnlyWeapons = onSelectOnlyWeaponPatches,
                    onToggleExpanded = onToggleExpandAllPatches,
                    onOpenWeaponDossier = onOpenWeaponDossier,
                )
            }
        }

        // 3. Apex-Umbauten Header + List
        item(key = "radar_apex_header") {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = stringResource(R.string.arsenal_apex_kicker),
                    style = TacticalType.kicker,
                    color = ZonePulseColors.gold,
                )
                Text(
                    text = stringResource(R.string.arsenal_apex_subtitle, totalApexCount),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = ZonePulseColors.text,
                )
                Text(
                    text = stringResource(R.string.meta_apex_section_desc),
                    style = MaterialTheme.typography.bodySmall,
                    color = ZonePulseColors.muted,
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    FilterChip(
                        selected = !onlySlotBlocks,
                        onClick = { onSelectOnlySlotBlocks(false) },
                        shape = TacticalShapes.innerTile,
                        label = {
                            Text(
                                text = stringResource(R.string.meta_apex_filter_all, totalApexCount),
                                maxLines = 1,
                                softWrap = false,
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            containerColor = ZonePulseColors.surface,
                            labelColor = ZonePulseColors.muted,
                            selectedContainerColor = TacticalPalette.goldTint,
                            selectedLabelColor = ZonePulseColors.gold,
                        ),
                        border = FilterChipDefaults.filterChipBorder(
                            enabled = true,
                            selected = !onlySlotBlocks,
                            borderColor = ZonePulseColors.border,
                            selectedBorderColor = TacticalPalette.goldBorder,
                        ),
                    )
                    FilterChip(
                        selected = onlySlotBlocks,
                        onClick = { onSelectOnlySlotBlocks(true) },
                        shape = TacticalShapes.innerTile,
                        label = {
                            Text(
                                text = stringResource(R.string.meta_apex_filter_locked, lockedApexCount),
                                maxLines = 1,
                                softWrap = false,
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            containerColor = ZonePulseColors.surface,
                            labelColor = ZonePulseColors.muted,
                            selectedContainerColor = TacticalPalette.amberTint,
                            selectedLabelColor = ZonePulseColors.amber,
                        ),
                        border = FilterChipDefaults.filterChipBorder(
                            enabled = true,
                            selected = onlySlotBlocks,
                            borderColor = ZonePulseColors.border,
                            selectedBorderColor = TacticalPalette.amberBorder,
                        ),
                    )
                }
            }
        }

        items(visibleApexItems, key = { "apex_${it.id}" }) { attachment ->
            ApexAttachmentCard(
                attachment = attachment,
                onClick = { onOpenApexDetail(attachment.id) },
            )
        }

        // 4. Kompatible Aufsätze (Katalog-Übersicht)
        if (weaponsWithAttachments.isNotEmpty()) {
            item(key = "radar_compatible_attachments") {
                TacticalCard(
                    borderColor = TacticalPalette.amberBorder,
                    bracketColor = ZonePulseColors.amber.copy(alpha = 0.65f),
                ) {
                    TacticalCardHeader(
                        title = stringResource(
                            R.string.meta_radar_attachments_kicker,
                            totalCompatibleAttachmentCount,
                        ),
                        titleColor = ZonePulseColors.amber,
                    ) {
                        StatusPill(
                            text = "${weaponsWithAttachments.size}",
                            containerColor = TacticalPalette.amberTint,
                            borderColor = TacticalPalette.amberBorder,
                            contentColor = ZonePulseColors.amber,
                        )
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = stringResource(R.string.meta_radar_attachments_subtitle),
                        style = MaterialTheme.typography.bodySmall,
                        color = ZonePulseColors.muted,
                    )
                    Spacer(modifier = Modifier.height(10.dp))

                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        visibleAttachmentWeapons.forEach { weapon ->
                            val nonApexAttachments = weapon.compatibleAttachments.filterNot(MetaAttachmentOption::isApex)
                            Surface(
                                onClick = {
                                    performTacticalHaptic(haptic)
                                    onOpenWeaponDossier(weapon.id)
                                },
                                shape = TacticalShapes.innerTile,
                                color = ZonePulseColors.raised,
                                border = BorderStroke(1.dp, ZonePulseColors.border),
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(10.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Text(
                                            text = "${weapon.name} · ${weapon.weaponClass}",
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = ZonePulseColors.text,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f),
                                        )
                                        Icon(
                                            imageVector = Icons.Rounded.ChevronRight,
                                            contentDescription = null,
                                            tint = ZonePulseColors.amber,
                                            modifier = Modifier.size(16.dp),
                                        )
                                    }
                                    FlowRow(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        verticalArrangement = Arrangement.spacedBy(6.dp),
                                    ) {
                                        nonApexAttachments.take(4).forEach { att ->
                                            StatusPill(
                                                text = "${localizedSlotName(att.slotId)}: ${att.name}",
                                                containerColor = ZonePulseColors.surface,
                                                borderColor = ZonePulseColors.borderStrong,
                                                contentColor = ZonePulseColors.text,
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    if (weaponsWithAttachments.size > 4) {
                        Spacer(modifier = Modifier.height(4.dp))
                        TextButton(
                            onClick = { expandAllAttachments = !expandAllAttachments },
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Icon(
                                imageVector = if (expandAllAttachments) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                                contentDescription = null,
                                tint = ZonePulseColors.amber,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(modifier = Modifier.size(4.dp))
                            Text(
                                text = if (expandAllAttachments) {
                                    stringResource(R.string.meta_radar_attachments_show_less)
                                } else {
                                    stringResource(
                                        R.string.meta_radar_attachments_show_all,
                                        weaponsWithAttachments.size,
                                    )
                                },
                                color = ZonePulseColors.amber,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                    }
                }
            }
        }

        // 5. Community-Feedback zu Waffen (Pulse Votes + Field Reports)
        if (feedbackWeapons.isNotEmpty()) {
            item(key = "radar_community_feedback") {
                TacticalCard(
                    borderColor = BrandColors.primaryBorder,
                    bracketColor = BrandColors.primary.copy(alpha = 0.7f),
                ) {
                    TacticalCardHeader(
                        title = stringResource(R.string.meta_radar_feedback_kicker),
                        titleColor = BrandColors.primary,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Forum,
                            contentDescription = null,
                            tint = BrandColors.primary,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = stringResource(R.string.meta_radar_feedback_subtitle),
                        style = MaterialTheme.typography.bodySmall,
                        color = ZonePulseColors.muted,
                    )
                    Spacer(modifier = Modifier.height(10.dp))

                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        feedbackWeapons.forEach { weapon ->
                            val commentsForWeapon = weaponComments[weapon.id].orEmpty()
                            val topComment = remember(commentsForWeapon) {
                                CommunityCommentCodec.sortComments(commentsForWeapon, CommentSortOrder.TOP)
                                    .firstOrNull()
                            }

                            Surface(
                                shape = TacticalShapes.innerTile,
                                color = ZonePulseColors.raised,
                                border = BorderStroke(1.dp, ZonePulseColors.border),
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(11.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Text(
                                            text = "${weapon.name} · ${weapon.weaponClass}",
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = ZonePulseColors.text,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f),
                                        )
                                        TextButton(
                                            onClick = {
                                                performTacticalHaptic(haptic)
                                                onOpenWeaponDossier(weapon.id)
                                            },
                                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                                        ) {
                                            Text(
                                                text = stringResource(
                                                    R.string.meta_radar_feedback_open_dossier,
                                                    commentsForWeapon.size,
                                                ),
                                                style = TacticalType.kicker.copy(fontSize = 9.5.sp),
                                                color = ZonePulseColors.amber,
                                                maxLines = 1,
                                                softWrap = false,
                                            )
                                            Icon(
                                                imageVector = Icons.Rounded.ChevronRight,
                                                contentDescription = null,
                                                tint = ZonePulseColors.amber,
                                                modifier = Modifier.size(14.dp),
                                            )
                                        }
                                    }

                                    CommunityPulseBar(
                                        weaponId = weapon.id,
                                        weaponName = weapon.name,
                                        userVotes = weaponPulseVotes,
                                        onSetVote = { vote -> onSetWeaponPulseVote(weapon.id, vote) },
                                        compact = true,
                                    )

                                    if (topComment != null) {
                                        Surface(
                                            shape = TacticalShapes.innerTile,
                                            color = ZonePulseColors.surface,
                                            border = BorderStroke(1.dp, ZonePulseColors.border),
                                        ) {
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(horizontal = 10.dp, vertical = 8.dp),
                                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                            ) {
                                                Column(
                                                    modifier = Modifier.weight(1f),
                                                    verticalArrangement = Arrangement.spacedBy(2.dp),
                                                ) {
                                                    Text(
                                                        text = topComment.author,
                                                        style = TacticalType.kicker.copy(fontSize = 9.5.sp),
                                                        color = BrandColors.primary,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis,
                                                    )
                                                    Text(
                                                        text = topComment.text,
                                                        style = MaterialTheme.typography.bodySmall,
                                                        color = ZonePulseColors.text.copy(alpha = 0.9f),
                                                        maxLines = 2,
                                                        overflow = TextOverflow.Ellipsis,
                                                    )
                                                }
                                                Surface(
                                                    onClick = {
                                                        performTacticalHaptic(haptic)
                                                        onToggleWeaponCommentUpvote(weapon.id, topComment.id)
                                                    },
                                                    shape = TacticalShapes.pill,
                                                    color = if (topComment.isUpvotedByMe) TacticalPalette.signalTint else ZonePulseColors.raised,
                                                    border = BorderStroke(
                                                        1.dp,
                                                        if (topComment.isUpvotedByMe) TacticalPalette.signalBorder else ZonePulseColors.borderStrong,
                                                    ),
                                                ) {
                                                    Row(
                                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                                                        verticalAlignment = Alignment.CenterVertically,
                                                    ) {
                                                        Icon(
                                                            imageVector = Icons.Rounded.ThumbUp,
                                                            contentDescription = null,
                                                            tint = if (topComment.isUpvotedByMe) ZonePulseColors.signal else ZonePulseColors.muted,
                                                            modifier = Modifier.size(12.dp),
                                                        )
                                                        Text(
                                                            text = "${topComment.upvotes}",
                                                            style = TacticalType.telemetry.copy(fontSize = 10.sp),
                                                            color = if (topComment.isUpvotedByMe) ZonePulseColors.signal else ZonePulseColors.muted,
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun OfficialPatchBriefingCard(
    changes: List<MetaPatchChangeItem>,
    totalFilteredCount: Int,
    totalCount: Int,
    weaponCount: Int,
    onlyWeapons: Boolean,
    expanded: Boolean,
    onSelectOnlyWeapons: (Boolean) -> Unit,
    onToggleExpanded: () -> Unit,
    onOpenWeaponDossier: (String) -> Unit = {},
) {
    val context = LocalContext.current
    val patchSourceUrl = changes.firstOrNull { it.sourceUrl.isNotBlank() }?.sourceUrl.orEmpty()
    val publishedAt = changes.firstOrNull()?.publishedAt.orEmpty()

    TacticalCard(
        borderColor = TacticalPalette.goldBorder,
        bracketColor = ZonePulseColors.gold.copy(alpha = 0.75f),
    ) {
        TacticalCardHeader(
            title = stringResource(R.string.meta_patch_kicker),
            titleColor = ZonePulseColors.gold,
        ) {
            StatusPill(
                text = stringResource(R.string.meta_patch_season_label),
                containerColor = TacticalPalette.goldTint,
                borderColor = TacticalPalette.goldBorder,
                contentColor = ZonePulseColors.gold,
                icon = Icons.Rounded.Newspaper,
            )
        }
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = stringResource(R.string.meta_patch_title, totalCount),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            color = ZonePulseColors.text,
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = stringResource(R.string.meta_patch_subtitle),
            style = MaterialTheme.typography.bodySmall,
            color = ZonePulseColors.muted,
        )
        Spacer(modifier = Modifier.height(10.dp))

        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            FilterChip(
                selected = !onlyWeapons,
                onClick = { onSelectOnlyWeapons(false) },
                shape = TacticalShapes.innerTile,
                label = {
                    Text(
                        text = stringResource(R.string.meta_patch_filter_all, totalCount),
                        maxLines = 1,
                        softWrap = false,
                    )
                },
                colors = FilterChipDefaults.filterChipColors(
                    containerColor = ZonePulseColors.surface,
                    labelColor = ZonePulseColors.muted,
                    selectedContainerColor = TacticalPalette.goldTint,
                    selectedLabelColor = ZonePulseColors.gold,
                ),
                border = FilterChipDefaults.filterChipBorder(
                    enabled = true,
                    selected = !onlyWeapons,
                    borderColor = ZonePulseColors.border,
                    selectedBorderColor = TacticalPalette.goldBorder,
                ),
            )
            FilterChip(
                selected = onlyWeapons,
                onClick = { onSelectOnlyWeapons(true) },
                shape = TacticalShapes.innerTile,
                label = {
                    Text(
                        text = stringResource(R.string.meta_patch_filter_weapons, weaponCount),
                        maxLines = 1,
                        softWrap = false,
                    )
                },
                colors = FilterChipDefaults.filterChipColors(
                    containerColor = ZonePulseColors.surface,
                    labelColor = ZonePulseColors.muted,
                    selectedContainerColor = TacticalPalette.amberTint,
                    selectedLabelColor = ZonePulseColors.amber,
                ),
                border = FilterChipDefaults.filterChipBorder(
                    enabled = true,
                    selected = onlyWeapons,
                    borderColor = ZonePulseColors.border,
                    selectedBorderColor = TacticalPalette.amberBorder,
                ),
            )
        }

        Spacer(modifier = Modifier.height(10.dp))

        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            changes.forEach { change ->
                PatchChangeRow(
                    change = change,
                    onOpenWeaponDossier = onOpenWeaponDossier,
                )
            }
        }

        val hiddenCount = totalFilteredCount - changes.size
        if (hiddenCount > 0 || (expanded && totalFilteredCount > 5)) {
            Spacer(modifier = Modifier.height(6.dp))
            TextButton(
                onClick = onToggleExpanded,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Icon(
                    imageVector = if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                    contentDescription = null,
                    tint = ZonePulseColors.amber,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.size(4.dp))
                Text(
                    text = if (expanded) {
                        stringResource(R.string.meta_patch_collapse)
                    } else {
                        pluralStringResource(R.plurals.meta_patch_expand, hiddenCount, hiddenCount)
                    },
                    color = ZonePulseColors.amber,
                    fontWeight = FontWeight.SemiBold,
                )
            }
        }

        Spacer(modifier = Modifier.height(10.dp))
        HorizontalDivider(color = ZonePulseColors.border)
        Spacer(modifier = Modifier.height(8.dp))

        Text(
            text = stringResource(R.string.meta_patch_note_footer),
            style = MaterialTheme.typography.bodySmall,
            color = ZonePulseColors.muted,
        )

        if (patchSourceUrl.isNotBlank() || publishedAt.isNotBlank()) {
            Spacer(modifier = Modifier.height(4.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (publishedAt.isNotBlank()) {
                    Text(
                        text = stringResource(R.string.meta_patch_published, publishedAt),
                        style = TacticalType.telemetry.copy(fontSize = 10.5.sp),
                        color = ZonePulseColors.dim,
                    )
                } else {
                    Spacer(modifier = Modifier.weight(1f))
                }
                if (patchSourceUrl.isNotBlank()) {
                    TextButton(
                        onClick = { openExternalUrl(context, patchSourceUrl) },
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.meta_patch_open_notes),
                            color = ZonePulseColors.amber,
                        )
                        Spacer(modifier = Modifier.size(4.dp))
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                            contentDescription = null,
                            tint = ZonePulseColors.amber,
                            modifier = Modifier.size(15.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
internal fun PatchTypeBadge(changeType: String) {
    val style = when (changeType.uppercase()) {
        "BUFF" -> PatchStyle(
            R.string.meta_patch_type_buff,
            TacticalPalette.signalTint,
            TacticalPalette.signalBorder,
            ZonePulseColors.signal,
            Icons.AutoMirrored.Rounded.TrendingUp,
        )
        "NERF" -> PatchStyle(
            R.string.meta_patch_type_nerf,
            TacticalPalette.dangerTint,
            TacticalPalette.dangerBorder,
            ZonePulseColors.danger,
            Icons.AutoMirrored.Rounded.TrendingDown,
        )
        "NEW_CONTENT" -> PatchStyle(
            R.string.meta_patch_type_new,
            TacticalPalette.goldTint,
            TacticalPalette.goldBorder,
            ZonePulseColors.gold,
            Icons.Rounded.Bolt,
        )
        "FIX" -> PatchStyle(
            R.string.meta_patch_type_fix,
            TacticalPalette.amberTint,
            TacticalPalette.amberBorder,
            ZonePulseColors.amber,
            Icons.Rounded.Tune,
        )
        else -> PatchStyle(
            R.string.meta_patch_type_adjustment,
            TacticalPalette.amberTint,
            TacticalPalette.amberBorder,
            ZonePulseColors.amber,
            Icons.Rounded.Tune,
        )
    }

    StatusPill(
        text = stringResource(style.labelRes),
        containerColor = style.containerColor,
        borderColor = style.borderColor,
        contentColor = style.contentColor,
        icon = style.icon,
    )
}

@Composable
private fun PatchChangeRow(
    change: MetaPatchChangeItem,
    onOpenWeaponDossier: (String) -> Unit,
) {
    val title = if (!change.weaponName.isNullOrBlank()) {
        if (!change.weaponClass.isNullOrBlank()) {
            "${change.weaponName} · ${change.weaponClass}"
        } else {
            change.weaponName
        }
    } else {
        stringResource(R.string.meta_patch_global_label)
    }
    val weaponId = change.weaponId

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .then(
                if (!weaponId.isNullOrBlank()) {
                    Modifier
                        .clip(TacticalShapes.innerTile)
                        .clickable { onOpenWeaponDossier(weaponId) }
                } else {
                    Modifier
                },
            ),
        shape = TacticalShapes.innerTile,
        color = ZonePulseColors.raised,
        border = BorderStroke(1.dp, ZonePulseColors.border),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(11.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = ZonePulseColors.text,
                    modifier = Modifier.weight(1f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(modifier = Modifier.size(8.dp))
                PatchTypeBadge(changeType = change.changeType)
            }
            Text(
                text = localizedPatchSummary(change.id, change.summary),
                style = MaterialTheme.typography.bodySmall,
                color = ZonePulseColors.text.copy(alpha = 0.9f),
                lineHeight = 18.sp,
            )
        }
    }
}

private data class PatchStyle(
    val labelRes: Int,
    val containerColor: Color,
    val borderColor: Color,
    val contentColor: Color,
    val icon: androidx.compose.ui.graphics.vector.ImageVector,
)

@Composable
private fun ApexAttachmentCard(
    attachment: MetaApexItem,
    onClick: () -> Unit,
) {
    val context = LocalContext.current
    val hasSlotBlock = attachment.hasSlotRestrictions
    val blockedLabelText = attachment.blockedSlotIds
        .map { slotId -> localizedSlotName(slotId) }
        .joinToString(", ")

    TacticalCard(
        borderColor = if (hasSlotBlock) TacticalPalette.goldBorder else ZonePulseColors.border,
        bracketColor = if (hasSlotBlock) {
            ZonePulseColors.gold.copy(alpha = 0.7f)
        } else {
            ZonePulseColors.amber.copy(alpha = 0.45f)
        },
        onClick = onClick,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.Top,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = attachment.name,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = ZonePulseColors.text,
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = stringResource(R.string.arsenal_weapon_label, attachment.weapon),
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

        Spacer(modifier = Modifier.height(10.dp))

        Text(
            text = localizedApexEffect(attachment.id, attachment.effect),
            style = MaterialTheme.typography.bodyMedium,
            color = ZonePulseColors.text.copy(alpha = 0.92f),
            lineHeight = 20.sp,
        )

        Spacer(modifier = Modifier.height(10.dp))

        Surface(
            shape = TacticalShapes.innerTile,
            color = ZonePulseColors.raised,
            border = BorderStroke(1.dp, ZonePulseColors.border),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = localizedApexAvailability(attachment.id, attachment.availability),
                    style = MaterialTheme.typography.bodySmall,
                    color = ZonePulseColors.muted,
                    modifier = Modifier.weight(1f),
                )
                if (hasSlotBlock) {
                    StatusPill(
                        text = stringResource(R.string.meta_apex_slot_blocked_badge, blockedLabelText),
                        containerColor = TacticalPalette.dangerTint,
                        borderColor = TacticalPalette.dangerBorder,
                        contentColor = ZonePulseColors.danger,
                        icon = Icons.Rounded.Block,
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (attachment.sourceUrl.isNotBlank()) {
                val checkedStamp = attachment.checkedAt.takeIf { it.isNotBlank() }
                    ?: stringResource(R.string.meta_data_date_unknown)
                SourceStampRow(
                    sourceUrl = attachment.sourceUrl,
                    checkedAt = checkedStamp,
                    modifier = Modifier
                        .weight(1f)
                        .clip(TacticalShapes.pill)
                        .clickable { openExternalUrl(context, attachment.sourceUrl) }
                        .padding(vertical = 2.dp),
                )
            } else {
                Spacer(modifier = Modifier.weight(1f))
            }
            Spacer(modifier = Modifier.size(8.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = stringResource(R.string.meta_apex_tap_details),
                    style = TacticalType.kicker.copy(fontSize = 10.sp),
                    color = ZonePulseColors.amber,
                )
                Icon(
                    imageVector = Icons.Rounded.ChevronRight,
                    contentDescription = null,
                    tint = ZonePulseColors.amber,
                    modifier = Modifier.size(16.dp),
                )
            }
        }
    }
}
