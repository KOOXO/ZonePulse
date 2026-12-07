package com.zonepulse.app.ui.arsenal

import android.content.ClipData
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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.CompareArrows
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Construction
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarBorder
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.ClipEntry
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zonepulse.app.R
import com.zonepulse.app.arsenal.BlueprintMetaEvaluator
import com.zonepulse.app.arsenal.BlueprintMetaVerdict
import com.zonepulse.app.arsenal.MetaScoreResult
import com.zonepulse.app.data.GameMode
import com.zonepulse.app.data.prefs.SavedWeaponBlueprint
import com.zonepulse.app.ui.components.EmptyIntelState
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
import kotlinx.coroutines.launch

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun MetaLoadoutsSection(
    listState: LazyListState,
    selectedMode: GameMode,
    selectedRole: MetaRoleFilter,
    catalogData: MetaCatalogUiData,
    sourceFilter: LoadoutSourceFilter,
    onSelectSourceFilter: (LoadoutSourceFilter) -> Unit,
    canCreateOrImport: Boolean,
    favoriteBuildIds: Set<String>,
    onToggleFavoriteBuild: (String) -> Unit,
    activeCompareIds: List<String>,
    onToggleCompareBuild: (String) -> Unit,
    onOpenCompare: () -> Unit,
    onOpenCreateLoadout: () -> Unit,
    onOpenImportLoadout: () -> Unit,
    onOpenBuildDetail: (String) -> Unit,
    savedBlueprints: List<SavedWeaponBlueprint>,
    onOpenVault: () -> Unit,
    onOpenTrustSheet: () -> Unit,
    unmeasuredScore: MetaScoreResult,
    onShowMessage: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val haptic = LocalHapticFeedback.current
    val clipboard = LocalClipboard.current
    val resources = LocalResources.current
    val coroutineScope = rememberCoroutineScope()

    val partitioned = remember(catalogData.builds, selectedRole, sourceFilter) {
        partitionBuilds(
            builds = catalogData.builds,
            role = selectedRole,
            sourceFilter = sourceFilter,
        )
    }
    val metaReadyVaultCount = remember(savedBlueprints, catalogData.builds) {
        savedBlueprints.count { blueprint ->
            val ref = findTopMetaReferenceForWeapon(blueprint.baseWeaponId, catalogData.builds)
            BlueprintMetaEvaluator.evaluate(blueprint, ref).verdict == BlueprintMetaVerdict.META_READY
        }
    }
    val selectedRoleLabel = stringResource(selectedRole.labelRes)

    val copyExportCode: (MetaBuildItem) -> Unit = { build ->
        val payload = LoadoutExportCodec.buildShareText(build)
        coroutineScope.launch {
            clipboard.setClipEntry(
                ClipEntry(ClipData.newPlainText("ZonePulse Loadout ${build.label}", payload)),
            )
            onShowMessage(resources.getString(R.string.meta_export_copied))
        }
    }

    LazyColumn(
        state = listState,
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            horizontal = TacticalSpacing.screenHorizontal,
            vertical = 10.dp,
        ),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        // 1. Loadout Control & Action Card (+ Loadout, Import, Compare, Vault, ZP Score)
        item(key = "loadouts_controls") {
            TacticalCard(bracketColor = ZonePulseColors.amber.copy(alpha = 0.7f)) {
                TacticalCardHeader(
                    title = stringResource(R.string.arsenal_builds_kicker),
                    titleColor = ZonePulseColors.amber,
                ) {
                    StatusPill(
                        text = if (partitioned.roleFilteredCount == 0) {
                            stringResource(R.string.meta_builds_count_zero)
                        } else {
                            pluralStringResource(
                                R.plurals.meta_builds_count_active,
                                partitioned.roleFilteredCount,
                                partitioned.roleFilteredCount,
                            )
                        },
                        containerColor = if (partitioned.roleFilteredCount == 0) ZonePulseColors.raised else TacticalPalette.signalTint,
                        borderColor = if (partitioned.roleFilteredCount == 0) ZonePulseColors.borderStrong else TacticalPalette.signalBorder,
                        contentColor = if (partitioned.roleFilteredCount == 0) ZonePulseColors.muted else ZonePulseColors.signal,
                    )
                }

                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = stringResource(
                        R.string.meta_builds_mode_status,
                        selectedMode.label,
                        selectedRoleLabel,
                    ),
                    style = TacticalType.telemetry,
                    color = ZonePulseColors.amber,
                )

                Spacer(modifier = Modifier.height(10.dp))

                // Responsive FlowRow actions (never clipped on narrow 320dp screens)
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    if (canCreateOrImport) {
                        FilledTonalButton(
                            onClick = {
                                performTacticalHaptic(haptic)
                                onOpenCreateLoadout()
                            },
                            shape = TacticalShapes.innerTile,
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                            colors = ButtonDefaults.filledTonalButtonColors(
                                containerColor = TacticalPalette.amberTint,
                                contentColor = ZonePulseColors.amber,
                            ),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Add,
                                contentDescription = null,
                                modifier = Modifier.size(15.dp),
                            )
                            Spacer(modifier = Modifier.size(4.dp))
                            Text(
                                text = stringResource(R.string.meta_build_create_btn),
                                style = TacticalType.kicker.copy(fontSize = 10.sp),
                                maxLines = 1,
                                softWrap = false,
                            )
                        }
                        FilledTonalButton(
                            onClick = {
                                performTacticalHaptic(haptic)
                                onOpenImportLoadout()
                            },
                            shape = TacticalShapes.innerTile,
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                            colors = ButtonDefaults.filledTonalButtonColors(
                                containerColor = ZonePulseColors.raised,
                                contentColor = ZonePulseColors.text,
                            ),
                        ) {
                            Text(
                                text = stringResource(R.string.meta_import_btn),
                                style = TacticalType.kicker.copy(fontSize = 10.sp),
                                maxLines = 1,
                                softWrap = false,
                            )
                        }
                    }

                    if (catalogData.builds.size >= 2 || activeCompareIds.isNotEmpty()) {
                        val isReadyToCompare = activeCompareIds.size == 2
                        FilledTonalButton(
                            onClick = {
                                performTacticalHaptic(haptic)
                                onOpenCompare()
                            },
                            shape = TacticalShapes.innerTile,
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                            colors = ButtonDefaults.filledTonalButtonColors(
                                containerColor = if (isReadyToCompare) TacticalPalette.amberTint else ZonePulseColors.raised,
                                contentColor = if (isReadyToCompare) ZonePulseColors.amber else ZonePulseColors.muted,
                            ),
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.CompareArrows,
                                contentDescription = null,
                                modifier = Modifier.size(15.dp),
                            )
                            Spacer(modifier = Modifier.size(4.dp))
                            Text(
                                text = stringResource(
                                    if (isReadyToCompare) R.string.meta_compare_open_btn
                                    else R.string.meta_compare_btn,
                                    activeCompareIds.size,
                                ).uppercase(),
                                style = TacticalType.kicker.copy(fontSize = 10.sp),
                                maxLines = 1,
                                softWrap = false,
                            )
                        }
                    }

                    TextButton(
                        onClick = {
                            performTacticalHaptic(haptic)
                            onOpenTrustSheet()
                        },
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Info,
                            contentDescription = null,
                            tint = ZonePulseColors.amber,
                            modifier = Modifier.size(15.dp),
                        )
                        Spacer(modifier = Modifier.size(4.dp))
                        Text(
                            text = if (unmeasuredScore.score != null) {
                                "ZP Score: ${unmeasuredScore.score}"
                            } else {
                                stringResource(R.string.meta_score_why_btn)
                            },
                            style = TacticalType.kicker.copy(fontSize = 10.sp),
                            color = ZonePulseColors.amber,
                            maxLines = 1,
                            softWrap = false,
                        )
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                // Source Filter Chips: Alle / Eigene / Offiziell
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    LoadoutFilterChip(
                        selected = sourceFilter == LoadoutSourceFilter.ALL,
                        label = stringResource(R.string.meta_loadouts_filter_all, partitioned.roleFilteredCount),
                        onClick = { onSelectSourceFilter(LoadoutSourceFilter.ALL) },
                    )
                    LoadoutFilterChip(
                        selected = sourceFilter == LoadoutSourceFilter.CUSTOM,
                        label = stringResource(R.string.meta_loadouts_filter_custom, partitioned.customBuilds.size),
                        onClick = { onSelectSourceFilter(LoadoutSourceFilter.CUSTOM) },
                    )
                    LoadoutFilterChip(
                        selected = sourceFilter == LoadoutSourceFilter.OFFICIAL,
                        label = stringResource(R.string.meta_loadouts_filter_official, partitioned.officialBuilds.size),
                        onClick = { onSelectSourceFilter(LoadoutSourceFilter.OFFICIAL) },
                    )
                }
            }
        }

        // 2. Bauplan-Tresor Quick Access Card
        item(key = "loadouts_vault_card") {
            Surface(
                onClick = {
                    performTacticalHaptic(haptic)
                    onOpenVault()
                },
                modifier = Modifier.fillMaxWidth(),
                shape = TacticalShapes.innerTile,
                color = if (savedBlueprints.isNotEmpty()) TacticalPalette.goldTint else ZonePulseColors.surface,
                border = BorderStroke(
                    1.dp,
                    if (savedBlueprints.isNotEmpty()) TacticalPalette.goldBorder else ZonePulseColors.borderStrong,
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
                        imageVector = Icons.Rounded.Inventory2,
                        contentDescription = null,
                        tint = ZonePulseColors.gold,
                        modifier = Modifier.size(20.dp),
                    )
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.arsenal_vault_btn, savedBlueprints.size),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = ZonePulseColors.text,
                        )
                        Text(
                            text = stringResource(
                                R.string.meta_loadouts_vault_card_desc,
                                savedBlueprints.size,
                                metaReadyVaultCount,
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = ZonePulseColors.muted,
                        )
                    }
                    StatusPill(
                        text = stringResource(R.string.meta_loadouts_vault_open_btn),
                        containerColor = ZonePulseColors.surface,
                        borderColor = TacticalPalette.goldBorder,
                        contentColor = ZonePulseColors.gold,
                    )
                }
            }
        }

        // 3. Loadout Groups / Empty States
        if (partitioned.filteredBuilds.isEmpty()) {
            item(key = "loadouts_empty") {
                TacticalCard(borderColor = ZonePulseColors.border) {
                    EmptyIntelState(
                        icon = Icons.Rounded.Construction,
                        title = stringResource(R.string.meta_build_empty_custom_title),
                        badgeText = stringResource(R.string.arsenal_builds_empty_badge),
                        description = when (sourceFilter) {
                            LoadoutSourceFilter.CUSTOM -> stringResource(R.string.meta_loadouts_empty_custom_filter)
                            LoadoutSourceFilter.OFFICIAL -> stringResource(R.string.meta_loadouts_empty_official_filter)
                            LoadoutSourceFilter.ALL -> stringResource(
                                R.string.meta_build_empty_custom_desc,
                                selectedMode.label,
                                selectedRoleLabel,
                            )
                        },
                        accentColor = ZonePulseColors.gold,
                    )
                    if (canCreateOrImport && sourceFilter != LoadoutSourceFilter.OFFICIAL) {
                        Spacer(modifier = Modifier.height(10.dp))
                        Button(
                            onClick = {
                                performTacticalHaptic(haptic)
                                onOpenCreateLoadout()
                            },
                            modifier = Modifier.fillMaxWidth(),
                            shape = TacticalShapes.innerTile,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = ZonePulseColors.amber,
                                contentColor = ZonePulseColors.background,
                            ),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Add,
                                contentDescription = null,
                                modifier = Modifier.size(17.dp),
                            )
                            Spacer(modifier = Modifier.size(6.dp))
                            Text(
                                text = stringResource(R.string.meta_build_create_first_btn),
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    }
                }
            }
        } else {
            val showCustomSection =
                (sourceFilter == LoadoutSourceFilter.ALL || sourceFilter == LoadoutSourceFilter.CUSTOM) &&
                    partitioned.customBuilds.isNotEmpty()
            val showOfficialSection =
                (sourceFilter == LoadoutSourceFilter.ALL || sourceFilter == LoadoutSourceFilter.OFFICIAL) &&
                    partitioned.officialBuilds.isNotEmpty()

            if (showCustomSection) {
                item(key = "group_custom_header") {
                    Text(
                        text = stringResource(
                            R.string.meta_loadouts_group_custom,
                            partitioned.customBuilds.size,
                        ),
                        style = TacticalType.kicker,
                        color = ZonePulseColors.amber,
                        modifier = Modifier.padding(top = 4.dp),
                    )
                }
                items(partitioned.customBuilds, key = { it.id }) { build ->
                    LoadoutCatalogCard(
                        build = build,
                        isFavorite = build.id in favoriteBuildIds,
                        onToggleFavorite = { onToggleFavoriteBuild(build.id) },
                        canCompare = catalogData.builds.size >= 2,
                        isSelectedForCompare = build.id in activeCompareIds,
                        onToggleCompare = { onToggleCompareBuild(build.id) },
                        onCopyExport = { copyExportCode(build) },
                        onClick = { onOpenBuildDetail(build.id) },
                    )
                }
            }

            if (showOfficialSection) {
                item(key = "group_official_header") {
                    Text(
                        text = stringResource(
                            R.string.meta_loadouts_group_official,
                            partitioned.officialBuilds.size,
                        ),
                        style = TacticalType.kicker,
                        color = ZonePulseColors.signal,
                        modifier = Modifier.padding(top = 4.dp),
                    )
                }
                items(partitioned.officialBuilds, key = { it.id }) { build ->
                    LoadoutCatalogCard(
                        build = build,
                        isFavorite = build.id in favoriteBuildIds,
                        onToggleFavorite = { onToggleFavoriteBuild(build.id) },
                        canCompare = catalogData.builds.size >= 2,
                        isSelectedForCompare = build.id in activeCompareIds,
                        onToggleCompare = { onToggleCompareBuild(build.id) },
                        onCopyExport = { copyExportCode(build) },
                        onClick = { onOpenBuildDetail(build.id) },
                    )
                }
            }
        }
    }
}

