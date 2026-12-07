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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.CompareArrows
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.automirrored.rounded.TrendingDown
import androidx.compose.material.icons.automirrored.rounded.TrendingUp
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Construction
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Newspaper
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zonepulse.app.R
import com.zonepulse.app.arsenal.MetaScoreInputs
import com.zonepulse.app.arsenal.TrustLevel
import com.zonepulse.app.arsenal.evaluateMetaScore
import com.zonepulse.app.data.GameMode
import com.zonepulse.app.data.sync.CatalogSyncStatus
import com.zonepulse.app.ui.components.EmptyIntelState
import com.zonepulse.app.ui.components.SourceStampRow
import com.zonepulse.app.ui.components.StatusPill
import com.zonepulse.app.ui.components.TacticalCard
import com.zonepulse.app.ui.components.TacticalCardHeader
import com.zonepulse.app.ui.theme.TacticalPalette
import com.zonepulse.app.ui.theme.TacticalShapes
import com.zonepulse.app.ui.theme.TacticalSpacing
import com.zonepulse.app.ui.theme.TacticalType
import com.zonepulse.app.ui.theme.ZonePulseColors
import com.zonepulse.app.ui.theme.ZonePulseTheme
import kotlinx.coroutines.launch

private enum class WeaponTrendFilter {
    ALL,
    BUFFS,
    NERFS,
    APEX,
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ArsenalScreen(
    modifier: Modifier = Modifier,
    selectedMode: GameMode = GameMode.BattleRoyale,
    onSelectMode: (GameMode) -> Unit = {},
) {
    val repository = rememberMetaCatalogRepository()
    val catalogData = rememberMetaCatalogData(selectedMode, repository)
    val coroutineScope = rememberCoroutineScope()

    var selectedRole by rememberSaveable { mutableStateOf(MetaRoleFilter.ALL) }
    var weaponTrendFilter by rememberSaveable { mutableStateOf(WeaponTrendFilter.ALL) }
    var onlySlotBlocks by rememberSaveable { mutableStateOf(false) }
    var onlyWeaponPatches by rememberSaveable { mutableStateOf(false) }
    var expandAllPatches by rememberSaveable { mutableStateOf(false) }
    var showTrustSheet by rememberSaveable { mutableStateOf(false) }
    var selectedApexId by rememberSaveable { mutableStateOf<String?>(null) }
    var selectedBuildId by rememberSaveable { mutableStateOf<String?>(null) }
    var selectedWeaponId by rememberSaveable { mutableStateOf<String?>(null) }
    var showBuildEditor by rememberSaveable { mutableStateOf(false) }
    var editorInitialWeaponId by rememberSaveable { mutableStateOf<String?>(null) }
    var editingBuildId by rememberSaveable { mutableStateOf<String?>(null) }
    var templateBuildForEditor by remember { mutableStateOf<MetaBuildItem?>(null) }
    var isSavingBuild by remember { mutableStateOf(false) }
    var compareBuildIds by rememberSaveable { mutableStateOf<List<String>>(emptyList()) }
    var showCompareSheet by rememberSaveable { mutableStateOf(false) }
    var showImportSheet by rememberSaveable { mutableStateOf(false) }

    val unmeasuredScore = remember {
        evaluateMetaScore(
            inputs = MetaScoreInputs(
                damagePressure = null,
                control = null,
                handling = null,
                magazineUptime = null,
                roleFit = null,
            ),
            trustLevel = TrustLevel.NONE,
            scenario = null,
        )
    }

    val visibleBuilds = remember(catalogData.builds, selectedRole) {
        if (selectedRole == MetaRoleFilter.ALL) {
            catalogData.builds
        } else {
            catalogData.builds.filter { it.roleFilter == selectedRole }
        }
    }

    val roleFilteredWeapons = remember(catalogData.weapons, selectedRole) {
        if (selectedRole == MetaRoleFilter.ALL) {
            catalogData.weapons
        } else {
            catalogData.weapons.filter { it.defaultRole == selectedRole }
        }
    }
    val buffWeaponCount = remember(roleFilteredWeapons) {
        roleFilteredWeapons.count { it.latestPatchChange?.changeType.equals("BUFF", ignoreCase = true) }
    }
    val nerfWeaponCount = remember(roleFilteredWeapons) {
        roleFilteredWeapons.count { it.latestPatchChange?.changeType.equals("NERF", ignoreCase = true) }
    }
    val apexWeaponCount = remember(roleFilteredWeapons) {
        roleFilteredWeapons.count { it.compatibleApex.isNotEmpty() }
    }
    val visibleWeapons = remember(roleFilteredWeapons, weaponTrendFilter) {
        when (weaponTrendFilter) {
            WeaponTrendFilter.ALL -> roleFilteredWeapons
            WeaponTrendFilter.BUFFS -> roleFilteredWeapons.filter {
                it.latestPatchChange?.changeType.equals("BUFF", ignoreCase = true)
            }
            WeaponTrendFilter.NERFS -> roleFilteredWeapons.filter {
                it.latestPatchChange?.changeType.equals("NERF", ignoreCase = true)
            }
            WeaponTrendFilter.APEX -> roleFilteredWeapons.filter {
                it.compatibleApex.isNotEmpty()
            }
        }
    }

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
    val selectedApexItem = remember(catalogData.apexItems, selectedApexId) {
        catalogData.apexItems.firstOrNull { it.id == selectedApexId }
    }
    val selectedBuildItem = remember(catalogData.builds, selectedBuildId) {
        catalogData.builds.firstOrNull { it.id == selectedBuildId }
    }
    val selectedWeaponItem = remember(catalogData.weapons, selectedWeaponId) {
        catalogData.weapons.firstOrNull { it.id == selectedWeaponId }
    }
    val editingBuildItem = remember(catalogData.builds, editingBuildId) {
        catalogData.builds.firstOrNull { it.id == editingBuildId }
    }
    val activeCompareIds = remember(compareBuildIds, catalogData.builds) {
        val validIds = catalogData.builds.mapTo(mutableSetOf(), MetaBuildItem::id)
        compareBuildIds.filter { it in validIds }.take(2)
    }
    val compareBuildA = remember(catalogData.builds, activeCompareIds) {
        activeCompareIds.getOrNull(0)?.let { id -> catalogData.builds.firstOrNull { it.id == id } }
    }
    val compareBuildB = remember(catalogData.builds, activeCompareIds) {
        activeCompareIds.getOrNull(1)?.let { id -> catalogData.builds.firstOrNull { it.id == id } }
    }

    val selectedRoleLabel = stringResource(selectedRole.labelRes)
    val dataDate = catalogData.latestCheckedAt?.takeIf { it.isNotBlank() }
        ?: stringResource(R.string.meta_data_date_unknown)

    val toggleCompareBuild: (String) -> Unit = { buildId ->
        compareBuildIds = when {
            buildId in activeCompareIds -> activeCompareIds - buildId
            activeCompareIds.size >= 2 -> listOf(activeCompareIds[1], buildId)
            else -> activeCompareIds + buildId
        }
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            horizontal = TacticalSpacing.screenHorizontal,
            vertical = 12.dp,
        ),
        verticalArrangement = Arrangement.spacedBy(TacticalSpacing.sectionGap),
    ) {
        // 1. Compact Meta header + Compare trigger + Trust & Sources trigger
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.meta_header_title),
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold,
                            color = ZonePulseColors.text,
                        )
                        Text(
                            text = stringResource(R.string.meta_header_subtitle),
                            style = MaterialTheme.typography.bodySmall,
                            color = ZonePulseColors.muted,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (activeCompareIds.isNotEmpty()) {
                            FilledTonalButton(
                                onClick = {
                                    if (activeCompareIds.size == 2) {
                                        showCompareSheet = true
                                    }
                                },
                                enabled = activeCompareIds.size == 2,
                                shape = TacticalShapes.innerTile,
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                colors = ButtonDefaults.filledTonalButtonColors(
                                    containerColor = TacticalPalette.amberTint,
                                    contentColor = ZonePulseColors.amber,
                                    disabledContainerColor = ZonePulseColors.raised,
                                    disabledContentColor = ZonePulseColors.muted,
                                ),
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.CompareArrows,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp),
                                )
                                Spacer(modifier = Modifier.size(4.dp))
                                Text(
                                    text = if (activeCompareIds.size == 2) {
                                        stringResource(R.string.meta_compare_open_btn)
                                    } else {
                                        stringResource(R.string.meta_compare_btn, activeCompareIds.size)
                                    },
                                    style = TacticalType.kicker.copy(fontSize = 10.sp),
                                    maxLines = 1,
                                )
                            }
                        }
                        IconButton(
                            onClick = { showTrustSheet = true },
                            modifier = Modifier.size(48.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.VerifiedUser,
                                contentDescription = stringResource(R.string.meta_trust_btn),
                                tint = ZonePulseColors.amber,
                            )
                        }
                    }
                }

                // 2. Mode selector (Battle Royale | Resurgence | DMZ)
                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    GameMode.entries.forEachIndexed { index, mode ->
                        val selected = mode == selectedMode
                        SegmentedButton(
                            selected = selected,
                            onClick = { onSelectMode(mode) },
                            shape = SegmentedButtonDefaults.itemShape(
                                index = index,
                                count = GameMode.entries.size,
                                baseShape = TacticalShapes.innerTile,
                            ),
                            colors = SegmentedButtonDefaults.colors(
                                activeContainerColor = TacticalPalette.amberTint,
                                activeContentColor = ZonePulseColors.amber,
                                activeBorderColor = TacticalPalette.amberBorder,
                                inactiveContainerColor = ZonePulseColors.surface,
                                inactiveContentColor = ZonePulseColors.muted,
                                inactiveBorderColor = ZonePulseColors.border,
                            ),
                            icon = {},
                        ) {
                            Text(
                                text = mode.label,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                            )
                        }
                    }
                }

                // 3. Single-line local patch / cache status bar
                Surface(
                    shape = TacticalShapes.innerTile,
                    color = ZonePulseColors.surface,
                    border = BorderStroke(1.dp, ZonePulseColors.border),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Storage,
                            contentDescription = null,
                            tint = ZonePulseColors.gold,
                            modifier = Modifier.size(14.dp),
                        )
                        val isAutoSync = catalogData.syncSnapshot?.status == CatalogSyncStatus.UPDATED ||
                            catalogData.syncSnapshot?.status == CatalogSyncStatus.UP_TO_DATE
                        val syncText = stringResource(
                            if (isAutoSync) R.string.meta_sync_status_auto
                            else R.string.meta_sync_status_offline,
                        )
                        val versionText = stringResource(
                            R.string.meta_sync_catalog_version,
                            catalogData.catalogVersion,
                        )
                        val weaponSuffix = if (catalogData.verifiedWeaponCount > 0) {
                            " · ${stringResource(R.string.meta_weapons_verified_pill, catalogData.verifiedWeaponCount)}"
                        } else {
                            ""
                        }
                        Text(
                            text = "${catalogData.activePatchLabel} · $syncText · $dataDate · $versionText$weaponSuffix",
                            style = TacticalType.telemetry.copy(fontSize = 11.sp),
                            color = ZonePulseColors.muted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }

                // 4. Horizontal role chips
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    MetaRoleFilter.entries.forEach { role ->
                        val selected = role == selectedRole
                        FilterChip(
                            selected = selected,
                            onClick = { selectedRole = role },
                            shape = TacticalShapes.innerTile,
                            label = {
                                Text(
                                    text = stringResource(role.labelRes),
                                    maxLines = 1,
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
                                selected = selected,
                                borderColor = ZonePulseColors.border,
                                selectedBorderColor = TacticalPalette.amberBorder,
                            ),
                        )
                    }
                }
            }
        }

        // ZonePulse Top List (self-owned Room rankings + DMZ isolation)
        item {
            MetaTopWeaponsSection(
                mode = selectedMode,
                role = selectedRole,
                rankedWeapons = catalogData.rankedWeapons,
                catalogVersion = catalogData.catalogVersion,
                syncStatus = catalogData.syncSnapshot?.status,
                onSelectWeapon = { ranked -> selectedWeaponId = ranked.weapon.id },
            )
        }

        // 5. Verified & Custom Loadouts (from Room weapon_builds)
        item {
            TacticalCard(bracketColor = ZonePulseColors.amber.copy(alpha = 0.7f)) {
                TacticalCardHeader(
                    title = stringResource(R.string.arsenal_builds_kicker),
                    titleColor = ZonePulseColors.amber,
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        StatusPill(
                            text = if (visibleBuilds.isEmpty()) {
                                stringResource(R.string.meta_builds_count_zero)
                            } else {
                                pluralStringResource(
                                    R.plurals.meta_builds_count_active,
                                    visibleBuilds.size,
                                    visibleBuilds.size,
                                )
                            },
                            containerColor = if (visibleBuilds.isEmpty()) ZonePulseColors.raised else TacticalPalette.signalTint,
                            borderColor = if (visibleBuilds.isEmpty()) ZonePulseColors.borderStrong else TacticalPalette.signalBorder,
                            contentColor = if (visibleBuilds.isEmpty()) ZonePulseColors.muted else ZonePulseColors.signal,
                        )
                        if (repository != null && catalogData.weapons.isNotEmpty()) {
                            FilledTonalButton(
                                onClick = { showImportSheet = true },
                                shape = TacticalShapes.innerTile,
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                colors = ButtonDefaults.filledTonalButtonColors(
                                    containerColor = ZonePulseColors.raised,
                                    contentColor = ZonePulseColors.text,
                                ),
                            ) {
                                Text(
                                    text = stringResource(R.string.meta_import_btn),
                                    style = TacticalType.kicker.copy(fontSize = 10.sp),
                                    maxLines = 1,
                                )
                            }
                            FilledTonalButton(
                                onClick = {
                                    editingBuildId = null
                                    templateBuildForEditor = null
                                    editorInitialWeaponId = null
                                    showBuildEditor = true
                                },
                                shape = TacticalShapes.innerTile,
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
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
                                Spacer(modifier = Modifier.size(3.dp))
                                Text(
                                    text = stringResource(R.string.meta_build_create_btn),
                                    style = TacticalType.kicker.copy(fontSize = 10.sp),
                                    maxLines = 1,
                                )
                            }
                        }
                    }
                }
                Spacer(modifier = Modifier.height(6.dp))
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

                if (visibleBuilds.isEmpty()) {
                    EmptyIntelState(
                        icon = Icons.Rounded.Construction,
                        title = stringResource(R.string.meta_build_empty_custom_title),
                        badgeText = stringResource(R.string.arsenal_builds_empty_badge),
                        description = stringResource(
                            R.string.meta_build_empty_custom_desc,
                            selectedMode.label,
                            selectedRoleLabel,
                        ),
                        accentColor = ZonePulseColors.gold,
                    )
                    if (repository != null && catalogData.weapons.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(10.dp))
                        Button(
                            onClick = {
                                editingBuildId = null
                                templateBuildForEditor = null
                                editorInitialWeaponId = null
                                showBuildEditor = true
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
                    Spacer(modifier = Modifier.height(10.dp))
                    HorizontalDivider(color = ZonePulseColors.border)
                    Spacer(modifier = Modifier.height(6.dp))
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Text(
                            text = if (unmeasuredScore.score != null) {
                                "Meta Score: ${unmeasuredScore.score}"
                            } else {
                                stringResource(R.string.meta_score_pill_empty)
                            },
                            style = TacticalType.telemetry,
                            color = ZonePulseColors.muted,
                            modifier = Modifier.align(Alignment.CenterVertically),
                        )
                        TextButton(
                            onClick = { showTrustSheet = true },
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
                                text = stringResource(R.string.meta_score_why_btn),
                                color = ZonePulseColors.amber,
                            )
                        }
                    }
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        visibleBuilds.forEach { build ->
                            MetaBuildRowCard(
                                build = build,
                                canCompare = catalogData.builds.size >= 2,
                                isSelectedForCompare = build.id in activeCompareIds,
                                onToggleCompare = { toggleCompareBuild(build.id) },
                                onClick = { selectedBuildId = build.id },
                            )
                        }
                    }
                }
            }
        }

        // 6. Verified Weapon Arsenal & Patch Radar (interactive 14 MW4/Warzone weapons)
        if (catalogData.weapons.isNotEmpty()) {
            item {
                TacticalCard(
                    borderColor = ZonePulseColors.borderStrong,
                    bracketColor = ZonePulseColors.amber.copy(alpha = 0.55f),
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

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        WeaponTrendChip(
                            selected = weaponTrendFilter == WeaponTrendFilter.ALL,
                            label = stringResource(R.string.meta_weapons_filter_all, roleFilteredWeapons.size),
                            selectedColor = ZonePulseColors.amber,
                            selectedContainer = TacticalPalette.amberTint,
                            selectedBorder = TacticalPalette.amberBorder,
                            onClick = { weaponTrendFilter = WeaponTrendFilter.ALL },
                        )
                        WeaponTrendChip(
                            selected = weaponTrendFilter == WeaponTrendFilter.BUFFS,
                            label = stringResource(R.string.meta_weapons_filter_buffs, buffWeaponCount),
                            selectedColor = ZonePulseColors.signal,
                            selectedContainer = TacticalPalette.signalTint,
                            selectedBorder = TacticalPalette.signalBorder,
                            onClick = { weaponTrendFilter = WeaponTrendFilter.BUFFS },
                        )
                        WeaponTrendChip(
                            selected = weaponTrendFilter == WeaponTrendFilter.NERFS,
                            label = stringResource(R.string.meta_weapons_filter_nerfs, nerfWeaponCount),
                            selectedColor = ZonePulseColors.danger,
                            selectedContainer = TacticalPalette.dangerTint,
                            selectedBorder = TacticalPalette.dangerBorder,
                            onClick = { weaponTrendFilter = WeaponTrendFilter.NERFS },
                        )
                        WeaponTrendChip(
                            selected = weaponTrendFilter == WeaponTrendFilter.APEX,
                            label = stringResource(R.string.meta_weapons_filter_apex, apexWeaponCount),
                            selectedColor = ZonePulseColors.gold,
                            selectedContainer = TacticalPalette.goldTint,
                            selectedBorder = TacticalPalette.goldBorder,
                            onClick = { weaponTrendFilter = WeaponTrendFilter.APEX },
                        )
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    if (visibleWeapons.isEmpty()) {
                        Text(
                            text = stringResource(R.string.meta_weapons_empty_filter),
                            style = MaterialTheme.typography.bodySmall,
                            color = ZonePulseColors.muted,
                        )
                    } else {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            visibleWeapons.forEach { weapon ->
                                WeaponArsenalRowCard(
                                    weapon = weapon,
                                    onClick = { selectedWeaponId = weapon.id },
                                )
                            }
                        }
                    }
                }
            }
        }

        // 7. Official Season 1 Reloaded Patch Briefing from Room
        if (catalogData.patchChanges.isNotEmpty()) {
            item {
                OfficialPatchBriefingCard(
                    changes = visiblePatchChanges,
                    totalFilteredCount = filteredPatchChanges.size,
                    totalCount = totalPatchCount,
                    weaponCount = weaponPatchCount,
                    onlyWeapons = onlyWeaponPatches,
                    expanded = expandAllPatches,
                    onSelectOnlyWeapons = { onlyWeaponPatches = it },
                    onToggleExpanded = { expandAllPatches = !expandAllPatches },
                )
            }
        }

        // 8. Verified official Apex attachments from Room
        item {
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
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    FilterChip(
                        selected = !onlySlotBlocks,
                        onClick = { onlySlotBlocks = false },
                        shape = TacticalShapes.innerTile,
                        label = {
                            Text(
                                text = stringResource(R.string.meta_apex_filter_all, totalApexCount),
                                maxLines = 1,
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
                        onClick = { onlySlotBlocks = true },
                        shape = TacticalShapes.innerTile,
                        label = {
                            Text(
                                text = stringResource(R.string.meta_apex_filter_locked, lockedApexCount),
                                maxLines = 1,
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

        items(visibleApexItems, key = { it.id }) { attachment ->
            ApexAttachmentCard(
                attachment = attachment,
                onClick = { selectedApexId = attachment.id },
            )
        }
    }

    if (showTrustSheet) {
        MetaTrustSheet(
            sources = catalogData.sources,
            catalogVersion = catalogData.catalogVersion,
            syncSnapshot = catalogData.syncSnapshot,
            onDismiss = { showTrustSheet = false },
        )
    }

    if (selectedApexItem != null) {
        ApexAttachmentDetailSheet(
            item = selectedApexItem,
            onDismiss = { selectedApexId = null },
        )
    }

    if (selectedWeaponItem != null) {
        val weaponBuilds = remember(catalogData.builds, selectedWeaponItem.id) {
            catalogData.builds.filter { it.weaponId == selectedWeaponItem.id }
        }
        WeaponDossierSheet(
            weapon = selectedWeaponItem,
            buildsForWeapon = weaponBuilds,
            modeLabel = selectedMode.label,
            onCustomizeCopy = { build ->
                selectedWeaponId = null
                editingBuildId = null
                templateBuildForEditor = build
                editorInitialWeaponId = build.weaponId
                showBuildEditor = true
            },
            onCreateLoadoutForWeapon = { weapon ->
                selectedWeaponId = null
                editingBuildId = null
                templateBuildForEditor = null
                editorInitialWeaponId = weapon.id
                showBuildEditor = true
            },
            onOpenApexDetail = { apex ->
                selectedWeaponId = null
                selectedApexId = apex.id
            },
            onDismiss = { selectedWeaponId = null },
        )
    }

    if (selectedBuildItem != null) {
        MetaBuildDetailSheet(
            build = selectedBuildItem,
            modeLabel = selectedMode.label,
            onEdit = if (selectedBuildItem.isUserCustom && repository != null) {
                {
                    editingBuildId = selectedBuildItem.id
                    templateBuildForEditor = null
                    editorInitialWeaponId = selectedBuildItem.weaponId
                    selectedBuildId = null
                    showBuildEditor = true
                }
            } else {
                null
            },
            onDelete = if (selectedBuildItem.isUserCustom && repository != null) {
                {
                    val idToDelete = selectedBuildItem.id
                    selectedBuildId = null
                    compareBuildIds = compareBuildIds - idToDelete
                    coroutineScope.launch {
                        repository.deleteCustomBuild(idToDelete)
                    }
                }
            } else {
                null
            },
            onDismiss = { selectedBuildId = null },
        )
    }

    if (showBuildEditor && repository != null && catalogData.weapons.isNotEmpty()) {
        CustomLoadoutEditorSheet(
            weapons = catalogData.weapons,
            initialWeaponId = editorInitialWeaponId,
            initialMode = selectedMode,
            initialRole = selectedRole,
            editingBuild = editingBuildItem,
            templateBuild = templateBuildForEditor,
            isSaving = isSavingBuild,
            onSave = { buildId, weaponId, modeId, roleId, label, slots, measurement ->
                if (!isSavingBuild) {
                    isSavingBuild = true
                    coroutineScope.launch {
                        runCatching {
                            repository.saveCustomBuild(
                                buildId = buildId,
                                weaponId = weaponId,
                                modeId = modeId,
                                roleId = roleId,
                                patchId = catalogData.activePatchId,
                                label = label,
                                updatedAt = java.time.LocalDate.now().toString(),
                                slots = slots,
                                measurement = measurement,
                            )
                        }
                        isSavingBuild = false
                        showBuildEditor = false
                        editingBuildId = null
                        templateBuildForEditor = null
                        editorInitialWeaponId = null
                    }
                }
            },
            onDismiss = {
                showBuildEditor = false
                editingBuildId = null
                templateBuildForEditor = null
                editorInitialWeaponId = null
            },
        )
    }

    if (showCompareSheet && compareBuildA != null && compareBuildB != null) {
        MetaBuildCompareSheet(
            buildA = compareBuildA,
            buildB = compareBuildB,
            onClearCompare = { compareBuildIds = emptyList() },
            onDismiss = { showCompareSheet = false },
        )
    }

    if (showImportSheet && repository != null) {
        ImportLoadoutSheet(
            onImportLoadout = { exportData ->
                coroutineScope.launch {
                    runCatching {
                        LoadoutExportCodec.importExportToRepository(exportData, repository)
                    }
                }
            },
            onDismiss = { showImportSheet = false },
        )
    }
}

@Composable
private fun WeaponTrendChip(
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
        label = { Text(text = label, maxLines = 1) },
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

@Composable
private fun WeaponArsenalRowCard(
    weapon: MetaWeaponItem,
    onClick: () -> Unit,
) {
    val latestPatch = weapon.latestPatchChange

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(TacticalShapes.innerTile)
            .clickable(onClick = onClick),
        shape = TacticalShapes.innerTile,
        color = ZonePulseColors.raised,
        border = BorderStroke(
            1.dp,
            if (weapon.compatibleApex.isNotEmpty()) TacticalPalette.goldBorder else ZonePulseColors.border,
        ),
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
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = weapon.name,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = ZonePulseColors.text,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = "${weapon.weaponClass} · ${stringResource(weapon.defaultRole.labelRes)}",
                        style = TacticalType.telemetry.copy(fontSize = 10.5.sp),
                        color = ZonePulseColors.muted,
                    )
                }
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (weapon.compatibleApex.isNotEmpty()) {
                        StatusPill(
                            text = stringResource(R.string.meta_weapon_apex_tag),
                            containerColor = TacticalPalette.goldTint,
                            borderColor = TacticalPalette.goldBorder,
                            contentColor = ZonePulseColors.gold,
                            icon = Icons.Rounded.Bolt,
                        )
                    }
                    if (latestPatch != null) {
                        PatchTypeBadge(changeType = latestPatch.changeType)
                    } else {
                        StatusPill(
                            text = stringResource(R.string.meta_weapon_status_stable),
                            containerColor = ZonePulseColors.surface,
                            borderColor = ZonePulseColors.borderStrong,
                            contentColor = ZonePulseColors.muted,
                        )
                    }
                }
            }

            if (latestPatch != null) {
                Text(
                    text = localizedPatchSummary(latestPatch.id, latestPatch.summary),
                    style = MaterialTheme.typography.bodySmall,
                    color = ZonePulseColors.text.copy(alpha = 0.88f),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    lineHeight = 17.sp,
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(R.string.meta_weapon_tap_dossier),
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

@Composable
private fun MetaBuildRowCard(
    build: MetaBuildItem,
    canCompare: Boolean,
    isSelectedForCompare: Boolean,
    onToggleCompare: () -> Unit,
    onClick: () -> Unit,
) {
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
            .clickable(onClick = onClick),
        shape = TacticalShapes.innerTile,
        color = ZonePulseColors.raised,
        border = BorderStroke(
            1.dp,
            when {
                isSelectedForCompare -> ZonePulseColors.amber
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
                horizontalArrangement = Arrangement.SpaceBetween,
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
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (build.hasApexAttachment) {
                        StatusPill(
                            text = stringResource(R.string.meta_weapon_apex_tag),
                            containerColor = TacticalPalette.goldTint,
                            borderColor = TacticalPalette.goldBorder,
                            contentColor = ZonePulseColors.gold,
                        )
                    }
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
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(R.string.meta_top5_score_badge, scoreText),
                    style = TacticalType.telemetry,
                    color = if (build.scoreResult.score != null) ZonePulseColors.signal else ZonePulseColors.muted,
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    if (canCompare) {
                        FilterChip(
                            selected = isSelectedForCompare,
                            onClick = onToggleCompare,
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
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                containerColor = ZonePulseColors.surface,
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
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.meta_build_tap_details),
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
    }
}

@Composable
private fun OfficialPatchBriefingCard(
    changes: List<MetaPatchChangeItem>,
    totalFilteredCount: Int,
    totalCount: Int,
    weaponCount: Int,
    onlyWeapons: Boolean,
    expanded: Boolean,
    onSelectOnlyWeapons: (Boolean) -> Unit,
    onToggleExpanded: () -> Unit,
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

        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            FilterChip(
                selected = !onlyWeapons,
                onClick = { onSelectOnlyWeapons(false) },
                shape = TacticalShapes.innerTile,
                label = {
                    Text(
                        text = stringResource(R.string.meta_patch_filter_all, totalCount),
                        maxLines = 1,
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
                PatchChangeRow(change = change)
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
private fun PatchChangeRow(change: MetaPatchChangeItem) {
    val title = if (!change.weaponName.isNullOrBlank()) {
        if (!change.weaponClass.isNullOrBlank()) {
            "${change.weaponName} · ${change.weaponClass}"
        } else {
            change.weaponName
        }
    } else {
        stringResource(R.string.meta_patch_global_label)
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

@Preview(showBackground = true, backgroundColor = 0xFF090A0D)
@Composable
private fun ArsenalScreenPreview() {
    ZonePulseTheme {
        var previewMode by remember { mutableStateOf(GameMode.BattleRoyale) }
        ArsenalScreen(
            selectedMode = previewMode,
            onSelectMode = { previewMode = it },
        )
    }
}
