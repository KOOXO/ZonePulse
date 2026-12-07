package com.zonepulse.app.ui.arsenal

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarBorder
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
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zonepulse.app.R
import com.zonepulse.app.data.GameMode
import com.zonepulse.app.data.sync.CatalogSyncStatus
import com.zonepulse.app.ui.components.EmptyIntelState
import com.zonepulse.app.ui.components.StatusPill
import com.zonepulse.app.ui.components.TacticalCard
import com.zonepulse.app.ui.components.TacticalCardHeader
import com.zonepulse.app.ui.components.performTacticalHaptic
import com.zonepulse.app.ui.theme.TacticalPalette
import com.zonepulse.app.ui.theme.TacticalShapes
import com.zonepulse.app.ui.theme.TacticalType
import com.zonepulse.app.ui.theme.ZonePulseColors

@Composable
internal fun MetaTopWeaponsSection(
    mode: GameMode,
    role: MetaRoleFilter,
    rankedWeapons: List<MetaRankedWeaponItem>,
    catalogVersion: Int,
    syncStatus: CatalogSyncStatus?,
    onSelectWeapon: (MetaRankedWeaponItem) -> Unit,
    modifier: Modifier = Modifier,
    watchedWeaponIds: Set<String> = emptySet(),
    onToggleWatchedWeapon: ((String) -> Unit)? = null,
    weaponPulseVotes: Map<String, Int> = emptyMap(),
    onSetWeaponPulseVote: ((String, Int) -> Unit)? = null,
) {
    var expanded by rememberSaveable(mode, role) { mutableStateOf(false) }

    val eligible = remember(rankedWeapons, role) {
        if (role == MetaRoleFilter.ALL) {
            rankedWeapons
        } else {
            rankedWeapons.filter { it.roleFilter == role || it.weapon.defaultRole == role }
        }
    }
    val topFive = remember(eligible) { eligible.take(5) }
    val remaining = remember(eligible) { eligible.drop(5) }
    val isSyncedBadge = syncStatus == CatalogSyncStatus.UPDATED || syncStatus == CatalogSyncStatus.UP_TO_DATE

    TacticalCard(
        modifier = modifier,
        borderColor = TacticalPalette.amberBorder,
        bracketColor = ZonePulseColors.amber.copy(alpha = 0.8f),
    ) {
        TacticalCardHeader(
            title = stringResource(R.string.meta_top_list_kicker),
            titleColor = ZonePulseColors.amber,
        ) {
            StatusPill(
                text = stringResource(
                    if (isSyncedBadge) R.string.meta_top_list_badge_auto
                    else R.string.meta_top_list_badge_offline,
                    catalogVersion,
                ),
                containerColor = if (isSyncedBadge) TacticalPalette.signalTint else TacticalPalette.amberTint,
                borderColor = if (isSyncedBadge) TacticalPalette.signalBorder else TacticalPalette.amberBorder,
                contentColor = if (isSyncedBadge) ZonePulseColors.signal else ZonePulseColors.amber,
            )
        }

        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = stringResource(R.string.meta_top_list_subtitle),
            style = MaterialTheme.typography.bodySmall,
            color = ZonePulseColors.muted,
        )

        if (eligible.isEmpty()) {
            val isDmz = mode == GameMode.Dmz
            Spacer(modifier = Modifier.height(12.dp))
            EmptyIntelState(
                icon = Icons.AutoMirrored.Rounded.OpenInNew,
                title = stringResource(
                    if (isDmz) R.string.meta_top5_dmz_title else R.string.meta_top5_unavailable_title,
                ),
                badgeText = stringResource(R.string.meta_top5_no_snapshot_badge),
                description = stringResource(
                    if (isDmz) R.string.meta_top5_dmz_description else R.string.meta_weapons_empty_filter,
                ),
                accentColor = ZonePulseColors.gold,
            )
            return@TacticalCard
        }

        Spacer(modifier = Modifier.height(10.dp))

        topFive.forEach { item ->
            MetaRankedWeaponRow(
                item = item,
                highlighted = true,
                isWatched = item.weapon.id in watchedWeaponIds,
                onToggleWatched = onToggleWatchedWeapon?.let { toggle -> { toggle(item.weapon.id) } },
                userPulseVotes = weaponPulseVotes,
                onSetPulseVote = onSetWeaponPulseVote?.let { setter -> { vote -> setter(item.weapon.id, vote) } },
                onClick = { onSelectWeapon(item) },
            )
            Spacer(modifier = Modifier.height(6.dp))
        }

        if (expanded) {
            remaining.forEach { item ->
                MetaRankedWeaponRow(
                    item = item,
                    highlighted = false,
                    isWatched = item.weapon.id in watchedWeaponIds,
                    onToggleWatched = onToggleWatchedWeapon?.let { toggle -> { toggle(item.weapon.id) } },
                    userPulseVotes = weaponPulseVotes,
                    onSetPulseVote = onSetWeaponPulseVote?.let { setter -> { vote -> setter(item.weapon.id, vote) } },
                    onClick = { onSelectWeapon(item) },
                )
                Spacer(modifier = Modifier.height(6.dp))
            }
        }

        if (remaining.isNotEmpty()) {
            TextButton(
                onClick = { expanded = !expanded },
                modifier = Modifier.fillMaxWidth(),
            ) {
                Icon(
                    imageVector = if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                    contentDescription = null,
                    tint = ZonePulseColors.amber,
                    modifier = Modifier.size(18.dp),
                )
                Text(
                    text = if (expanded) {
                        stringResource(R.string.meta_top5_collapse)
                    } else {
                        pluralStringResource(
                            R.plurals.meta_top5_expand,
                            remaining.size,
                            remaining.size,
                        )
                    },
                    color = ZonePulseColors.amber,
                    fontWeight = FontWeight.SemiBold,
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MetaRankedWeaponRow(
    item: MetaRankedWeaponItem,
    highlighted: Boolean,
    isWatched: Boolean,
    onToggleWatched: (() -> Unit)?,
    userPulseVotes: Map<String, Int>,
    onSetPulseVote: ((Int) -> Unit)?,
    onClick: () -> Unit,
) {
    val haptic = LocalHapticFeedback.current
    val roleLabel = stringResource(item.roleFilter.labelRes)
    val build = item.primaryBuild
    val hasApexConversion = build?.hasApexAttachment == true || item.weapon.compatibleApex.isNotEmpty()
    val scoreText = build?.scoreResult?.score?.toString() ?: "—"
    val attachmentSummary = if (build != null && build.attachments.isNotEmpty()) {
        val countLabel = pluralStringResource(
            R.plurals.meta_build_slots_count,
            build.attachments.size,
            build.attachments.size,
        )
        val previewNames = build.attachments.take(3).joinToString(" · ") { it.attachmentName }
        "$countLabel · $previewNames"
    } else {
        item.badgeLabel
    }

    TacticalCard(
        isHighlighted = highlighted && item.rank == 1,
        borderColor = when {
            hasApexConversion -> TacticalPalette.goldBorder
            highlighted -> TacticalPalette.amberBorder
            else -> ZonePulseColors.border
        },
        bracketColor = if (hasApexConversion) TacticalPalette.apexGold else if (highlighted) ZonePulseColors.amber else ZonePulseColors.dim,
        onClick = {
            performTacticalHaptic(haptic)
            onClick()
        },
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                StatusPill(
                    text = "#${item.rank}",
                    containerColor = if (highlighted) TacticalPalette.amberTint else ZonePulseColors.surface,
                    borderColor = if (highlighted) TacticalPalette.amberBorder else ZonePulseColors.border,
                    contentColor = if (highlighted) ZonePulseColors.amber else ZonePulseColors.muted,
                )
                val rowBlueprintAttachments = remember(build) {
                    if (build != null) {
                        WeaponBlueprintAttachments.fromBuildAttachments(build.attachments)
                    } else {
                        WeaponBlueprintAttachments()
                    }
                }
                WeaponClassSilhouette(
                    weaponClass = item.weapon.weaponClass,
                    accentColor = if (hasApexConversion) TacticalPalette.apexGold else ZonePulseColors.amber,
                    showGrid = false,
                    blueprintAttachments = rowBlueprintAttachments,
                    modifier = Modifier
                        .width(48.dp)
                        .height(24.dp),
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = item.weapon.name,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = ZonePulseColors.text,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = "${item.weapon.weaponClass} · $roleLabel",
                        style = TacticalType.telemetry.copy(fontSize = 10.sp),
                        color = ZonePulseColors.muted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                if (onToggleWatched != null) {
                    Surface(
                        onClick = {
                            performTacticalHaptic(haptic)
                            onToggleWatched()
                        },
                        shape = TacticalShapes.pill,
                        color = if (isWatched) TacticalPalette.goldTint else ZonePulseColors.surface,
                        border = androidx.compose.foundation.BorderStroke(
                            1.dp,
                            if (isWatched) TacticalPalette.goldBorder else ZonePulseColors.borderStrong,
                        ),
                    ) {
                        Icon(
                            imageVector = if (isWatched) Icons.Rounded.Star else Icons.Rounded.StarBorder,
                            contentDescription = stringResource(R.string.meta_watch_cd, item.weapon.name),
                            tint = if (isWatched) TacticalPalette.apexGold else ZonePulseColors.muted,
                            modifier = Modifier
                                .padding(6.dp)
                                .size(15.dp),
                        )
                    }
                }
            }

            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                if (item.tierLabel.isNotBlank()) {
                    StatusPill(
                        text = item.tierLabel,
                        containerColor = if (build != null) TacticalPalette.signalTint else ZonePulseColors.surface,
                        borderColor = if (build != null) TacticalPalette.signalBorder else ZonePulseColors.borderStrong,
                        contentColor = if (build != null) ZonePulseColors.signal else ZonePulseColors.gold,
                    )
                }
                StatusPill(
                    text = stringResource(R.string.meta_top5_score_badge, scoreText),
                    containerColor = ZonePulseColors.surface,
                    borderColor = if (build?.scoreResult?.score == null) ZonePulseColors.border else TacticalPalette.signalBorder,
                    contentColor = if (build?.scoreResult?.score == null) ZonePulseColors.muted else ZonePulseColors.signal,
                )
                if (hasApexConversion) {
                    StatusPill(
                        text = stringResource(R.string.meta_apex_conversion_badge),
                        containerColor = TacticalPalette.goldTint,
                        borderColor = TacticalPalette.goldBorder,
                        contentColor = TacticalPalette.apexGold,
                        icon = Icons.Rounded.Bolt,
                    )
                }
            }

            if (attachmentSummary.isNotBlank()) {
                Text(
                    text = attachmentSummary,
                    style = MaterialTheme.typography.bodySmall,
                    color = ZonePulseColors.text.copy(alpha = 0.86f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                CommunityPulseBar(
                    weaponId = item.weapon.id,
                    weaponName = item.weapon.name,
                    userVotes = userPulseVotes,
                    onSetVote = onSetPulseVote,
                    compact = true,
                    modifier = Modifier.weight(1f),
                )

                Row(
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = stringResource(R.string.meta_weapon_tap_dossier),
                        style = TacticalType.kicker.copy(fontSize = 9.5.sp),
                        color = ZonePulseColors.amber,
                        maxLines = 1,
                    )
                    Icon(
                        imageVector = Icons.Rounded.ChevronRight,
                        contentDescription = null,
                        tint = ZonePulseColors.amber,
                        modifier = Modifier.size(15.dp),
                    )
                }
            }
        }
    }
}
