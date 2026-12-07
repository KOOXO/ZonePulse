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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Clear
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarBorder
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zonepulse.app.R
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

@Composable
internal fun MetaWeaponsSection(
    listState: LazyListState,
    catalogData: MetaCatalogUiData,
    selectedRole: MetaRoleFilter,
    searchQuery: String,
    onSearchQueryChange: (String) -> Unit,
    trendFilter: WeaponTrendFilter,
    onSelectTrendFilter: (WeaponTrendFilter) -> Unit,
    onResetFilters: () -> Unit,
    watchedWeaponIds: Set<String>,
    onToggleWatchedWeapon: (String) -> Unit,
    weaponPulseVotes: Map<String, Int>,
    onSetWeaponPulseVote: (String, Int) -> Unit,
    weaponComments: Map<String, List<CommunityComment>>,
    onOpenWeaponDossier: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val roleFilteredWeapons = remember(catalogData.weapons, selectedRole) {
        if (selectedRole == MetaRoleFilter.ALL) {
            catalogData.weapons
        } else {
            catalogData.weapons.filter { it.defaultRole == selectedRole }
        }
    }
    val counts = remember(roleFilteredWeapons) {
        computeWeaponTrendCounts(roleFilteredWeapons)
    }
    val visibleWeapons = remember(catalogData.weapons, selectedRole, trendFilter, searchQuery) {
        filterWeapons(
            weapons = catalogData.weapons,
            role = selectedRole,
            trendFilter = trendFilter,
            searchQuery = searchQuery,
        )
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
        // Header + Search + Trend Filters
        item(key = "weapons_filter_header") {
            TacticalCard(
                borderColor = ZonePulseColors.borderStrong,
                bracketColor = ZonePulseColors.amber.copy(alpha = 0.6f),
            ) {
                TacticalCardHeader(
                    title = stringResource(R.string.meta_weapons_kicker),
                    titleColor = ZonePulseColors.amber,
                ) {
                    StatusPill(
                        text = "${visibleWeapons.size} / ${catalogData.verifiedWeaponCount}",
                        containerColor = ZonePulseColors.raised,
                        borderColor = ZonePulseColors.borderStrong,
                        contentColor = ZonePulseColors.muted,
                    )
                }

                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = stringResource(R.string.meta_weapons_title, roleFilteredWeapons.size),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = ZonePulseColors.text,
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = stringResource(R.string.meta_weapons_subtitle),
                    style = MaterialTheme.typography.bodySmall,
                    color = ZonePulseColors.muted,
                )

                Spacer(modifier = Modifier.height(10.dp))

                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = onSearchQueryChange,
                    placeholder = {
                        Text(
                            text = stringResource(R.string.meta_weapons_search_placeholder),
                            style = MaterialTheme.typography.bodySmall,
                            color = ZonePulseColors.muted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Rounded.Search,
                            contentDescription = null,
                            tint = ZonePulseColors.amber,
                            modifier = Modifier.size(18.dp),
                        )
                    },
                    trailingIcon = {
                        if (searchQuery.isNotEmpty()) {
                            IconButton(onClick = { onSearchQueryChange("") }) {
                                Icon(
                                    imageVector = Icons.Rounded.Clear,
                                    contentDescription = stringResource(R.string.intel_clear_search),
                                    tint = ZonePulseColors.muted,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        }
                    },
                    singleLine = true,
                    shape = TacticalShapes.innerTile,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = ZonePulseColors.raised,
                        unfocusedContainerColor = ZonePulseColors.raised,
                        focusedBorderColor = TacticalPalette.amberBorder,
                        unfocusedBorderColor = ZonePulseColors.border,
                        focusedTextColor = ZonePulseColors.text,
                        unfocusedTextColor = ZonePulseColors.text,
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp),
                )

                Spacer(modifier = Modifier.height(10.dp))

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    WeaponCatalogTrendChip(
                        selected = trendFilter == WeaponTrendFilter.ALL,
                        label = stringResource(R.string.meta_weapons_filter_all, counts.all),
                        selectedColor = ZonePulseColors.amber,
                        selectedContainer = TacticalPalette.amberTint,
                        selectedBorder = TacticalPalette.amberBorder,
                        onClick = { onSelectTrendFilter(WeaponTrendFilter.ALL) },
                    )
                    WeaponCatalogTrendChip(
                        selected = trendFilter == WeaponTrendFilter.BUFFS,
                        label = stringResource(R.string.meta_weapons_filter_buffs, counts.buffs),
                        selectedColor = ZonePulseColors.signal,
                        selectedContainer = TacticalPalette.signalTint,
                        selectedBorder = TacticalPalette.signalBorder,
                        onClick = { onSelectTrendFilter(WeaponTrendFilter.BUFFS) },
                    )
                    WeaponCatalogTrendChip(
                        selected = trendFilter == WeaponTrendFilter.NERFS,
                        label = stringResource(R.string.meta_weapons_filter_nerfs, counts.nerfs),
                        selectedColor = ZonePulseColors.danger,
                        selectedContainer = TacticalPalette.dangerTint,
                        selectedBorder = TacticalPalette.dangerBorder,
                        onClick = { onSelectTrendFilter(WeaponTrendFilter.NERFS) },
                    )
                    WeaponCatalogTrendChip(
                        selected = trendFilter == WeaponTrendFilter.STABLE,
                        label = stringResource(R.string.meta_weapons_filter_stable, counts.stable),
                        selectedColor = BrandColors.primary,
                        selectedContainer = BrandColors.primaryTint,
                        selectedBorder = BrandColors.primaryBorder,
                        onClick = { onSelectTrendFilter(WeaponTrendFilter.STABLE) },
                    )
                    WeaponCatalogTrendChip(
                        selected = trendFilter == WeaponTrendFilter.APEX,
                        label = stringResource(R.string.meta_weapons_filter_apex, counts.apex),
                        selectedColor = ZonePulseColors.gold,
                        selectedContainer = TacticalPalette.goldTint,
                        selectedBorder = TacticalPalette.goldBorder,
                        onClick = { onSelectTrendFilter(WeaponTrendFilter.APEX) },
                    )
                }
            }
        }

        if (visibleWeapons.isEmpty()) {
            item(key = "weapons_empty_state") {
                TacticalCard(borderColor = ZonePulseColors.border) {
                    EmptyIntelState(
                        icon = Icons.Rounded.Search,
                        title = stringResource(R.string.meta_weapons_empty_filter),
                        badgeText = "0 / ${catalogData.verifiedWeaponCount}",
                        description = stringResource(R.string.meta_weapons_subtitle),
                        accentColor = ZonePulseColors.amber,
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    OutlinedButton(
                        onClick = onResetFilters,
                        shape = TacticalShapes.innerTile,
                        border = BorderStroke(1.dp, TacticalPalette.amberBorder),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = stringResource(R.string.meta_weapons_reset_filters_btn),
                            color = ZonePulseColors.amber,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                }
            }
        } else {
            items(visibleWeapons, key = { it.id }) { weapon ->
                CompactWeaponCatalogCard(
                    weapon = weapon,
                    isWatched = weapon.id in watchedWeaponIds,
                    onToggleWatched = { onToggleWatchedWeapon(weapon.id) },
                    userPulseVotes = weaponPulseVotes,
                    onSetPulseVote = { vote -> onSetWeaponPulseVote(weapon.id, vote) },
                    commentCount = weaponComments[weapon.id].orEmpty().size,
                    onClick = { onOpenWeaponDossier(weapon.id) },
                )
            }
        }
    }
}

