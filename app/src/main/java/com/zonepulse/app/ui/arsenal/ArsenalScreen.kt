package com.zonepulse.app.ui.arsenal

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.CompareArrows
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Construction
import androidx.compose.material.icons.rounded.Newspaper
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zonepulse.app.R
import com.zonepulse.app.arsenal.MetaScoreInputs
import com.zonepulse.app.arsenal.TrustLevel
import com.zonepulse.app.arsenal.evaluateMetaScore
import com.zonepulse.app.data.CatalogRepository
import com.zonepulse.app.data.GameMode
import com.zonepulse.app.data.prefs.BlueprintSource
import com.zonepulse.app.data.prefs.SavedWeaponBlueprint
import com.zonepulse.app.ui.components.performTacticalHaptic
import com.zonepulse.app.ui.theme.BrandColors
import com.zonepulse.app.ui.theme.TacticalPalette
import com.zonepulse.app.ui.theme.TacticalShapes
import com.zonepulse.app.ui.theme.TacticalSpacing
import com.zonepulse.app.ui.theme.TacticalType
import com.zonepulse.app.ui.theme.ZonePulseColors
import com.zonepulse.app.ui.theme.ZonePulseTheme
import java.util.UUID
import kotlinx.coroutines.launch

@Composable
fun ArsenalScreen(
    modifier: Modifier = Modifier,
    selectedMode: GameMode = GameMode.BattleRoyale,
    onSelectMode: (GameMode) -> Unit = {},
    watchedWeaponIds: Set<String> = emptySet(),
    onToggleWatchedWeapon: (String) -> Unit = {},
    favoriteBuildIds: Set<String> = emptySet(),
    onToggleFavoriteBuild: (String) -> Unit = {},
    onRecordRecentWeapon: (String) -> Unit = {},
    weaponPulseVotes: Map<String, Int> = emptyMap(),
    onSetWeaponPulseVote: (String, Int) -> Unit = { _, _ -> },
    weaponComments: Map<String, List<CommunityComment>> = emptyMap(),
    loadingCommentWeaponIds: Set<String> = emptySet(),
    cloudSessionActive: Boolean = false,
    activeOperatorName: String? = null,
    activeOperatorAvatarId: String? = null,
    onLoadWeaponComments: (weaponId: String) -> Unit = {},
    onAddWeaponComment: suspend (weaponId: String, text: String, tags: List<String>, attachedSetup: AttachedLoadoutSetup?) -> CommunityCommentSubmitResult = { _, _, _, _ ->
        CommunityCommentSubmitResult(shouldClearInput = true)
    },
    onToggleWeaponCommentUpvote: (weaponId: String, commentId: String) -> Unit = { _, _ -> },
    focusedWeaponId: String? = null,
    onConsumeFocusedWeapon: () -> Unit = {},
    savedBlueprints: List<SavedWeaponBlueprint> = emptyList(),
    onSaveBlueprint: (SavedWeaponBlueprint) -> Unit = {},
    onDeleteBlueprint: (String) -> Unit = {},
    onShowMessage: (String) -> Unit = {},
) {
    val resources = LocalResources.current
    val repository = rememberMetaCatalogRepository()
    val catalogSeeder = rememberMetaCatalogSeeder()
    val catalogData = rememberMetaCatalogData(selectedMode, repository, catalogSeeder = catalogSeeder)
    val coroutineScope = rememberCoroutineScope()
    val haptic = LocalHapticFeedback.current

    var activeSection by rememberSaveable { mutableStateOf(MetaSection.OVERVIEW) }
    var selectedRole by rememberSaveable { mutableStateOf(MetaRoleFilter.ALL) }
    var weaponSearchQuery by rememberSaveable { mutableStateOf("") }
    var weaponTrendFilter by rememberSaveable { mutableStateOf(WeaponTrendFilter.ALL) }
    var loadoutSourceFilter by rememberSaveable { mutableStateOf(LoadoutSourceFilter.ALL) }
    var onlySlotBlocks by rememberSaveable { mutableStateOf(false) }
    var onlyWeaponPatches by rememberSaveable { mutableStateOf(false) }
    var expandAllPatches by rememberSaveable { mutableStateOf(false) }

    var showTrustSheet by rememberSaveable { mutableStateOf(false) }
    var showVaultSheet by rememberSaveable { mutableStateOf(false) }
    var selectedApexId by rememberSaveable { mutableStateOf<String?>(null) }
    var selectedBuildId by rememberSaveable { mutableStateOf<String?>(null) }
    var selectedWeaponId by rememberSaveable { mutableStateOf<String?>(null) }
    var showBuildEditor by rememberSaveable { mutableStateOf(false) }
    var editorInitialWeaponId by rememberSaveable { mutableStateOf<String?>(null) }
    var editingBuildId by rememberSaveable { mutableStateOf<String?>(null) }
    var templateBuildForEditor by remember { mutableStateOf<MetaBuildItem?>(null) }
    var isSavingBuild by remember { mutableStateOf(false) }
    var buildSaveError by remember { mutableStateOf<String?>(null) }
    var compareBuildIds by rememberSaveable { mutableStateOf<List<String>>(emptyList()) }
    var showCompareSheet by rememberSaveable { mutableStateOf(false) }
    var showImportSheet by rememberSaveable { mutableStateOf(false) }
    var isImportingBuild by remember { mutableStateOf(false) }
    var buildImportError by remember { mutableStateOf<String?>(null) }

    val overviewListState = rememberLazyListState()
    val weaponsListState = rememberLazyListState()
    val loadoutsListState = rememberLazyListState()
    val patchRadarListState = rememberLazyListState()

    LaunchedEffect(focusedWeaponId, catalogData.weapons) {
        if (focusedWeaponId != null && catalogData.weapons.any { it.id == focusedWeaponId }) {
            selectedWeaponId = focusedWeaponId
            onConsumeFocusedWeapon()
        }
    }

    LaunchedEffect(selectedWeaponId) {
        val weaponId = selectedWeaponId ?: return@LaunchedEffect
        onRecordRecentWeapon(weaponId)
    }

    val selectedBuildForRecent = remember(catalogData.builds, selectedBuildId) {
        catalogData.builds.firstOrNull { it.id == selectedBuildId }
    }
    LaunchedEffect(selectedBuildForRecent?.id) {
        selectedBuildForRecent?.weaponId?.let(onRecordRecentWeapon)
    }

    val activeCommentWeaponId = selectedWeaponId ?: selectedBuildForRecent?.weaponId
    LaunchedEffect(activeCommentWeaponId, cloudSessionActive, activeOperatorName) {
        val weaponId = activeCommentWeaponId ?: return@LaunchedEffect
        onLoadWeaponComments(weaponId)
    }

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

    val overviewMetrics = remember(
        catalogData,
        savedBlueprints,
        favoriteBuildIds,
        watchedWeaponIds,
        weaponPulseVotes,
        weaponComments,
    ) {
        computeMetaOverviewMetrics(
            catalogData = catalogData,
            savedBlueprints = savedBlueprints,
            favoriteBuildIds = favoriteBuildIds,
            watchedWeaponIds = watchedWeaponIds,
            weaponPulseVotes = weaponPulseVotes,
            weaponComments = weaponComments,
        )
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

    val toggleCompareBuild: (String) -> Unit = { buildId ->
        compareBuildIds = when {
            buildId in activeCompareIds -> activeCompareIds - buildId
            activeCompareIds.size >= 2 -> listOf(activeCompareIds[1], buildId)
            else -> activeCompareIds + buildId
        }
    }

    val openCompareOrHint: () -> Unit = {
        if (activeCompareIds.size == 2) {
            showCompareSheet = true
        } else {
            onShowMessage(resources.getString(R.string.meta_compare_need_two_snackbar))
        }
    }

    Column(modifier = modifier.fillMaxSize()) {
        // Persistent Compact Meta Header + 4-Area Sub-Navigation
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(
                    start = TacticalSpacing.screenHorizontal,
                    end = TacticalSpacing.screenHorizontal,
                    top = 10.dp,
                    bottom = 6.dp,
                ),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            // Line 1: Mode Switcher + Contextual Compare Pill + Trust Sheet Icon
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                SingleChoiceSegmentedButtonRow(modifier = Modifier.weight(1f)) {
                    GameMode.selectableModes.forEachIndexed { index, mode ->
                        val selected = mode == selectedMode
                        SegmentedButton(
                            selected = selected,
                            onClick = {
                                performTacticalHaptic(haptic)
                                onSelectMode(mode)
                            },
                            shape = SegmentedButtonDefaults.itemShape(
                                index = index,
                                count = GameMode.selectableModes.size,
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
                                text = when (mode) {
                                    GameMode.BattleRoyale -> "BR"
                                    GameMode.Resurgence -> "RES"
                                    GameMode.Dmz -> "DMZ"
                                },
                                maxLines = 1,
                                softWrap = false,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                            )
                        }
                    }
                }

                if (activeCompareIds.isNotEmpty()) {
                    val isReadyToCompare = activeCompareIds.size == 2
                    FilledTonalButton(
                        onClick = {
                            performTacticalHaptic(haptic)
                            openCompareOrHint()
                        },
                        shape = TacticalShapes.innerTile,
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                        colors = ButtonDefaults.filledTonalButtonColors(
                            containerColor = if (isReadyToCompare) TacticalPalette.amberTint else ZonePulseColors.raised,
                            contentColor = if (isReadyToCompare) ZonePulseColors.amber else ZonePulseColors.text,
                        ),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.CompareArrows,
                            contentDescription = null,
                            modifier = Modifier.size(14.dp),
                        )
                        Spacer(modifier = Modifier.size(4.dp))
                        Text(
                            text = stringResource(
                                if (isReadyToCompare) R.string.meta_compare_open_btn
                                else R.string.meta_compare_btn,
                                activeCompareIds.size,
                            ).uppercase(),
                            style = TacticalType.kicker.copy(fontSize = 9.5.sp),
                            maxLines = 1,
                            softWrap = false,
                        )
                    }
                }

                IconButton(
                    onClick = {
                        performTacticalHaptic(haptic)
                        showTrustSheet = true
                    },
                    modifier = Modifier.size(36.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.VerifiedUser,
                        contentDescription = stringResource(R.string.meta_trust_btn),
                        tint = ZonePulseColors.amber,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }

            // Line 2: 4-Area Meta Sub-Navigation Bar (Horizontally Scrollable -> Never Clipped on 320dp)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                MetaSectionTabPill(
                    selected = activeSection == MetaSection.OVERVIEW,
                    label = stringResource(R.string.meta_tab_overview),
                    icon = Icons.Rounded.AutoAwesome,
                    onClick = {
                        performTacticalHaptic(haptic)
                        activeSection = MetaSection.OVERVIEW
                    },
                )
                MetaSectionTabPill(
                    selected = activeSection == MetaSection.WEAPONS,
                    label = stringResource(R.string.meta_tab_weapons),
                    icon = Icons.Rounded.Shield,
                    badge = "${catalogData.verifiedWeaponCount}",
                    onClick = {
                        performTacticalHaptic(haptic)
                        activeSection = MetaSection.WEAPONS
                    },
                )
                MetaSectionTabPill(
                    selected = activeSection == MetaSection.LOADOUTS,
                    label = stringResource(R.string.meta_tab_loadouts),
                    icon = Icons.Rounded.Construction,
                    badge = "${catalogData.builds.size}",
                    onClick = {
                        performTacticalHaptic(haptic)
                        activeSection = MetaSection.LOADOUTS
                    },
                )
                MetaSectionTabPill(
                    selected = activeSection == MetaSection.PATCH_RADAR,
                    label = stringResource(R.string.meta_tab_patch_radar),
                    icon = Icons.Rounded.Newspaper,
                    badge = "${catalogData.patchChanges.size}",
                    onClick = {
                        performTacticalHaptic(haptic)
                        activeSection = MetaSection.PATCH_RADAR
                    },
                )
            }

            // Line 3: Role Filter Bar (where Role applies: Übersicht, Waffen, Loadouts)
            if (activeSection != MetaSection.PATCH_RADAR) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    MetaRoleFilter.entries.forEach { role ->
                        val selected = role == selectedRole
                        FilterChip(
                            selected = selected,
                            onClick = {
                                performTacticalHaptic(haptic)
                                selectedRole = role
                            },
                            shape = TacticalShapes.innerTile,
                            label = {
                                Text(
                                    text = stringResource(role.labelRes),
                                    maxLines = 1,
                                    softWrap = false,
                                    fontSize = 11.sp,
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

        HorizontalDivider(color = ZonePulseColors.border)

        // Active Meta Sub-Section Content
        AnimatedContent(
            targetState = activeSection,
            transitionSpec = {
                fadeIn(animationSpec = tween(180)) togetherWith fadeOut(animationSpec = tween(120))
            },
            label = "MetaSectionContent",
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
        ) { section ->
            when (section) {
                MetaSection.OVERVIEW -> MetaOverviewSection(
                    listState = overviewListState,
                    selectedMode = selectedMode,
                    selectedRole = selectedRole,
                    catalogData = catalogData,
                    metrics = overviewMetrics,
                    watchedWeaponIds = watchedWeaponIds,
                    onToggleWatchedWeapon = onToggleWatchedWeapon,
                    weaponPulseVotes = weaponPulseVotes,
                    onSetWeaponPulseVote = onSetWeaponPulseVote,
                    weaponComments = weaponComments,
                    onNavigateSection = { target -> activeSection = target },
                    onOpenWeaponDossier = { weaponId -> selectedWeaponId = weaponId },
                    onOpenVault = { showVaultSheet = true },
                    onOpenTrustSheet = { showTrustSheet = true },
                    onRetryCatalogSeed = {
                        if (catalogSeeder != null) {
                            coroutineScope.launch {
                                catalogSeeder.retrySeed()
                            }
                        }
                    },
                )

                MetaSection.WEAPONS -> MetaWeaponsSection(
                    listState = weaponsListState,
                    catalogData = catalogData,
                    selectedRole = selectedRole,
                    searchQuery = weaponSearchQuery,
                    onSearchQueryChange = { weaponSearchQuery = it },
                    trendFilter = weaponTrendFilter,
                    onSelectTrendFilter = { weaponTrendFilter = it },
                    onResetFilters = {
                        weaponSearchQuery = ""
                        weaponTrendFilter = WeaponTrendFilter.ALL
                        selectedRole = MetaRoleFilter.ALL
                    },
                    watchedWeaponIds = watchedWeaponIds,
                    onToggleWatchedWeapon = onToggleWatchedWeapon,
                    weaponPulseVotes = weaponPulseVotes,
                    onSetWeaponPulseVote = onSetWeaponPulseVote,
                    weaponComments = weaponComments,
                    onOpenWeaponDossier = { weaponId -> selectedWeaponId = weaponId },
                )

                MetaSection.LOADOUTS -> MetaLoadoutsSection(
                    listState = loadoutsListState,
                    selectedMode = selectedMode,
                    selectedRole = selectedRole,
                    catalogData = catalogData,
                    sourceFilter = loadoutSourceFilter,
                    onSelectSourceFilter = { loadoutSourceFilter = it },
                    canCreateOrImport = repository != null && catalogData.weapons.isNotEmpty(),
                    favoriteBuildIds = favoriteBuildIds,
                    onToggleFavoriteBuild = onToggleFavoriteBuild,
                    activeCompareIds = activeCompareIds,
                    onToggleCompareBuild = toggleCompareBuild,
                    onOpenCompare = openCompareOrHint,
                    onOpenCreateLoadout = {
                        editingBuildId = null
                        templateBuildForEditor = null
                        editorInitialWeaponId = null
                        buildSaveError = null
                        showBuildEditor = true
                    },
                    onOpenImportLoadout = {
                        buildImportError = null
                        showImportSheet = true
                    },
                    onOpenBuildDetail = { buildId -> selectedBuildId = buildId },
                    savedBlueprints = savedBlueprints,
                    onOpenVault = { showVaultSheet = true },
                    onOpenTrustSheet = { showTrustSheet = true },
                    unmeasuredScore = unmeasuredScore,
                    onShowMessage = onShowMessage,
                )

                MetaSection.PATCH_RADAR -> MetaPatchRadarSection(
                    listState = patchRadarListState,
                    catalogData = catalogData,
                    onlyWeaponPatches = onlyWeaponPatches,
                    onSelectOnlyWeaponPatches = { onlyWeaponPatches = it },
                    expandAllPatches = expandAllPatches,
                    onToggleExpandAllPatches = { expandAllPatches = !expandAllPatches },
                    onlySlotBlocks = onlySlotBlocks,
                    onSelectOnlySlotBlocks = { onlySlotBlocks = it },
                    weaponPulseVotes = weaponPulseVotes,
                    onSetWeaponPulseVote = onSetWeaponPulseVote,
                    weaponComments = weaponComments,
                    onToggleWeaponCommentUpvote = onToggleWeaponCommentUpvote,
                    onOpenWeaponDossier = { weaponId -> selectedWeaponId = weaponId },
                    onOpenApexDetail = { apexId -> selectedApexId = apexId },
                )
            }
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

    val saveQuickSetupForWeapon: (
        weaponId: String,
        weaponName: String,
        weaponClass: String,
        defaultRole: MetaRoleFilter,
        setupName: String,
        slotSelections: List<CatalogRepository.CustomBuildSlotInput>,
    ) -> Unit = { weaponId, weaponName, weaponClass, defaultRole, setupName, slotSelections ->
        val cleanName = setupName.trim().ifEmpty { "$weaponName Setup" }
        val normalizedSlots = slotSelections
            .filter { it.attachmentName.isNotBlank() }
            .distinctBy { it.slotId.uppercase() }
            .take(CommunityCommentCodec.MAX_SETUP_ATTACHMENTS)
        if (normalizedSlots.isNotEmpty()) {
            val blueprint = SavedWeaponBlueprint(
                id = "custom-bp-${UUID.randomUUID()}",
                blueprintName = cleanName,
                baseWeaponId = weaponId,
                baseWeaponName = weaponName,
                weaponClass = weaponClass,
                source = BlueprintSource.CUSTOM,
                attachments = normalizedSlots.associate { it.slotId to it.attachmentName },
                savedAtEpochMs = System.currentTimeMillis(),
            )
            onSaveBlueprint(blueprint)
            if (repository != null) {
                val effectiveRole = defaultRole
                    .takeIf { it != MetaRoleFilter.ALL }
                    ?.name
                    ?: MetaRoleFilter.CLOSE.name
                coroutineScope.launch {
                    runCatching {
                        repository.saveCustomBuild(
                            buildId = "custom-${UUID.randomUUID()}",
                            weaponId = weaponId,
                            modeId = modeStorageId(selectedMode),
                            roleId = effectiveRole,
                            patchId = catalogData.activePatchId,
                            label = cleanName,
                            updatedAt = java.time.LocalDate.now().toString(),
                            slots = normalizedSlots,
                            measurement = null,
                        )
                    }
                    onRecordRecentWeapon(weaponId)
                }
            }
        }
    }

    if (selectedWeaponItem != null) {
        val weaponBuilds = remember(catalogData.builds, selectedWeaponItem.id) {
            catalogData.builds.filter { it.weaponId == selectedWeaponItem.id }
        }
        val availableSetups = remember(savedBlueprints, weaponBuilds, selectedWeaponItem.id) {
            val fromVault = savedBlueprints
                .filter { it.baseWeaponId == selectedWeaponItem.id && it.attachments.isNotEmpty() }
                .mapNotNull { bp ->
                    CommunityCommentCodec.sanitizeAttachedSetup(
                        AttachedLoadoutSetup(
                            name = bp.blueprintName,
                            attachments = bp.attachments,
                        ),
                    )
                }
            val fromCustomBuilds = weaponBuilds
                .filter { it.isUserCustom && it.attachments.isNotEmpty() }
                .mapNotNull { build ->
                    CommunityCommentCodec.sanitizeAttachedSetup(
                        AttachedLoadoutSetup(
                            name = build.label,
                            attachments = build.attachments.associate { it.slotId to it.attachmentName },
                        ),
                    )
                }
            (fromVault + fromCustomBuilds).distinctBy { it.name.lowercase() to it.attachments }
        }
        WeaponDossierSheet(
            weapon = selectedWeaponItem,
            buildsForWeapon = weaponBuilds,
            modeId = modeStorageId(selectedMode),
            modeLabel = selectedMode.label,
            isWatched = selectedWeaponItem.id in watchedWeaponIds,
            onToggleWatched = { onToggleWatchedWeapon(selectedWeaponItem.id) },
            favoriteBuildIds = favoriteBuildIds,
            onToggleFavoriteBuild = onToggleFavoriteBuild,
            weaponPulseVotes = weaponPulseVotes,
            onSetWeaponPulseVote = { vote -> onSetWeaponPulseVote(selectedWeaponItem.id, vote) },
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
            availableSetups = availableSetups,
            onSaveQuickSetup = { setupName, slotSelections ->
                saveQuickSetupForWeapon(
                    selectedWeaponItem.id,
                    selectedWeaponItem.name,
                    selectedWeaponItem.weaponClass,
                    selectedWeaponItem.defaultRole,
                    setupName,
                    slotSelections,
                )
            },
            onAdoptSetup = { setup ->
                val blueprint = SavedWeaponBlueprint(
                    id = "adopted-bp-${UUID.randomUUID()}",
                    blueprintName = setup.name,
                    baseWeaponId = selectedWeaponItem.id,
                    baseWeaponName = selectedWeaponItem.name,
                    weaponClass = selectedWeaponItem.weaponClass,
                    source = BlueprintSource.CUSTOM,
                    attachments = setup.attachments,
                    savedAtEpochMs = System.currentTimeMillis(),
                )
                onSaveBlueprint(blueprint)
            },
            comments = weaponComments[selectedWeaponItem.id].orEmpty(),
            onAddComment = { text, tags, attachedSetup ->
                onAddWeaponComment(selectedWeaponItem.id, text, tags, attachedSetup)
            },
            onToggleCommentUpvote = { commentId ->
                onToggleWeaponCommentUpvote(selectedWeaponItem.id, commentId)
            },
            isLoadingComments = selectedWeaponItem.id in loadingCommentWeaponIds,
            cloudSessionActive = cloudSessionActive,
            activeOperatorName = activeOperatorName,
            activeOperatorAvatarId = activeOperatorAvatarId,
            onDismiss = { selectedWeaponId = null },
        )
    }

    if (selectedBuildItem != null) {
        val buildAvailableSetups = remember(savedBlueprints, catalogData.builds, selectedBuildItem.weaponId) {
            val fromVault = savedBlueprints
                .filter { it.baseWeaponId == selectedBuildItem.weaponId && it.attachments.isNotEmpty() }
                .mapNotNull { bp ->
                    CommunityCommentCodec.sanitizeAttachedSetup(
                        AttachedLoadoutSetup(
                            name = bp.blueprintName,
                            attachments = bp.attachments,
                        ),
                    )
                }
            val fromCustomBuilds = catalogData.builds
                .filter { it.weaponId == selectedBuildItem.weaponId && it.isUserCustom && it.attachments.isNotEmpty() }
                .mapNotNull { build ->
                    CommunityCommentCodec.sanitizeAttachedSetup(
                        AttachedLoadoutSetup(
                            name = build.label,
                            attachments = build.attachments.associate { it.slotId to it.attachmentName },
                        ),
                    )
                }
            (fromVault + fromCustomBuilds).distinctBy { it.name.lowercase() to it.attachments }
        }
        val buildWeapon = remember(catalogData.weapons, selectedBuildItem.weaponId) {
            catalogData.weapons.firstOrNull { it.id == selectedBuildItem.weaponId }
        }
        val buildWeaponClass = buildWeapon?.weaponClass ?: selectedBuildItem.weaponClass
        MetaBuildDetailSheet(
            build = selectedBuildItem,
            modeLabel = selectedMode.label,
            isFavorite = selectedBuildItem.id in favoriteBuildIds,
            onToggleFavorite = { onToggleFavoriteBuild(selectedBuildItem.id) },
            onExportCopied = {
                onShowMessage(resources.getString(R.string.meta_export_copied))
            },
            weaponCompatibleAttachments = buildWeapon?.compatibleAttachments.orEmpty(),
            onSaveAsCustomSetup = { setupName, slotSelections ->
                saveQuickSetupForWeapon(
                    selectedBuildItem.weaponId,
                    selectedBuildItem.weaponName,
                    buildWeaponClass,
                    selectedBuildItem.roleFilter,
                    setupName,
                    slotSelections,
                )
            },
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
                    if (idToDelete in favoriteBuildIds) {
                        onToggleFavoriteBuild(idToDelete)
                    }
                    coroutineScope.launch {
                        repository.deleteCustomBuild(idToDelete)
                    }
                }
            } else {
                null
            },
            availableSetups = buildAvailableSetups,
            onAdoptSetup = { setup ->
                val blueprint = SavedWeaponBlueprint(
                    id = "adopted-bp-${UUID.randomUUID()}",
                    blueprintName = setup.name,
                    baseWeaponId = selectedBuildItem.weaponId,
                    baseWeaponName = selectedBuildItem.weaponName,
                    weaponClass = buildWeaponClass,
                    source = BlueprintSource.CUSTOM,
                    attachments = setup.attachments,
                    savedAtEpochMs = System.currentTimeMillis(),
                )
                onSaveBlueprint(blueprint)
            },
            comments = weaponComments[selectedBuildItem.weaponId].orEmpty(),
            onAddComment = { text, tags, attachedSetup ->
                onAddWeaponComment(selectedBuildItem.weaponId, text, tags, attachedSetup)
            },
            onToggleCommentUpvote = { commentId ->
                onToggleWeaponCommentUpvote(selectedBuildItem.weaponId, commentId)
            },
            isLoadingComments = selectedBuildItem.weaponId in loadingCommentWeaponIds,
            cloudSessionActive = cloudSessionActive,
            activeOperatorName = activeOperatorName,
            activeOperatorAvatarId = activeOperatorAvatarId,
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
            errorMessage = buildSaveError,
            onSave = { buildId, weaponId, modeId, roleId, label, slots, measurement ->
                if (!isSavingBuild) {
                    isSavingBuild = true
                    buildSaveError = null
                    coroutineScope.launch {
                        val result = runCatching {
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
                        result.onSuccess {
                            onRecordRecentWeapon(weaponId)
                            showBuildEditor = false
                            editingBuildId = null
                            templateBuildForEditor = null
                            editorInitialWeaponId = null
                            buildSaveError = null
                            onShowMessage(resources.getString(R.string.meta_build_save_success))
                        }.onFailure { error ->
                            val msg = resources.getString(
                                R.string.meta_build_save_error,
                                error.message ?: "Error",
                            )
                            buildSaveError = msg
                            onShowMessage(msg)
                        }
                    }
                }
            },
            onDismiss = {
                showBuildEditor = false
                editingBuildId = null
                templateBuildForEditor = null
                editorInitialWeaponId = null
                buildSaveError = null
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
            isImporting = isImportingBuild,
            errorMessage = buildImportError,
            onImportLoadout = { exportData ->
                if (!isImportingBuild) {
                    isImportingBuild = true
                    buildImportError = null
                    coroutineScope.launch {
                        val result = runCatching {
                            LoadoutExportCodec.importExportToRepository(exportData, repository)
                        }
                        isImportingBuild = false
                        result.onSuccess {
                            showImportSheet = false
                            buildImportError = null
                            onShowMessage(resources.getString(R.string.meta_import_success))
                        }.onFailure { error ->
                            val msg = resources.getString(
                                R.string.meta_import_error,
                                error.message ?: "Error",
                            )
                            buildImportError = msg
                            onShowMessage(msg)
                        }
                    }
                }
            },
            onDismiss = {
                showImportSheet = false
                buildImportError = null
            },
        )
    }

    if (showVaultSheet) {
        BlueprintVaultSheet(
            savedBlueprints = savedBlueprints,
            selectedMode = selectedMode,
            catalogData = catalogData,
            onSaveBlueprint = onSaveBlueprint,
            onDeleteBlueprint = onDeleteBlueprint,
            onDismiss = { showVaultSheet = false },
        )
    }
}

@Composable
private fun MetaSectionTabPill(
    selected: Boolean,
    label: String,
    icon: ImageVector,
    badge: String? = null,
    onClick: () -> Unit,
) {
    Surface(
        onClick = onClick,
        shape = TacticalShapes.innerTile,
        color = if (selected) BrandColors.primaryTint else ZonePulseColors.surface,
        border = BorderStroke(
            width = if (selected) 1.5.dp else 1.dp,
            color = if (selected) BrandColors.primaryBorder else ZonePulseColors.border,
        ),
        modifier = Modifier.heightIn(min = 38.dp),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 11.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (selected) BrandColors.primary else ZonePulseColors.muted,
                modifier = Modifier.size(15.dp),
            )
            Text(
                text = label,
                style = TacticalType.kicker.copy(
                    fontSize = 11.sp,
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold,
                ),
                color = if (selected) BrandColors.primary else ZonePulseColors.text,
                maxLines = 1,
                softWrap = false,
            )
            if (!badge.isNullOrBlank()) {
                Text(
                    text = badge,
                    style = TacticalType.telemetry.copy(fontSize = 10.sp),
                    color = if (selected) ZonePulseColors.amber else ZonePulseColors.muted,
                    maxLines = 1,
                    softWrap = false,
                )
            }
        }
    }
}

@Preview(showBackground = true, backgroundColor = 0xFF090A0D, widthDp = 411, heightDp = 820)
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

@Preview(showBackground = true, backgroundColor = 0xFF090A0D, widthDp = 320, heightDp = 640)
@Composable
private fun ArsenalScreenNarrowPreview() {
    ZonePulseTheme {
        var previewMode by remember { mutableStateOf(GameMode.BattleRoyale) }
        ArsenalScreen(
            selectedMode = previewMode,
            onSelectMode = { previewMode = it },
        )
    }
}
