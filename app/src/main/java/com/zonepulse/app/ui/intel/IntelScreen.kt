package com.zonepulse.app.ui.intel

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddLocationAlt
import androidx.compose.material.icons.rounded.CenterFocusStrong
import androidx.compose.material.icons.rounded.Clear
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.EventAvailable
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarBorder
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLocale
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zonepulse.app.R
import com.zonepulse.app.data.GameCatalog
import com.zonepulse.app.data.knowledge.KnowledgeDataOrigin
import com.zonepulse.app.data.knowledge.KnowledgeFreshnessStatus
import com.zonepulse.app.data.knowledge.KnowledgeVerificationStatus
import com.zonepulse.app.data.knowledge.MapZoneRecord
import com.zonepulse.app.data.knowledge.ObservationDeleteResult
import com.zonepulse.app.data.knowledge.PoiRecord
import com.zonepulse.app.data.prefs.HistoricalScanSnapshot
import com.zonepulse.app.data.prefs.SavedWeaponBlueprint
import com.zonepulse.app.scanner.HistoricalScanReevaluator
import com.zonepulse.app.scanner.ScannerTrustStatus
import com.zonepulse.app.scanner.toStorageModeId
import com.zonepulse.app.ui.components.DataOriginBadge
import com.zonepulse.app.ui.components.EmptyIntelState
import com.zonepulse.app.ui.components.SemanticTrustPill
import com.zonepulse.app.ui.components.StatusPill
import com.zonepulse.app.ui.components.TacticalCard
import com.zonepulse.app.ui.components.TacticalCardHeader
import com.zonepulse.app.ui.components.TrustStatusBadge
import com.zonepulse.app.ui.components.performTacticalHaptic
import com.zonepulse.app.ui.state.CompanionUiState
import com.zonepulse.app.ui.state.GameContextState
import com.zonepulse.app.ui.state.IntelHubSection
import com.zonepulse.app.ui.theme.BrandColors
import com.zonepulse.app.ui.theme.TacticalShapes
import com.zonepulse.app.ui.theme.TacticalSpacing
import com.zonepulse.app.ui.theme.TacticalType
import com.zonepulse.app.ui.theme.TrustSemanticColors
import com.zonepulse.app.ui.theme.ZonePulseColors
import com.zonepulse.app.ui.theme.ZonePulseTheme
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun IntelScreen(
    state: CompanionUiState,
    onOpenContextPicker: () -> Unit,
    onOpenScanner: () -> Unit,
    onOpenPoiOnMap: (PoiRecord) -> Unit = {},
    onConsumeFocusTargets: () -> Unit = {},
    onShowMessage: (String) -> Unit = {},
    onSpeakRadio: ((String) -> Unit)? = null,
    onToggleEventRewardClaimed: (String) -> Unit = {},
    onSaveBlueprint: (SavedWeaponBlueprint) -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val resources = LocalResources.current
    val locale = LocalLocale.current.platformLocale
    val scope = rememberCoroutineScope()

    val entryPoint = rememberIntelHubEntryPoint()
    val knowledgeRepository = entryPoint?.knowledgeRepository()
    val userStateRepository = entryPoint?.userStateRepository()
    val reevaluator = entryPoint?.historicalScanReevaluator()

    val activeMap = state.activeMap
    val gameContext = state.gameContext
    val liveData = rememberIntelHubLiveData(
        activePatchId = gameContext.catalogPatchId,
        entryPoint = entryPoint,
    )

    var activeSection by rememberSaveable { mutableStateOf(state.intelInitialSection) }
    var eventFilter by rememberSaveable { mutableStateOf(EventTrackerFilter.ALL) }
    var searchQuery by rememberSaveable { mutableStateOf("") }
    var activeMapOnly by rememberSaveable { mutableStateOf(true) }
    var categoryFilter by rememberSaveable { mutableStateOf(IntelCategoryFilter.ALL) }
    var originFilter by rememberSaveable { mutableStateOf(IntelOriginFilter.ALL) }

    var selectedPoiId by rememberSaveable { mutableStateOf<String?>(null) }
    var selectedScanId by rememberSaveable { mutableStateOf<String?>(null) }
    var showCreatePinSheet by rememberSaveable { mutableStateOf(false) }
    var noteTargetPoiId by rememberSaveable { mutableStateOf<String?>(null) }
    var showClearHistoryConfirm by rememberSaveable { mutableStateOf(false) }

    // Apply external navigation deep-links from Dashboard / Scanner / Map
    LaunchedEffect(state.intelInitialSection, state.intelFocusedPoiId, state.intelFocusedScanId) {
        if (state.intelFocusedScanId != null) {
            activeSection = IntelHubSection.SAVED_SCANS
            selectedScanId = state.intelFocusedScanId
            onConsumeFocusTargets()
        } else if (state.intelFocusedPoiId != null) {
            activeSection = IntelHubSection.KNOWLEDGE
            activeMapOnly = false
            selectedPoiId = state.intelFocusedPoiId
            onConsumeFocusTargets()
        } else if (state.intelInitialSection == IntelHubSection.SAVED_SCANS) {
            activeSection = IntelHubSection.SAVED_SCANS
            onConsumeFocusTargets()
        }
    }

    val anyOverlayOpen = selectedPoiId != null ||
        selectedScanId != null ||
        showCreatePinSheet ||
        noteTargetPoiId != null ||
        showClearHistoryConfirm

    BackHandler(enabled = anyOverlayOpen) {
        when {
            showClearHistoryConfirm -> showClearHistoryConfirm = false
            noteTargetPoiId != null -> noteTargetPoiId = null
            showCreatePinSheet -> showCreatePinSheet = false
            selectedPoiId != null -> selectedPoiId = null
            selectedScanId != null -> selectedScanId = null
        }
    }

    val filtered = remember(
        liveData,
        searchQuery,
        activeMapOnly,
        activeMap.id,
        state.selectedMode,
        categoryFilter,
        originFilter,
    ) {
        filterIntelEntries(
            data = liveData,
            query = searchQuery,
            activeMapOnly = activeMapOnly,
            activeMapId = activeMap.id,
            activeModeId = state.selectedMode.toStorageModeId(),
            categoryFilter = categoryFilter,
            originFilter = originFilter,
        )
    }

    val knowledgeTotalCount = filtered.pois.size + filtered.zones.size
    val selectedPoiEntry = remember(liveData.poiEntries, selectedPoiId) {
        selectedPoiId?.let { id -> liveData.poiEntries.firstOrNull { it.poi.id == id } }
    }
    val noteTargetPoi = remember(liveData.poiEntries, noteTargetPoiId) {
        noteTargetPoiId?.let { id -> liveData.poiEntries.firstOrNull { it.poi.id == id }?.poi }
    }
    val selectedScanSnapshot = remember(state.scanHistory, selectedScanId) {
        selectedScanId?.let { id -> state.scanHistory.firstOrNull { it.scanId == id } }
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = TacticalSpacing.screenHorizontal,
            top = 10.dp,
            end = TacticalSpacing.screenHorizontal,
            bottom = 18.dp,
        ),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = stringResource(R.string.intel_shell_kicker),
                    style = TacticalType.kicker,
                    color = BrandColors.primary,
                )
                Text(
                    text = stringResource(R.string.intel_shell_title),
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    color = ZonePulseColors.text,
                )
                Text(
                    text = stringResource(R.string.intel_shell_desc),
                    style = MaterialTheme.typography.bodySmall,
                    color = ZonePulseColors.muted,
                    lineHeight = 18.sp,
                )
            }
        }

        // Context Strip
        item {
            TacticalCard(
                borderColor = ZonePulseColors.borderStrong,
                onClick = onOpenContextPicker,
            ) {
                TacticalCardHeader(
                    title = stringResource(R.string.dashboard_context_kicker),
                    titleColor = BrandColors.secondary,
                ) {
                    StatusPill(
                        text = gameContext.effectivePatchLabel?.let {
                            stringResource(R.string.context_patch_label, it)
                        } ?: stringResource(R.string.context_patch_unknown),
                        containerColor = if (gameContext.isPatchKnown) BrandColors.primaryTint else TrustSemanticColors.staleTint,
                        borderColor = if (gameContext.isPatchKnown) BrandColors.primaryBorder else TrustSemanticColors.staleBorder,
                        contentColor = if (gameContext.isPatchKnown) BrandColors.primary else TrustSemanticColors.staleOrange,
                    )
                }
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "${activeMap.name} · ${state.selectedMode.label}",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = ZonePulseColors.text,
                )
            }
        }

        // Hub Section Toggle: Knowledge Base vs Saved Scans
        item {
            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                IntelHubSection.entries.forEachIndexed { index, section ->
                    val selected = activeSection == section
                    val label = when (section) {
                        IntelHubSection.KNOWLEDGE -> stringResource(R.string.intel_tab_knowledge, knowledgeTotalCount)
                        IntelHubSection.EVENT_TRACKER -> stringResource(R.string.intel_tab_events, liveData.trackedEvents.size)
                        IntelHubSection.SAVED_SCANS -> stringResource(R.string.intel_tab_saved_scans, state.scanHistory.size)
                    }
                    SegmentedButton(
                        selected = selected,
                        onClick = { activeSection = section },
                        shape = SegmentedButtonDefaults.itemShape(
                            index = index,
                            count = IntelHubSection.entries.size,
                            baseShape = TacticalShapes.innerTile,
                        ),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                        colors = SegmentedButtonDefaults.colors(
                            activeContainerColor = BrandColors.primaryTint,
                            activeContentColor = BrandColors.primary,
                            activeBorderColor = BrandColors.primaryBorder,
                            inactiveContainerColor = ZonePulseColors.surface,
                            inactiveContentColor = ZonePulseColors.muted,
                            inactiveBorderColor = ZonePulseColors.border,
                        ),
                        icon = {},
                    ) {
                        Text(
                            text = label,
                            fontSize = 12.sp,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                        )
                    }
                }
            }
        }

        if (activeSection == IntelHubSection.KNOWLEDGE) {
            // Search & Personal Pin Creation Controls
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        placeholder = {
                            Text(
                                text = stringResource(R.string.intel_search_placeholder),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Rounded.Search,
                                contentDescription = null,
                                tint = BrandColors.primary,
                            )
                        },
                        trailingIcon = {
                            if (searchQuery.isNotEmpty()) {
                                IconButton(onClick = { searchQuery = "" }) {
                                    Icon(
                                        imageVector = Icons.Rounded.Clear,
                                        contentDescription = stringResource(R.string.intel_clear_search),
                                        tint = ZonePulseColors.muted,
                                    )
                                }
                            }
                        },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )

                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        FilterChip(
                            selected = activeMapOnly,
                            onClick = { activeMapOnly = true },
                            label = {
                                Text(
                                    text = stringResource(R.string.intel_scope_active_map, activeMap.name),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = BrandColors.primaryTint,
                                selectedLabelColor = BrandColors.primary,
                            ),
                        )
                        FilterChip(
                            selected = !activeMapOnly,
                            onClick = { activeMapOnly = false },
                            label = {
                                Text(
                                    text = stringResource(R.string.intel_scope_all_maps),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = BrandColors.primaryTint,
                                selectedLabelColor = BrandColors.primary,
                            ),
                        )
                    }

                    OutlinedButton(
                        onClick = { showCreatePinSheet = true },
                        modifier = Modifier.fillMaxWidth(),
                        shape = TacticalShapes.innerTile,
                        border = BorderStroke(1.dp, TrustSemanticColors.observationBorder),
                        colors = ButtonDefaults.outlinedButtonColors(
                            contentColor = TrustSemanticColors.observationGold,
                        ),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                    ) {
                        Icon(
                            Icons.Rounded.AddLocationAlt,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = stringResource(R.string.intel_add_pin_btn),
                            fontSize = 12.sp,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }

                    // Category filters
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        IntelCategoryFilter.entries.forEach { cat ->
                            FilterChip(
                                selected = categoryFilter == cat,
                                onClick = { categoryFilter = cat },
                                label = { Text(stringResource(cat.labelRes), fontSize = 12.sp) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = BrandColors.secondaryTint,
                                    selectedLabelColor = BrandColors.secondary,
                                ),
                            )
                        }
                    }

                    // Origin / Trust filters
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        IntelOriginFilter.entries.forEach { origin ->
                            FilterChip(
                                selected = originFilter == origin,
                                onClick = { originFilter = origin },
                                label = { Text(stringResource(origin.labelRes), fontSize = 12.sp) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = BrandColors.primaryTint,
                                    selectedLabelColor = BrandColors.primary,
                                ),
                            )
                        }
                    }
                }
            }

            if (filtered.pois.isEmpty() && filtered.zones.isEmpty()) {
                item {
                    EmptyIntelState(
                        icon = Icons.Rounded.Layers,
                        title = stringResource(R.string.intel_empty_title),
                        badgeText = activeMap.name,
                        description = stringResource(R.string.intel_empty_body),
                        accentColor = BrandColors.primary,
                    )
                }
            } else {
                itemsIndexed(filtered.pois, key = { _, entry -> "poi:${entry.poi.id}" }) { index, entry ->
                    val isFav = entry.poi.id in state.favorites.favoritePoiIds
                    IntelPoiCard(
                        entry = entry,
                        isFavorite = isFav,
                        isHero = index == 0,
                        onToggleFavorite = {
                            if (userStateRepository != null) {
                                scope.launch { userStateRepository.toggleFavoritePoi(entry.poi.id) }
                            }
                        },
                        onClick = { selectedPoiId = entry.poi.id },
                    )
                }

                items(filtered.zones, key = { "zone:${it.id}" }) { zone ->
                    IntelZoneCard(zone = zone)
                }
            }

            // Immutable 4-layer Trust & DataOrigin Legend
            item {
                TacticalCard(
                    borderColor = TrustSemanticColors.communityBorder,
                    bracketColor = TrustSemanticColors.communityPurple.copy(alpha = 0.7f),
                ) {
                    TacticalCardHeader(
                        title = stringResource(R.string.intel_legend_kicker),
                        titleColor = TrustSemanticColors.communityPurple,
                    ) {
                        TrustStatusBadge(trustStatus = ScannerTrustStatus.VERIFIED)
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = stringResource(R.string.intel_legend_desc),
                        style = MaterialTheme.typography.bodySmall,
                        color = ZonePulseColors.muted,
                        lineHeight = 18.sp,
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        DataOriginBadge(origin = KnowledgeDataOrigin.OFFICIAL)
                        DataOriginBadge(origin = KnowledgeDataOrigin.COMMUNITY_CURATED)
                        DataOriginBadge(origin = KnowledgeDataOrigin.USER_OBSERVATION)
                        DataOriginBadge(origin = KnowledgeDataOrigin.AI_UNVERIFIED)
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    HorizontalDivider(color = ZonePulseColors.border)
                    Spacer(modifier = Modifier.height(10.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        TrustStatusBadge(verificationStatus = KnowledgeVerificationStatus.VERIFIED)
                        TrustStatusBadge(freshnessStatus = KnowledgeFreshnessStatus.STALE_PATCH)
                        SemanticTrustPill(style = TrustSemanticColors.conflictBadge())
                        TrustStatusBadge(trustStatus = ScannerTrustStatus.UNKNOWN)
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                    Button(
                        onClick = onOpenScanner,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(44.dp),
                        shape = TacticalShapes.innerTile,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = BrandColors.primary,
                            contentColor = ZonePulseColors.background,
                        ),
                    ) {
                        Icon(Icons.Rounded.CenterFocusStrong, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(stringResource(R.string.intel_open_scanner_btn), fontWeight = FontWeight.Bold)
                    }
                }
            }
        } else if (activeSection == IntelHubSection.EVENT_TRACKER) {
            val filteredEvents = filterTrackedEvents(liveData.trackedEvents, eventFilter)
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = stringResource(R.string.event_tracker_kicker),
                        style = TacticalType.kicker,
                        color = ZonePulseColors.amber,
                    )
                    Text(
                        text = stringResource(R.string.event_tracker_title),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = ZonePulseColors.text,
                    )
                    EventTrackerFilterRow(
                        selectedFilter = eventFilter,
                        onSelectFilter = { eventFilter = it },
                    )
                }
            }

            if (filteredEvents.isEmpty()) {
                item {
                    EmptyIntelState(
                        icon = Icons.Rounded.EventAvailable,
                        title = stringResource(R.string.event_tracker_empty_title),
                        badgeText = stringResource(R.string.event_tracker_kicker),
                        description = stringResource(R.string.event_tracker_empty_desc),
                        accentColor = ZonePulseColors.amber,
                    )
                }
            } else {
                items(filteredEvents, key = { "event_${it.id}" }) { event ->
                    val nowEpochMs = rememberTickerEpochMs()
                    TrackedSeasonEventCard(
                        event = event,
                        nowEpochMs = nowEpochMs,
                        claimedRewardIds = state.claimedEventRewardIds,
                        savedBlueprints = state.savedBlueprints,
                        onToggleRewardClaimed = onToggleEventRewardClaimed,
                        onTransferBlueprintToVault = onSaveBlueprint,
                    )
                }
            }
        } else {
            // SAVED SCANS SECTION
            if (state.scanHistory.isEmpty()) {
                item {
                    EmptyIntelState(
                        icon = Icons.Rounded.History,
                        title = stringResource(R.string.intel_empty_scans_title),
                        badgeText = stringResource(R.string.intel_tab_saved_scans, 0),
                        description = stringResource(R.string.intel_empty_scans_body),
                        accentColor = BrandColors.primary,
                    )
                }
                item {
                    Button(
                        onClick = onOpenScanner,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(44.dp),
                        shape = TacticalShapes.innerTile,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = BrandColors.primary,
                            contentColor = ZonePulseColors.background,
                        ),
                    ) {
                        Icon(Icons.Rounded.CenterFocusStrong, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(stringResource(R.string.intel_open_scanner_btn), fontWeight = FontWeight.Bold)
                    }
                }
            } else {
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End,
                    ) {
                        OutlinedButton(
                            onClick = { showClearHistoryConfirm = true },
                            shape = TacticalShapes.innerTile,
                            border = BorderStroke(1.dp, TrustSemanticColors.revokedBorder),
                            colors = ButtonDefaults.outlinedButtonColors(
                                contentColor = TrustSemanticColors.revokedRed,
                            ),
                        ) {
                            Icon(Icons.Rounded.DeleteSweep, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(stringResource(R.string.intel_clear_scans_btn))
                        }
                    }
                }

                items(state.scanHistory, key = { it.scanId }) { snapshot ->
                    SavedScanCard(
                        snapshot = snapshot,
                        activeCatalogPatchId = gameContext.catalogPatchId,
                        locale = locale,
                        onClick = { selectedScanId = snapshot.scanId },
                    )
                }
            }
        }
    }

    // Detail & Creation Sheets
    selectedPoiEntry?.let { entry ->
        PoiIntelDetailSheet(
            entry = entry,
            isFavorite = entry.poi.id in state.favorites.favoritePoiIds,
            onToggleFavorite = {
                if (userStateRepository != null) {
                    scope.launch { userStateRepository.toggleFavoritePoi(entry.poi.id) }
                }
            },
            onOpenOnMap = { poi ->
                selectedPoiId = null
                onOpenPoiOnMap(poi)
            },
            onAddPersonalNote = { poi ->
                noteTargetPoiId = poi.id
            },
            onDeleteUserPin = { poi ->
                if (knowledgeRepository != null) {
                    scope.launch {
                        when (knowledgeRepository.deleteUserPoiObservation(poi.id)) {
                            ObservationDeleteResult.DELETED -> {
                                selectedPoiId = null
                                onShowMessage(resources.getString(R.string.intel_delete_success))
                            }
                            ObservationDeleteResult.FORBIDDEN_ORIGIN -> {
                                onShowMessage(resources.getString(R.string.intel_delete_forbidden))
                            }
                            ObservationDeleteResult.BLOCKED_BY_PROTECTED_DEPENDENCY -> {
                                onShowMessage(resources.getString(R.string.intel_delete_blocked))
                            }
                            ObservationDeleteResult.NOT_FOUND -> {
                                selectedPoiId = null
                            }
                        }
                    }
                }
            },
            onDeleteUserNote = { intel ->
                if (knowledgeRepository != null) {
                    scope.launch {
                        when (knowledgeRepository.deleteUserBunkerObservation(intel.id)) {
                            ObservationDeleteResult.DELETED -> {
                                onShowMessage(resources.getString(R.string.intel_delete_success))
                            }
                            ObservationDeleteResult.FORBIDDEN_ORIGIN -> {
                                onShowMessage(resources.getString(R.string.intel_delete_forbidden))
                            }
                            ObservationDeleteResult.BLOCKED_BY_PROTECTED_DEPENDENCY -> {
                                onShowMessage(resources.getString(R.string.intel_delete_blocked))
                            }
                            ObservationDeleteResult.NOT_FOUND -> Unit
                        }
                    }
                }
            },
            onDismiss = { selectedPoiId = null },
            onSpeakRadio = onSpeakRadio,
            onShowMessage = onShowMessage,
        )
    }

    if (showCreatePinSheet) {
        CreateUserPinSheet(
            mapName = activeMap.name,
            modeLabel = state.selectedMode.label,
            onSave = { name, sector, category, notes ->
                showCreatePinSheet = false
                if (knowledgeRepository != null) {
                    val newId = "user-poi-${UUID.randomUUID().toString().take(8)}"
                    val today = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
                    scope.launch {
                        knowledgeRepository.saveUnverifiedPoiObservation(
                            id = newId,
                            mapId = activeMap.id,
                            modeId = state.selectedMode.toStorageModeId(),
                            name = name,
                            category = category,
                            sector = sector,
                            normalizedX = null,
                            normalizedY = null,
                            isAiSuggestion = false,
                            patchId = gameContext.catalogPatchId.orEmpty(),
                            layerId = "surface",
                            notes = notes,
                            updatedAt = today,
                        )
                        selectedPoiId = newId
                    }
                }
            },
            onDismiss = { showCreatePinSheet = false },
        )
    }

    noteTargetPoi?.let { poi ->
        CreateUserBunkerNoteSheet(
            poi = poi,
            onSave = { accessType, accessCode, instructions, validityScope ->
                noteTargetPoiId = null
                if (knowledgeRepository != null) {
                    val newId = "user-intel-${UUID.randomUUID().toString().take(8)}"
                    val today = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
                    scope.launch {
                        knowledgeRepository.saveUnverifiedBunkerObservation(
                            id = newId,
                            poiId = poi.id,
                            accessType = accessType,
                            accessCode = accessCode,
                            instructions = instructions,
                            patchId = gameContext.catalogPatchId.orEmpty(),
                            validityType = validityScope,
                            observedAt = today,
                            isAiSuggestion = false,
                        )
                    }
                }
            },
            onDismiss = { noteTargetPoiId = null },
        )
    }

    selectedScanSnapshot?.let { snapshot ->
        SavedScanDetailSheet(
            snapshot = snapshot,
            activeCatalogPatchId = gameContext.catalogPatchId,
            reevaluator = reevaluator,
            onDeleteScan = { scanId ->
                selectedScanId = null
                if (userStateRepository != null) {
                    scope.launch { userStateRepository.deleteScanSnapshot(scanId) }
                }
            },
            onDismiss = { selectedScanId = null },
        )
    }

    if (showClearHistoryConfirm) {
        AlertDialog(
            onDismissRequest = { showClearHistoryConfirm = false },
            containerColor = ZonePulseColors.raised,
            titleContentColor = ZonePulseColors.text,
            textContentColor = ZonePulseColors.muted,
            title = { Text(stringResource(R.string.intel_clear_scans_confirm_title)) },
            text = { Text(stringResource(R.string.intel_clear_scans_confirm_body)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        showClearHistoryConfirm = false
                        if (userStateRepository != null) {
                            scope.launch { userStateRepository.clearScanHistory() }
                        }
                    },
                ) {
                    Text(
                        text = stringResource(R.string.intel_delete_confirm_action),
                        color = TrustSemanticColors.revokedRed,
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearHistoryConfirm = false }) {
                    Text(stringResource(R.string.intel_delete_cancel_action), color = ZonePulseColors.text)
                }
            },
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun IntelPoiCard(
    entry: IntelPoiEntry,
    isFavorite: Boolean,
    isHero: Boolean = false,
    onToggleFavorite: () -> Unit,
    onClick: () -> Unit,
) {
    val haptic = LocalHapticFeedback.current
    val poi = entry.poi
    val mapName = remember(poi.mapId) {
        GameCatalog.maps.firstOrNull { it.id == poi.mapId }?.name ?: poi.mapId
    }
    val originBorder = TrustSemanticColors.forDataOrigin(poi.dataOrigin).borderColor

    TacticalCard(
        isHighlighted = isHero,
        borderColor = if (isHero) BrandColors.primaryBorder else originBorder,
        onClick = {
            performTacticalHaptic(haptic)
            onClick()
        },
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Top,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (isHero) "TACTICAL INTEL // PRIORITY" else "$mapName · ${poi.category.name}",
                    style = TacticalType.kicker.copy(fontSize = 10.sp),
                    color = if (isHero) BrandColors.primary else ZonePulseColors.amber,
                )
                Spacer(modifier = Modifier.height(3.dp))
                Text(
                    text = poi.name,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = ZonePulseColors.text,
                )
            }
            IconButton(onClick = onToggleFavorite, modifier = Modifier.size(34.dp)) {
                Icon(
                    imageVector = if (isFavorite) Icons.Rounded.Star else Icons.Rounded.StarBorder,
                    contentDescription = null,
                    tint = if (isFavorite) TrustSemanticColors.observationGold else ZonePulseColors.muted,
                )
            }
        }

        Spacer(modifier = Modifier.height(6.dp))
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            DataOriginBadge(origin = poi.dataOrigin)
            if (poi.sector.isNotBlank()) {
                StatusPill(
                    text = "SEKTOR ${poi.sector}",
                    containerColor = ZonePulseColors.raised,
                    borderColor = ZonePulseColors.borderStrong,
                    contentColor = ZonePulseColors.text,
                )
            }
        }

        if (entry.bunkerIntel.isNotEmpty()) {
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = stringResource(R.string.intel_poi_intel_count, entry.bunkerIntel.size),
                style = TacticalType.telemetry,
                color = BrandColors.secondary,
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun IntelZoneCard(zone: MapZoneRecord) {
    val mapName = remember(zone.mapId) {
        GameCatalog.maps.firstOrNull { it.id == zone.mapId }?.name ?: zone.mapId
    }
    TacticalCard(
        borderColor = TrustSemanticColors.forDataOrigin(zone.dataOrigin).borderColor,
    ) {
        TacticalCardHeader(
            title = "$mapName · ${zone.zoneType.name} · ${zone.layerId}",
            titleColor = BrandColors.secondary,
        ) {
            DataOriginBadge(origin = zone.dataOrigin)
        }
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = zone.name,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = ZonePulseColors.text,
        )
        Spacer(modifier = Modifier.height(6.dp))
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            TrustStatusBadge(verificationStatus = zone.verificationStatus)
        }
        if (zone.notes.isNotBlank()) {
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = zone.notes,
                style = MaterialTheme.typography.bodySmall,
                color = ZonePulseColors.muted,
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SavedScanCard(
    snapshot: HistoricalScanSnapshot,
    activeCatalogPatchId: String?,
    locale: Locale,
    onClick: () -> Unit,
) {
    val dateFormat = remember(locale) { SimpleDateFormat("yyyy-MM-dd HH:mm", locale) }
    val patchMismatch = remember(snapshot.patchIdAtScan, activeCatalogPatchId) {
        HistoricalScanReevaluator.computeScanPatchMismatch(
            patchIdAtScan = snapshot.patchIdAtScan,
            currentPatchId = activeCatalogPatchId,
        )
    }

    TacticalCard(
        borderColor = if (patchMismatch) TrustSemanticColors.staleBorder else ZonePulseColors.borderStrong,
        onClick = onClick,
    ) {
        TacticalCardHeader(
            title = "${snapshot.mapId} · ${dateFormat.format(Date(snapshot.scannedAtEpochMs))}",
            titleColor = ZonePulseColors.muted,
        ) {
            StatusPill(
                text = snapshot.trustStatusAtScan,
                containerColor = ZonePulseColors.raised,
                borderColor = ZonePulseColors.borderStrong,
                contentColor = ZonePulseColors.text,
                icon = Icons.Rounded.History,
            )
        }
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = snapshot.titleAtScan.ifBlank { snapshot.normalizedText.ifBlank { snapshot.rawText } },
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = ZonePulseColors.text,
        )
        Spacer(modifier = Modifier.height(6.dp))
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            StatusPill(
                text = stringResource(
                    R.string.intel_scan_patch_at_time,
                    snapshot.patchIdAtScan?.takeIf { it.isNotBlank() }
                        ?: stringResource(R.string.intel_scan_patch_none),
                ),
                containerColor = ZonePulseColors.raised,
                borderColor = ZonePulseColors.border,
                contentColor = ZonePulseColors.muted,
            )
            if (patchMismatch) {
                StatusPill(
                    text = stringResource(R.string.intel_scan_patch_mismatch),
                    containerColor = TrustSemanticColors.staleTint,
                    borderColor = TrustSemanticColors.staleBorder,
                    contentColor = TrustSemanticColors.staleOrange,
                    icon = Icons.Rounded.WarningAmber,
                )
            }
        }
    }
}

@Preview(showBackground = true, backgroundColor = 0xFF090A0D)
@Composable
private fun IntelScreenPreview() {
    ZonePulseTheme {
        IntelScreen(
            state = CompanionUiState(
                gameContext = GameContextState(
                    catalogPatchId = "season-1-reloaded",
                    catalogPatchLabel = "Season 1 Reloaded",
                ),
            ),
            onOpenContextPicker = {},
            onOpenScanner = {},
        )
    }
}