@Composable
private fun WeaponCatalogTrendChip(
    selected: Boolean,
    label: String,
    selectedColor: Color,
    selectedContainer: Color,
    selectedBorder: Color,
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
            selectedContainerColor = selectedContainer,
            selectedLabelColor = selectedColor,
        ),
        border = FilterChipDefaults.filterChipBorder(
            enabled = true,
            selected = selected,
            borderColor = ZonePulseColors.border,
            selectedBorderColor = selectedBorder,
        ),
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CompactWeaponCatalogCard(
    weapon: MetaWeaponItem,
    isWatched: Boolean,
    onToggleWatched: () -> Unit,
    userPulseVotes: Map<String, Int>,
    onSetPulseVote: (Int) -> Unit,
    commentCount: Int,
    onClick: () -> Unit,
) {
    val haptic = LocalHapticFeedback.current
    val latestPatch = weapon.latestPatchChange
    val hasApex = weapon.compatibleApex.isNotEmpty()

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
            if (isWatched || hasApex) TacticalPalette.goldBorder else ZonePulseColors.borderStrong,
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
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                WeaponClassSilhouette(
                    weaponClass = weapon.weaponClass,
                    accentColor = if (hasApex) TacticalPalette.apexGold else ZonePulseColors.amber,
                    showGrid = false,
                    modifier = Modifier
                        .width(54.dp)
                        .height(28.dp),
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = weapon.name,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = ZonePulseColors.text,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = "${weapon.weaponClass} · ${stringResource(weapon.defaultRole.labelRes)}",
                        style = TacticalType.telemetry.copy(fontSize = 10.5.sp),
                        color = ZonePulseColors.muted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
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
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = if (isWatched) Icons.Rounded.Star else Icons.Rounded.StarBorder,
                            contentDescription = stringResource(R.string.meta_watch_cd, weapon.name),
                            tint = if (isWatched) TacticalPalette.apexGold else ZonePulseColors.muted,
                            modifier = Modifier.size(14.dp),
                        )
                        Text(
                            text = stringResource(
                                if (isWatched) R.string.meta_watching_btn else R.string.meta_watch_btn,
                            ),
                            style = TacticalType.kicker.copy(fontSize = 9.sp),
                            color = if (isWatched) TacticalPalette.apexGold else ZonePulseColors.muted,
                            maxLines = 1,
                            softWrap = false,
                        )
                    }
                }
            }

            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                if (latestPatch != null) {
                    PatchTypeBadge(changeType = latestPatch.changeType)
                } else {
                    StatusPill(
                        text = stringResource(R.string.meta_weapon_status_stable),
                        containerColor = ZonePulseColors.raised,
                        borderColor = ZonePulseColors.borderStrong,
                        contentColor = ZonePulseColors.muted,
                    )
                }
                if (hasApex) {
                    StatusPill(
                        text = stringResource(R.string.meta_apex_conversion_badge),
                        containerColor = TacticalPalette.goldTint,
                        borderColor = TacticalPalette.goldBorder,
                        contentColor = TacticalPalette.apexGold,
                        icon = Icons.Rounded.Bolt,
                    )
                }
                if (commentCount > 0) {
                    StatusPill(
                        text = stringResource(R.string.meta_weapon_comments_count, commentCount),
                        containerColor = BrandColors.primaryTint,
                        borderColor = BrandColors.primaryBorder,
                        contentColor = BrandColors.primary,
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                CommunityPulseBar(
                    weaponId = weapon.id,
                    weaponName = weapon.name,
                    userVotes = userPulseVotes,
                    onSetVote = onSetPulseVote,
                    compact = true,
                    modifier = Modifier.weight(1f),
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Text(
                        text = stringResource(R.string.meta_weapon_tap_dossier),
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