@Composable
private fun LoadoutFilterChip(
    selected: Boolean,
    label: String,
    onClick: () -> Unit,
) {
    FilterChip(
        selected = selected,
        onClick = onClick,
        shape = TacticalShapes.innerTile,
        label = {
            Text(
                text = label,
                maxLines = 1,
                softWrap = false,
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
            selected = selected,
            borderColor = ZonePulseColors.border,
            selectedBorderColor = TacticalPalette.amberBorder,
        ),
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun LoadoutCatalogCard(
    build: MetaBuildItem,
    isFavorite: Boolean,
    onToggleFavorite: () -> Unit,
    canCompare: Boolean,
    isSelectedForCompare: Boolean,
    onToggleCompare: () -> Unit,
    onCopyExport: () -> Unit,
    onClick: () -> Unit,
) {
    val haptic = LocalHapticFeedback.current
    val evidenceRes = when (build.evidenceType.uppercase()) {
        "USER_CUSTOM" -> R.string.meta_build_evidence_custom
        "MEASURED" -> R.string.meta_build_evidence_measured
        "OFFICIAL" -> R.string.meta_build_evidence_official
        "COMMUNITY" -> R.string.meta_build_evidence_community
        else -> R.string.meta_build_evidence_editorial
    }
    val scoreText = build.scoreResult.score?.toString() ?: "—"
    val slotCountText = pluralStringResource(
        R.plurals.meta_build_slots_count,
        build.attachments.size,
        build.attachments.size,
    )

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(TacticalShapes.innerTile)
            .clickable {
                performTacticalHaptic(haptic)
                onClick()
            },
        shape = TacticalShapes.innerTile,
        color = ZonePulseColors.surface,
        border = BorderStroke(
            1.dp,
            when {
                isSelectedForCompare -> ZonePulseColors.amber
                isFavorite -> TacticalPalette.goldBorder
                build.status == "STALE" -> TacticalPalette.goldBorder
                else -> TacticalPalette.amberBorder
            },
        ),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.Top,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "${build.weaponName} · ${build.label}",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = ZonePulseColors.text,
                    )
                    Text(
                        text = "${build.weaponClass} · ${stringResource(build.roleFilter.labelRes)} · $slotCountText · ${stringResource(evidenceRes)}",
                        style = TacticalType.telemetry.copy(fontSize = 10.5.sp),
                        color = ZonePulseColors.muted,
                    )
                }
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
                    Icon(
                        imageVector = if (isFavorite) Icons.Rounded.Star else Icons.Rounded.StarBorder,
                        contentDescription = stringResource(R.string.meta_build_favorite_cd, build.label),
                        tint = if (isFavorite) TacticalPalette.apexGold else ZonePulseColors.muted,
                        modifier = Modifier
                            .padding(6.dp)
                            .size(16.dp),
                    )
                }
            }

            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                StatusPill(
                    text = stringResource(R.string.meta_top5_score_badge, scoreText),
                    containerColor = ZonePulseColors.raised,
                    borderColor = if (build.scoreResult.score != null) TacticalPalette.signalBorder else ZonePulseColors.border,
                    contentColor = if (build.scoreResult.score != null) ZonePulseColors.signal else ZonePulseColors.muted,
                )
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
                if (build.hasApexAttachment) {
                    StatusPill(
                        text = stringResource(R.string.meta_weapon_apex_tag),
                        containerColor = TacticalPalette.goldTint,
                        borderColor = TacticalPalette.goldBorder,
                        contentColor = ZonePulseColors.gold,
                    )
                }
            }

            HorizontalDivider(color = ZonePulseColors.border)

            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (canCompare) {
                        FilterChip(
                            selected = isSelectedForCompare,
                            onClick = {
                                performTacticalHaptic(haptic)
                                onToggleCompare()
                            },
                            shape = TacticalShapes.innerTile,
                            leadingIcon = if (isSelectedForCompare) {
                                {
                                    Icon(
                                        imageVector = Icons.Rounded.Check,
                                        contentDescription = null,
                                        modifier = Modifier.size(14.dp),
                                    )
                                }
                            } else {
                                null
                            },
                            label = {
                                Text(
                                    text = stringResource(
                                        if (isSelectedForCompare) R.string.meta_build_compare_selected
                                        else R.string.meta_build_compare_add,
                                    ),
                                    style = TacticalType.kicker.copy(fontSize = 9.5.sp),
                                    maxLines = 1,
                                    softWrap = false,
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                containerColor = ZonePulseColors.raised,
                                labelColor = ZonePulseColors.muted,
                                selectedContainerColor = TacticalPalette.amberTint,
                                selectedLabelColor = ZonePulseColors.amber,
                                selectedLeadingIconColor = ZonePulseColors.amber,
                            ),
                            border = FilterChipDefaults.filterChipBorder(
                                enabled = true,
                                selected = isSelectedForCompare,
                                borderColor = ZonePulseColors.borderStrong,
                                selectedBorderColor = TacticalPalette.amberBorder,
                            ),
                        )
                    }

                    Surface(
                        onClick = {
                            performTacticalHaptic(haptic)
                            onCopyExport()
                        },
                        shape = TacticalShapes.innerTile,
                        color = ZonePulseColors.raised,
                        border = BorderStroke(1.dp, BrandColors.primaryBorder),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.ContentCopy,
                                contentDescription = null,
                                tint = BrandColors.primary,
                                modifier = Modifier.size(13.dp),
                            )
                            Text(
                                text = stringResource(R.string.meta_loadouts_export_code_btn),
                                style = TacticalType.kicker.copy(fontSize = 9.5.sp),
                                color = BrandColors.primary,
                                maxLines = 1,
                                softWrap = false,
                            )
                        }
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                    modifier = Modifier.align(Alignment.CenterVertically),
                ) {
                    Text(
                        text = stringResource(R.string.meta_build_tap_details),
                        style = TacticalType.kicker.copy(fontSize = 10.sp),
                        color = ZonePulseColors.amber,
                        maxLines = 1,
                        softWrap = false,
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
}
