package com.zonepulse.app.ui.map

import android.content.ClipData
import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.AddLocationAlt
import androidx.compose.material.icons.rounded.CenterFocusStrong
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Clear
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.GridOn
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.Place
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarBorder
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.ClipEntry
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLocale
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zonepulse.app.R
import com.zonepulse.app.data.GameCatalog
import com.zonepulse.app.data.GameMap
import com.zonepulse.app.ui.components.performTacticalHaptic
import com.zonepulse.app.data.GameMode
import com.zonepulse.app.data.knowledge.KnowledgeDataOrigin
import com.zonepulse.app.data.knowledge.ObservationDeleteResult
import com.zonepulse.app.data.knowledge.PoiCategory
import com.zonepulse.app.data.knowledge.PoiRecord
import com.zonepulse.app.ui.components.DataOriginBadge
import com.zonepulse.app.ui.components.EmptyIntelState
import com.zonepulse.app.ui.components.SourceStampRow
import com.zonepulse.app.ui.components.StatusPill
import com.zonepulse.app.ui.components.TacticalCard
import com.zonepulse.app.ui.components.TacticalCardHeader
import com.zonepulse.app.ui.components.TrustStatusBadge
import com.zonepulse.app.ui.intel.CreateUserBunkerNoteSheet
import com.zonepulse.app.ui.intel.CreateUserPinSheet
import com.zonepulse.app.ui.intel.IntelPoiEntry
import com.zonepulse.app.ui.intel.PoiIntelDetailSheet
import com.zonepulse.app.ui.state.CompanionUiState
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

private data class PendingMapPinDraft(
    val normalizedX: Double?,
    val normalizedY: Double?,
    val sector: String,
    val layerId: String,
)

private enum class HajinPinFilter {
    ALL,
    BUNKERS,
    POIS,
    USER_PINS,
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MapScreen(
    state: CompanionUiState,
    onSelectMode: (GameMode) -> Unit,
    onSelectMap: (GameMap) -> Unit,
    onFocusInScanner: () -> Unit,
    modifier: Modifier = Modifier,
    onOpenPoiInIntel: (PoiRecord) -> Unit = {},
    onConsumeFocusTarget: () -> Unit = {},
    onUpdateChecklist: (String, TacticalChecklist) -> Unit = { _, _ -> },
    onShowMessage: (String) -> Unit = {},
    onSpeakRadio: ((String) -> Unit)? = null,
) {
    val context = LocalContext.current
    val resources = LocalResources.current
    val languageCode = LocalLocale.current.platformLocale.language
    val scope = rememberCoroutineScope()

    val catalogData = rememberMapCatalogData()
    val entryPoint = rememberMapInteractiveEntryPoint()
    val knowledgeRepository = entryPoint?.knowledgeRepository()
    val userStateRepository = entryPoint?.userStateRepository()

    var showBriefingSheet by rememberSaveable { mutableStateOf(false) }
    var categoryFilter by rememberSaveable { mutableStateOf(MapFilterCategory.ALL) }
    var originFilter by rememberSaveable { mutableStateOf(MapFilterOrigin.ALL) }
    var isPinPlacementMode by rememberSaveable { mutableStateOf(false) }
    var selectedPoiId by rememberSaveable { mutableStateOf<String?>(null) }
    var selectedHajinPinId by rememberSaveable { mutableStateOf<String?>(null) }
    var hajinPinFilter by rememberSaveable { mutableStateOf(HajinPinFilter.ALL) }
    var showHajinGrid by rememberSaveable { mutableStateOf(true) }
    var noteTargetPoiId by rememberSaveable { mutableStateOf<String?>(null) }
    var pendingPinDraft by remember { mutableStateOf<PendingMapPinDraft?>(null) }
    var searchQuery by rememberSaveable { mutableStateOf("") }
    var selectedSector by rememberSaveable { mutableStateOf<String?>(null) }
    var showFilterSheet by rememberSaveable { mutableStateOf(false) }
    val haptic = LocalHapticFeedback.current

    val mapsForMode = remember(catalogData.maps, state.selectedMode) {
        val roomMaps = catalogData.maps.filter { it.mode == state.selectedMode }
        if (roomMaps.isNotEmpty() || catalogData.isFromRoom) {
            roomMaps
        } else {
            GameCatalog.maps
                .filter { it.mode == state.selectedMode }
                .map { fallback ->
                    MapRotationItem(
                        id = fallback.id,
                        name = fallback.name,
                        mode = fallback.mode,
                        detail = fallback.detail,
                        sourcePublisher = "Call of Duty",
                        sourceUrl = fallback.sourceUrl,
                        checkedAt = fallback.checkedAt,
                    )
                }
        }
    }

    val stateActiveMap = state.activeMap
    val activeMapItem = remember(mapsForMode, stateActiveMap) {
        mapsForMode.firstOrNull { it.id == stateActiveMap.id }
            ?: mapsForMode.firstOrNull()
            ?: MapRotationItem(
                id = stateActiveMap.id,
                name = stateActiveMap.name,
                mode = stateActiveMap.mode,
                detail = stateActiveMap.detail,
                sourcePublisher = "Call of Duty",
                sourceUrl = stateActiveMap.sourceUrl,
                checkedAt = stateActiveMap.checkedAt,
            )
    }

    val geometryPackage = rememberMapGeometryPackage(
        mapId = activeMapItem.id,
        mode = activeMapItem.mode,
        entryPoint = entryPoint,
    )

    val sortedLayers = remember(geometryPackage.layers) {
        geometryPackage.layers.sortedBy { it.order }
    }
    var activeLayerId by rememberSaveable(activeMapItem.id, activeMapItem.mode.name) {
        mutableStateOf(resolveDefaultLayerId(geometryPackage))
    }
    LaunchedEffect(sortedLayers) {
        if (sortedLayers.isNotEmpty() && sortedLayers.none { it.id == activeLayerId }) {
            activeLayerId = resolveDefaultLayerId(geometryPackage)
        }
    }

    val interactiveData = rememberMapInteractiveData(
        mapId = activeMapItem.id,
        mode = activeMapItem.mode,
        activeLayerId = activeLayerId,
        activePatchId = state.gameContext.catalogPatchId,
        geometryPackage = geometryPackage,
        entryPoint = entryPoint,
    )

    // Deep-link focus from Scanner / Intel Hub / Dashboard
    LaunchedEffect(state.mapFocusedPoiId, knowledgeRepository) {
        val focusId = state.mapFocusedPoiId ?: return@LaunchedEffect
        val targetPoi = knowledgeRepository?.getPoiById(focusId)
        if (targetPoi != null && targetPoi.mapId == activeMapItem.id) {
            if (sortedLayers.any { it.id == targetPoi.layerId }) {
                activeLayerId = targetPoi.layerId
            }
            selectedPoiId = targetPoi.id
        } else {
            selectedPoiId = focusId
        }
        onConsumeFocusTarget()
    }

    val filteredPositionedPois = remember(
        interactiveData.positionedPois,
        interactiveData.bunkerIntelByPoi,
        categoryFilter,
        originFilter,
    ) {
        filterMapPois(
            pois = interactiveData.positionedPois,
            bunkerIntelByPoi = interactiveData.bunkerIntelByPoi,
            categoryFilter = categoryFilter,
            originFilter = originFilter,
        )
    }

    val availableSectors = remember(interactiveData.positionedPois) {
        interactiveData.positionedPois.map { it.sector }.filter { it.isNotBlank() }.distinct().sorted()
    }

    val searchFilteredPositionedPois = remember(
        filteredPositionedPois,
        searchQuery,
        selectedSector,
    ) {
        filteredPositionedPois.filter { poi ->
            val queryOk = searchQuery.isBlank() ||
                poi.name.contains(searchQuery, ignoreCase = true) ||
                poi.sector.contains(searchQuery, ignoreCase = true) ||
                poi.category.name.contains(searchQuery, ignoreCase = true)
            val sectorOk = selectedSector.isNullOrBlank() || poi.sector.equals(selectedSector, ignoreCase = true)
            queryOk && sectorOk
        }
    }

    val displayedPositionedPois = remember(searchFilteredPositionedPois, hajinPinFilter) {
        searchFilteredPositionedPois.filter { poi ->
            val isBunker = poi.category in setOf(
                PoiCategory.BUNKER,
                PoiCategory.ACCESS_SYSTEM,
                PoiCategory.KEYCARD_DOOR,
                PoiCategory.SECRET_ROOM,
            )
            when (hajinPinFilter) {
                HajinPinFilter.ALL -> true
                HajinPinFilter.BUNKERS -> isBunker
                HajinPinFilter.POIS -> !isBunker && poi.dataOrigin != KnowledgeDataOrigin.USER_OBSERVATION
                HajinPinFilter.USER_PINS -> poi.dataOrigin == KnowledgeDataOrigin.USER_OBSERVATION
            }
        }
    }

    val hajinPins = buildList {
        listOf(
            0.208 to 0.356,
            0.607 to 0.450,
            0.848 to 0.418,
            0.150 to 0.593,
            0.620 to 0.556,
            0.760 to 0.622,
            0.542 to 0.707,
            0.194 to 0.738,
            0.392 to 0.827,
        ).forEachIndexed { index, (x, y) ->
            if (hajinPinFilter == HajinPinFilter.ALL || hajinPinFilter == HajinPinFilter.BUNKERS) {
                add(
                    HajinMapPin(
                        id = "hajin-bunker-${index + 1}",
                        name = stringResource(R.string.map_hajin_bunker_name, index + 1),
                        normalizedX = x,
                        normalizedY = y,
                        kind = HajinPinKind.BUNKER,
                        tacticHint = stringResource(R.string.map_hajin_bunker_tactic),
                    ),
                )
            }
        }
        listOf(
            0.698 to 0.683,
            0.894 to 0.739,
            0.657 to 0.773,
            0.704 to 0.828,
        ).forEachIndexed { index, (x, y) ->
            if (hajinPinFilter == HajinPinFilter.ALL || hajinPinFilter == HajinPinFilter.POIS) {
                add(
                    HajinMapPin(
                        id = "hajin-point-${index + 1}",
                        name = stringResource(R.string.map_hajin_point_name, index + 1),
                        normalizedX = x,
                        normalizedY = y,
                        kind = HajinPinKind.POI,
                        tacticHint = stringResource(R.string.map_hajin_point_tactic),
                    ),
                )
            }
        }
    }

    val filteredUnplacedPois = remember(
        interactiveData.unplacedPois,
        interactiveData.bunkerIntelByPoi,
        categoryFilter,
        originFilter,
    ) {
        filterMapPois(
            pois = interactiveData.unplacedPois,
            bunkerIntelByPoi = interactiveData.bunkerIntelByPoi,
            categoryFilter = categoryFilter,
            originFilter = originFilter,
        )
    }

    val filteredZones = remember(interactiveData.zones, categoryFilter, originFilter) {
        filterMapZones(
            zones = interactiveData.zones,
            categoryFilter = categoryFilter,
            originFilter = originFilter,
        )
    }

    val allPoisById = remember(interactiveData.positionedPois, interactiveData.unplacedPois) {
        (interactiveData.positionedPois + interactiveData.unplacedPois).associateBy { it.id }
    }
    val selectedPoi = selectedPoiId?.let { allPoisById[it] }
    val selectedHajinPin = hajinPins.firstOrNull { it.id == selectedHajinPinId }
    val noteTargetPoi = noteTargetPoiId?.let { allPoisById[it] }

    val anySheetOpen = showBriefingSheet ||
        selectedPoi != null ||
        selectedHajinPin != null ||
        noteTargetPoi != null ||
        pendingPinDraft != null ||
        isPinPlacementMode

    BackHandler(enabled = anySheetOpen) {
        when {
            noteTargetPoi != null -> noteTargetPoiId = null
            pendingPinDraft != null -> pendingPinDraft = null
            selectedPoi != null -> selectedPoiId = null
            selectedHajinPin != null -> selectedHajinPinId = null
            showBriefingSheet -> showBriefingSheet = false
            isPinPlacementMode -> isPinPlacementMode = false
        }
    }

    val dataDate = catalogData.latestCheckedAt?.takeIf { it.isNotBlank() }
        ?: stringResource(R.string.map_ext_date_unknown)

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            horizontal = TacticalSpacing.screenHorizontal,
            vertical = 12.dp,
        ),
        verticalArrangement = Arrangement.spacedBy(TacticalSpacing.sectionGap),
    ) {
        // Mode switcher & Rules strip
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = stringResource(R.string.map_rotation_kicker),
                        style = TacticalType.kicker,
                        color = BrandColors.secondary,
                        modifier = Modifier.weight(1f),
                    )
                    Surface(
                        modifier = Modifier
                            .heightIn(min = 40.dp)
                            .clip(TacticalShapes.innerTile)
                            .clickable { showBriefingSheet = true },
                        shape = TacticalShapes.innerTile,
                        color = ZonePulseColors.surface,
                        border = BorderStroke(1.dp, BrandColors.secondaryBorder),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Info,
                                contentDescription = null,
                                tint = BrandColors.secondary,
                                modifier = Modifier.size(15.dp),
                            )
                            Text(
                                text = stringResource(R.string.map_ext_briefing_btn),
                                style = TacticalType.kicker.copy(fontSize = 10.sp),
                                color = BrandColors.secondary,
                                maxLines = 1,
                            )
                        }
                    }
                }

                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    GameMode.selectableModes.forEachIndexed { index, mode ->
                        val selected = mode == state.selectedMode
                        SegmentedButton(
                            selected = selected,
                            onClick = { onSelectMode(mode) },
                            shape = SegmentedButtonDefaults.itemShape(
                                index = index,
                                count = GameMode.selectableModes.size,
                                baseShape = TacticalShapes.innerTile,
                            ),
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
                                text = mode.label,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                            )
                        }
                    }
                }

                Surface(
                    shape = TacticalShapes.innerTile,
                    color = ZonePulseColors.surface,
                    border = BorderStroke(1.dp, ZonePulseColors.border),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Storage,
                                contentDescription = null,
                                tint = TrustSemanticColors.observationGold,
                                modifier = Modifier.size(14.dp),
                            )
                            Text(
                                text = stringResource(R.string.map_ext_data_bar, dataDate),
                                style = TacticalType.telemetry.copy(fontSize = 11.sp),
                                color = ZonePulseColors.muted,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        Text(
                            text = "${stringResource(R.string.map_ext_rule_label)} · ${
                                stringResource(verifiedModeRuleRes(state.selectedMode))
                            }",
                            style = MaterialTheme.typography.bodySmall,
                            color = BrandColors.secondary,
                        )
                    }
                }
            }
        }

        // Interactive Calibrated Tactical Grid Card
        item {
            val activeMapFilterCount = remember(categoryFilter, originFilter, selectedSector) {
                var count = 0
                if (categoryFilter != MapFilterCategory.ALL) count++
                if (originFilter != MapFilterOrigin.ALL) count++
                if (selectedSector != null) count++
                count
            }

            TacticalCard(
                borderColor = BrandColors.primaryBorder,
            ) {
                TacticalCardHeader(
                    title = stringResource(R.string.map_grid_kicker),
                    titleColor = BrandColors.primary,
                ) {
                    StatusPill(
                        text = "${stringResource(R.string.map_hajin_map_title)} · ${activeMapItem.mode.label}",
                        containerColor = BrandColors.primaryTint,
                        borderColor = BrandColors.primaryBorder,
                        contentColor = BrandColors.primary,
                        icon = Icons.Rounded.Layers,
                    )
                }

                Spacer(modifier = Modifier.height(8.dp))

                // Compact Tac-Map Control Strip (Layer Switcher + FILTER (N) Button)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    // Layer Switcher
                    if (sortedLayers.isNotEmpty()) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            sortedLayers.forEach { layer ->
                                val selected = layer.id == activeLayerId
                                FilterChip(
                                    selected = selected,
                                    onClick = {
                                        performTacticalHaptic(haptic)
                                        activeLayerId = layer.id
                                    },
                                    label = { Text(layer.label, fontSize = 11.sp) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = BrandColors.primaryTint,
                                        selectedLabelColor = BrandColors.primary,
                                    ),
                                )
                            }
                        }
                    }

                    // Secondary Map Filter Sheet Trigger
                    FilledTonalButton(
                        onClick = {
                            performTacticalHaptic(haptic)
                            showFilterSheet = true
                        },
                        shape = TacticalShapes.innerTile,
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                        colors = ButtonDefaults.filledTonalButtonColors(
                            containerColor = if (activeMapFilterCount > 0) BrandColors.primaryTint else ZonePulseColors.raised,
                            contentColor = if (activeMapFilterCount > 0) BrandColors.primary else ZonePulseColors.text,
                        ),
                    ) {
                        Text(
                            text = if (activeMapFilterCount > 0) {
                                stringResource(R.string.map_filter_btn_count, activeMapFilterCount)
                            } else {
                                stringResource(R.string.map_filter_btn)
                            },
                            style = TacticalType.kicker.copy(fontSize = 10.sp),
                            maxLines = 1,
                        )
                    }
                }

                // Search Input Field (minHeight = 48.dp prevents bottom clipping)
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = {
                        Text(
                            text = stringResource(R.string.map_search_placeholder),
                            style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.5.sp),
                            color = ZonePulseColors.muted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Rounded.Search,
                            contentDescription = null,
                            tint = BrandColors.primary,
                            modifier = Modifier.size(16.dp),
                        )
                    },
                    trailingIcon = {
                        if (searchQuery.isNotEmpty()) {
                            IconButton(onClick = { searchQuery = "" }, modifier = Modifier.size(28.dp)) {
                                Icon(
                                    imageVector = Icons.Rounded.Clear,
                                    contentDescription = null,
                                    tint = ZonePulseColors.muted,
                                    modifier = Modifier.size(14.dp),
                                )
                            }
                        }
                    },
                    singleLine = true,
                    textStyle = MaterialTheme.typography.bodySmall.copy(
                        color = ZonePulseColors.text,
                        fontSize = 13.sp,
                    ),
                    shape = TacticalShapes.innerTile,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = ZonePulseColors.raised,
                        unfocusedContainerColor = ZonePulseColors.raised,
                        focusedBorderColor = BrandColors.primaryBorder,
                        unfocusedBorderColor = ZonePulseColors.border,
                        focusedTextColor = ZonePulseColors.text,
                        unfocusedTextColor = ZonePulseColors.text,
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp),
                )

                if (availableSectors.isNotEmpty()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.GridOn,
                            contentDescription = null,
                            tint = ZonePulseColors.muted,
                            modifier = Modifier.size(14.dp),
                        )
                        FilterChip(
                            selected = selectedSector == null,
                            onClick = { selectedSector = null },
                            label = { Text(stringResource(R.string.map_filter_all_sectors), fontSize = 11.sp) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = BrandColors.primaryTint,
                                selectedLabelColor = BrandColors.primary,
                            ),
                        )
                        availableSectors.forEach { sec ->
                            val sel = sec == selectedSector
                            FilterChip(
                                selected = sel,
                                onClick = { selectedSector = if (sel) null else sec },
                                label = { Text(sec, fontSize = 11.sp) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = BrandColors.secondaryTint,
                                    selectedLabelColor = BrandColors.secondary,
                                ),
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    listOf(
                        HajinPinFilter.ALL to R.string.map_hajin_filter_all,
                        HajinPinFilter.BUNKERS to R.string.map_hajin_filter_bunkers,
                        HajinPinFilter.POIS to R.string.map_hajin_filter_pois,
                        HajinPinFilter.USER_PINS to R.string.map_hajin_filter_user_pins,
                    ).forEach { (filter, labelRes) ->
                        FilterChip(
                            selected = hajinPinFilter == filter,
                            onClick = {
                                hajinPinFilter = filter
                                selectedHajinPinId = null
                            },
                            label = { Text(stringResource(labelRes), fontSize = 10.sp, maxLines = 1) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = BrandColors.primaryTint,
                                selectedLabelColor = BrandColors.primary,
                            ),
                        )
                    }
                    FilterChip(
                        selected = showHajinGrid,
                        onClick = { showHajinGrid = !showHajinGrid },
                        label = { Text(stringResource(R.string.map_hajin_grid_toggle), fontSize = 10.sp, maxLines = 1) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = BrandColors.secondaryTint,
                            selectedLabelColor = BrandColors.secondary,
                        ),
                    )
                }

                Spacer(modifier = Modifier.height(6.dp))

                InteractiveMapCanvas(
                    geometryPackage = interactiveData.geometryPackage,
                    positionedPois = displayedPositionedPois,
                    zones = filteredZones,
                    hajinPins = hajinPins,
                    mapImagePainter = painterResource(R.drawable.hajin_map),
                    mapImageDescription = stringResource(R.string.map_hajin_map_description),
                    showSectorGrid = showHajinGrid,
                    selectedPoiId = selectedPoiId,
                    selectedHajinPinId = selectedHajinPinId,
                    isPinPlacementMode = isPinPlacementMode,
                    onTogglePinPlacementMode = { isPinPlacementMode = !isPinPlacementMode },
                    onSelectPoi = { poi -> selectedPoiId = poi.id },
                    onSelectHajinPin = { pin ->
                        selectedPoiId = null
                        selectedHajinPinId = pin.id
                    },
                    onCreatePinAtCoordinates = { nx, ny, sector ->
                        isPinPlacementMode = false
                        pendingPinDraft = PendingMapPinDraft(
                            normalizedX = nx,
                            normalizedY = ny,
                            sector = sector,
                            layerId = activeLayerId,
                        )
                    },
                    highlightedSector = selectedSector,
                    onClearSelection = { selectedPoiId = null },
                    onDeletePin = { target ->
                        scope.launch {
                            if (knowledgeRepository != null) {
                                val res = knowledgeRepository.deleteUserPoiObservation(target.id)
                                when (res) {
                                    ObservationDeleteResult.DELETED -> {
                                        selectedPoiId = null
                                        onShowMessage(resources.getString(R.string.intel_delete_success))
                                    }
                                    ObservationDeleteResult.FORBIDDEN_ORIGIN ->
                                        onShowMessage(resources.getString(R.string.intel_delete_forbidden))
                                    ObservationDeleteResult.BLOCKED_BY_PROTECTED_DEPENDENCY ->
                                        onShowMessage(resources.getString(R.string.intel_delete_blocked))
                                    ObservationDeleteResult.NOT_FOUND -> selectedPoiId = null
                                }
                            }
                        }
                    },
                    onAddNote = { poi -> noteTargetPoiId = poi.id },
                    onOpenIntel = { poi -> onOpenPoiInIntel(poi) },
                    onShowMessage = onShowMessage,
                )
            }
        }

        // Separate Unplaced / Sector-Only POIs section (never fabricates coordinates!)
        item {
            TacticalCard(borderColor = ZonePulseColors.borderStrong) {
                TacticalCardHeader(
                    title = stringResource(R.string.map_unplaced_kicker, filteredUnplacedPois.size),
                    titleColor = BrandColors.secondary,
                ) {
                    OutlinedButton(
                        onClick = {
                            pendingPinDraft = PendingMapPinDraft(
                                normalizedX = null,
                                normalizedY = null,
                                sector = "",
                                layerId = activeLayerId,
                            )
                        },
                        shape = TacticalShapes.innerTile,
                        border = BorderStroke(1.dp, TrustSemanticColors.observationBorder),
                        colors = ButtonDefaults.outlinedButtonColors(
                            contentColor = TrustSemanticColors.observationGold,
                        ),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                    ) {
                        Icon(Icons.Rounded.AddLocationAlt, contentDescription = null, modifier = Modifier.size(15.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = stringResource(R.string.intel_add_pin_btn),
                            fontSize = 11.sp,
                            maxLines = 1,
                        )
                    }
                }

                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = stringResource(R.string.map_unplaced_desc),
                    style = MaterialTheme.typography.bodySmall,
                    color = ZonePulseColors.muted,
                )
                Spacer(modifier = Modifier.height(8.dp))

                if (filteredUnplacedPois.isEmpty()) {
                    EmptyIntelState(
                        icon = Icons.Rounded.Place,
                        title = stringResource(R.string.map_unplaced_empty, activeMapItem.name, activeMapItem.mode.label),
                        badgeText = activeLayerId.uppercase(),
                        description = stringResource(R.string.map_grid_pin_hint),
                        accentColor = BrandColors.primary,
                    )
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        filteredUnplacedPois.forEach { poi ->
                            val isFav = poi.id in state.favorites.favoritePoiIds
                            val intelCount = interactiveData.bunkerIntelByPoi[poi.id].orEmpty().size
                            Surface(
                                modifier = Modifier.fillMaxWidth(),
                                shape = TacticalShapes.innerTile,
                                color = ZonePulseColors.raised,
                                border = BorderStroke(
                                    1.dp,
                                    TrustSemanticColors.forDataOrigin(poi.dataOrigin).borderColor,
                                ),
                                onClick = { selectedPoiId = poi.id },
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(10.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Column(
                                        modifier = Modifier.weight(1f),
                                        verticalArrangement = Arrangement.spacedBy(4.dp),
                                    ) {
                                        Text(
                                            text = poi.name,
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = ZonePulseColors.text,
                                        )
                                        FlowRow(
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                            verticalArrangement = Arrangement.spacedBy(4.dp),
                                        ) {
                                            DataOriginBadge(origin = poi.dataOrigin)
                                            TrustStatusBadge(verificationStatus = poi.verificationStatus)
                                            if (poi.sector.isNotBlank()) {
                                                StatusPill(
                                                    text = stringResource(R.string.intel_poi_sector_label, poi.sector),
                                                    containerColor = ZonePulseColors.surface,
                                                    borderColor = ZonePulseColors.borderStrong,
                                                    contentColor = ZonePulseColors.text,
                                                )
                                            }
                                        }
                                        Text(
                                            text = "${poi.category.name} · ${stringResource(R.string.intel_poi_intel_count, intelCount)}",
                                            style = TacticalType.telemetry.copy(fontSize = 10.5.sp),
                                            color = ZonePulseColors.muted,
                                        )
                                    }
                                    IconButton(
                                        onClick = {
                                            if (userStateRepository != null) {
                                                scope.launch { userStateRepository.toggleFavoritePoi(poi.id) }
                                            }
                                        },
                                    ) {
                                        Icon(
                                            imageVector = if (isFav) Icons.Rounded.Star else Icons.Rounded.StarBorder,
                                            contentDescription = null,
                                            tint = if (isFav) TrustSemanticColors.observationGold else ZonePulseColors.muted,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Verified Mode Rotation & Sources section header
        item {
            Text(
                text = stringResource(R.string.map_rotation_section_kicker),
                style = TacticalType.kicker,
                color = ZonePulseColors.muted,
            )
        }

        items(mapsForMode, key = { it.id }) { map ->
            val isSelected = map.id == activeMapItem.id
            val checkedLabel = map.checkedAt.takeIf { it.isNotBlank() }
                ?: stringResource(R.string.map_ext_date_unknown)

            TacticalCard(
                borderColor = if (isSelected) BrandColors.primaryBorder else ZonePulseColors.border,
                bracketColor = if (isSelected) {
                    BrandColors.primary.copy(alpha = 0.8f)
                } else {
                    ZonePulseColors.borderStrong
                },
                onClick = { onSelectMap(map.toGameMap()) },
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.Top,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = map.name,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = ZonePulseColors.text,
                        )
                        Spacer(modifier = Modifier.height(3.dp))
                        Text(
                            text = localizedMapDescription(map.id, map.detail),
                            style = MaterialTheme.typography.bodySmall,
                            color = ZonePulseColors.muted,
                        )
                    }
                    StatusPill(
                        text = stringResource(
                            if (isSelected) R.string.map_pill_active else R.string.map_pill_confirmed,
                        ),
                        containerColor = if (isSelected) BrandColors.primaryTint else TrustSemanticColors.verifiedTint,
                        borderColor = if (isSelected) BrandColors.primaryBorder else TrustSemanticColors.verifiedBorder,
                        contentColor = if (isSelected) BrandColors.primary else TrustSemanticColors.verifiedGreen,
                        icon = if (isSelected) Icons.Rounded.CheckCircle else Icons.Rounded.Verified,
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (map.sourceUrl.isNotBlank()) {
                        Row(
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 40.dp)
                                .clip(TacticalShapes.pill)
                                .clickable { openMapExternalUrl(context, map.sourceUrl) }
                                .padding(horizontal = 4.dp, vertical = 4.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            SourceStampRow(
                                sourceUrl = map.sourceUrl,
                                checkedAt = checkedLabel,
                                modifier = Modifier.weight(1f),
                            )
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                                contentDescription = stringResource(R.string.map_ext_tap_source_hint),
                                tint = BrandColors.primary,
                                modifier = Modifier.size(15.dp),
                            )
                        }
                    } else {
                        Text(
                            text = checkedLabel,
                            style = TacticalType.telemetry,
                            color = ZonePulseColors.dim,
                        )
                    }
                }
            }
        }

        item {
            FilledTonalButton(
                onClick = onFocusInScanner,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(46.dp),
                shape = TacticalShapes.innerTile,
                border = BorderStroke(1.dp, BrandColors.primaryBorder),
                colors = ButtonDefaults.filledTonalButtonColors(
                    containerColor = BrandColors.primaryTint,
                    contentColor = BrandColors.primary,
                ),
            ) {
                Icon(
                    imageVector = Icons.Rounded.CenterFocusStrong,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.size(8.dp))
                Text(
                    text = stringResource(R.string.map_btn_focus_scanner),
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }

    if (showBriefingSheet) {
        val allPois = remember(interactiveData.positionedPois, interactiveData.unplacedPois) {
            interactiveData.positionedPois + interactiveData.unplacedPois
        }
        val baseChecklist = remember(
            activeMapItem.id,
            activeMapItem.mode,
            selectedSector,
            allPois,
            interactiveData.bunkerIntelByPoi,
            languageCode,
        ) {
            MapTacticalChecklistBuilder.buildChecklistForMapOrSector(
                mapId = activeMapItem.id,
                mapName = activeMapItem.name,
                modeId = activeMapItem.mode.label,
                sector = selectedSector,
                poisInScope = allPois,
                bunkerIntelByPoi = interactiveData.bunkerIntelByPoi,
                languageCode = languageCode,
            )
        }
        val checklistKey = MapTacticalChecklistBuilder.checklistKey(
            mapId = activeMapItem.id,
            modeId = activeMapItem.mode.name,
            targetId = "briefing:${selectedSector.orEmpty().ifBlank { "all" }}:${baseChecklist.poiId}",
        )
        val currentChecklist = baseChecklist.mergeStepStatesFrom(state.checklistStates[checklistKey])

        MapBriefingSheet(
            activeMap = activeMapItem,
            onFocusInScanner = onFocusInScanner,
            onDismiss = { showBriefingSheet = false },
            selectedSector = selectedSector,
            availablePois = allPois,
            bunkerIntelByPoi = interactiveData.bunkerIntelByPoi,
            checklist = currentChecklist,
            onToggleChecklistStep = { stepId ->
                val latest = baseChecklist.mergeStepStatesFrom(state.checklistStates[checklistKey])
                onUpdateChecklist(checklistKey, latest.toggleStep(stepId))
            },
            onResetChecklist = {
                val latest = baseChecklist.mergeStepStatesFrom(state.checklistStates[checklistKey])
                onUpdateChecklist(checklistKey, latest.reset())
            },
            onSpeakRadio = onSpeakRadio,
            onShowMessage = onShowMessage,
        )
    }

    selectedPoi?.let { poi ->
        val intel = interactiveData.bunkerIntelByPoi[poi.id].orEmpty()
        val basePoiChecklist = remember(poi.id, intel, languageCode) {
            MapTacticalChecklistBuilder.buildChecklistForPoi(
                poiId = poi.id,
                poiName = poi.name,
                categoryName = poi.category.name,
                sector = poi.sector,
                hasDynamicCode = intel.any { it.requiresInMatchVerification },
                hasStaticVerifiedCode = intel.any { it.isPermanent },
                languageCode = languageCode,
            )
        }
        val poiChecklistKey = MapTacticalChecklistBuilder.checklistKey(
            mapId = activeMapItem.id,
            modeId = activeMapItem.mode.name,
            targetId = "poi:${poi.id}",
        )
        val currentPoiChecklist = basePoiChecklist.mergeStepStatesFrom(state.checklistStates[poiChecklistKey])

        PoiIntelDetailSheet(
            entry = IntelPoiEntry(poi = poi, bunkerIntel = intel),
            isFavorite = poi.id in state.favorites.favoritePoiIds,
            onToggleFavorite = {
                if (userStateRepository != null) {
                    scope.launch { userStateRepository.toggleFavoritePoi(poi.id) }
                }
            },
            onOpenOnMap = { selectedPoiId = null },
            onAddPersonalNote = { target ->
                selectedPoiId = null
                noteTargetPoiId = target.id
            },
            onDeleteUserPin = { target ->
                if (knowledgeRepository != null) {
                    scope.launch {
                        val res = knowledgeRepository.deleteUserPoiObservation(target.id)
                        when (res) {
                            ObservationDeleteResult.DELETED -> {
                                selectedPoiId = null
                                onShowMessage(resources.getString(R.string.intel_delete_success))
                            }
                            ObservationDeleteResult.FORBIDDEN_ORIGIN ->
                                onShowMessage(resources.getString(R.string.intel_delete_forbidden))
                            ObservationDeleteResult.BLOCKED_BY_PROTECTED_DEPENDENCY ->
                                onShowMessage(resources.getString(R.string.intel_delete_blocked))
                            ObservationDeleteResult.NOT_FOUND -> selectedPoiId = null
                        }
                    }
                }
            },
            onDeleteUserNote = { note ->
                if (knowledgeRepository != null) {
                    scope.launch {
                        val res = knowledgeRepository.deleteUserBunkerObservation(note.id)
                        when (res) {
                            ObservationDeleteResult.DELETED ->
                                onShowMessage(resources.getString(R.string.intel_delete_success))
                            ObservationDeleteResult.FORBIDDEN_ORIGIN ->
                                onShowMessage(resources.getString(R.string.intel_delete_forbidden))
                            ObservationDeleteResult.BLOCKED_BY_PROTECTED_DEPENDENCY ->
                                onShowMessage(resources.getString(R.string.intel_delete_blocked))
                            ObservationDeleteResult.NOT_FOUND -> Unit
                        }
                    }
                }
            },
            onDismiss = { selectedPoiId = null },
            showOpenOnMapButton = false,
            onOpenInIntel = { target ->
                selectedPoiId = null
                onOpenPoiInIntel(target)
            },
            onOpenInScanner = {
                selectedPoiId = null
                onFocusInScanner()
            },
            onSpeakRadio = onSpeakRadio,
            onShowMessage = onShowMessage,
            checklist = currentPoiChecklist,
            onToggleChecklistStep = { stepId ->
                val latest = basePoiChecklist.mergeStepStatesFrom(state.checklistStates[poiChecklistKey])
                onUpdateChecklist(poiChecklistKey, latest.toggleStep(stepId))
            },
            onResetChecklist = {
                val latest = basePoiChecklist.mergeStepStatesFrom(state.checklistStates[poiChecklistKey])
                onUpdateChecklist(poiChecklistKey, latest.reset())
            },
        )
    }

    selectedHajinPin?.let { pin ->
        HajinPinDetailSheet(
            pin = pin,
            sector = computeSectorFromNormalized(
                normalizedX = pin.normalizedX,
                normalizedY = pin.normalizedY,
                columns = 8,
                rows = 8,
            ),
            onDismiss = { selectedHajinPinId = null },
            onShowMessage = onShowMessage,
        )
    }

    pendingPinDraft?.let { draft ->
        CreateUserPinSheet(
            mapName = activeMapItem.name,
            modeLabel = activeMapItem.mode.label,
            initialSector = draft.sector,
            normalizedX = draft.normalizedX,
            normalizedY = draft.normalizedY,
            layerId = draft.layerId,
            onSave = { name, sector, category, notes ->
                pendingPinDraft = null
                if (knowledgeRepository != null) {
                    scope.launch {
                        val today = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
                        val newId = "user-pin-${UUID.randomUUID()}"
                        knowledgeRepository.saveUnverifiedPoiObservation(
                            id = newId,
                            mapId = activeMapItem.id,
                            modeId = activeMapItem.mode.name.let {
                                when (activeMapItem.mode) {
                                    GameMode.BattleRoyale -> "BATTLE_ROYALE"
                                    GameMode.Resurgence -> "RESURGENCE"
                                    GameMode.Dmz -> "DMZ"
                                }
                            },
                            name = name,
                            category = category,
                            sector = sector,
                            normalizedX = draft.normalizedX,
                            normalizedY = draft.normalizedY,
                            isAiSuggestion = false,
                            patchId = state.gameContext.catalogPatchId.orEmpty(),
                            layerId = draft.layerId,
                            notes = notes,
                            updatedAt = today,
                        )
                        selectedPoiId = newId
                    }
                }
            },
            onDismiss = { pendingPinDraft = null },
        )
    }

    noteTargetPoi?.let { target ->
        CreateUserBunkerNoteSheet(
            poi = target,
            onSave = { accessType, accessCode, instructions, validityScope ->
                noteTargetPoiId = null
                if (knowledgeRepository != null) {
                    scope.launch {
                        val today = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
                        knowledgeRepository.saveUnverifiedBunkerObservation(
                            id = "user-note-${UUID.randomUUID()}",
                            poiId = target.id,
                            accessType = accessType,
                            accessCode = accessCode,
                            instructions = instructions,
                            patchId = state.gameContext.catalogPatchId.orEmpty(),
                            validityType = validityScope,
                            observedAt = today,
                            isAiSuggestion = false,
                        )
                        selectedPoiId = target.id
                    }
                }
            },
            onDismiss = { noteTargetPoiId = null },
        )
    }

    if (showFilterSheet) {
        MapFilterSheet(
            categoryFilter = categoryFilter,
            onSelectCategory = { categoryFilter = it },
            originFilter = originFilter,
            onSelectOrigin = { originFilter = it },
            selectedSector = selectedSector,
            availableSectors = availableSectors,
            onSelectSector = { selectedSector = it },
            onDismiss = { showFilterSheet = false },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun HajinPinDetailSheet(
    pin: HajinMapPin,
    sector: String,
    onDismiss: () -> Unit,
    onShowMessage: (String) -> Unit,
) {
    val clipboard = LocalClipboard.current
    val resources = LocalResources.current
    val scope = rememberCoroutineScope()
    val code = pin.accessCode?.takeIf(String::isNotBlank)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = ZonePulseColors.surface,
        contentColor = ZonePulseColors.text,
        dragHandle = { BottomSheetDefaults.DragHandle(color = ZonePulseColors.borderStrong) },
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 18.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = stringResource(R.string.map_hajin_detail_kicker),
                style = TacticalType.kicker,
                color = BrandColors.primary,
            )
            Text(
                text = pin.name,
                style = MaterialTheme.typography.titleLarge,
                color = ZonePulseColors.text,
                fontWeight = FontWeight.Bold,
            )
            StatusPill(
                text = stringResource(R.string.map_hajin_sector, sector),
                containerColor = ZonePulseColors.raised,
                borderColor = ZonePulseColors.borderStrong,
                contentColor = ZonePulseColors.text,
            )

            if (pin.kind == HajinPinKind.BUNKER) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = stringResource(R.string.map_hajin_bunker_code_label),
                        style = TacticalType.kicker,
                        color = BrandColors.secondary,
                    )
                    if (code != null) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = code,
                                style = TacticalType.telemetry,
                                color = TrustSemanticColors.verifiedGreen,
                            )
                            OutlinedButton(
                                onClick = {
                                    scope.launch {
                                        clipboard.setClipEntry(
                                            ClipEntry(ClipData.newPlainText("Bunker code", code)),
                                        )
                                        onShowMessage(resources.getString(R.string.map_hajin_code_copied))
                                    }
                                },
                                shape = TacticalShapes.innerTile,
                            ) {
                                Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(stringResource(R.string.map_hajin_copy_code))
                            }
                        }
                    } else {
                        Text(
                            text = stringResource(R.string.map_hajin_code_unavailable),
                            style = MaterialTheme.typography.bodySmall,
                            color = ZonePulseColors.muted,
                        )
                        OutlinedButton(
                            onClick = {},
                            enabled = false,
                            shape = TacticalShapes.innerTile,
                        ) {
                            Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(stringResource(R.string.map_hajin_copy_code))
                        }
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = stringResource(R.string.map_hajin_tactic_label),
                    style = TacticalType.kicker,
                    color = BrandColors.secondary,
                )
                Text(
                    text = pin.tacticHint,
                    style = MaterialTheme.typography.bodyMedium,
                    color = ZonePulseColors.text,
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MapFilterSheet(
    categoryFilter: MapFilterCategory,
    onSelectCategory: (MapFilterCategory) -> Unit,
    originFilter: MapFilterOrigin,
    onSelectOrigin: (MapFilterOrigin) -> Unit,
    selectedSector: String?,
    availableSectors: List<String>,
    onSelectSector: (String?) -> Unit,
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
                text = stringResource(R.string.map_filter_sheet_title),
                style = TacticalType.kicker,
                color = BrandColors.primary,
            )

            Text(
                text = stringResource(R.string.map_filter_category_title),
                style = TacticalType.kicker.copy(fontSize = 10.sp),
                color = ZonePulseColors.muted,
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                MapFilterCategory.entries.forEach { cat ->
                    FilterChip(
                        selected = categoryFilter == cat,
                        onClick = { onSelectCategory(cat) },
                        label = { Text(stringResource(cat.labelRes), fontSize = 11.5.sp) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = BrandColors.secondaryTint,
                            selectedLabelColor = BrandColors.secondary,
                        ),
                    )
                }
            }

            Text(
                text = stringResource(R.string.map_filter_origin_title),
                style = TacticalType.kicker.copy(fontSize = 10.sp),
                color = ZonePulseColors.muted,
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                MapFilterOrigin.entries.forEach { origin ->
                    FilterChip(
                        selected = originFilter == origin,
                        onClick = { onSelectOrigin(origin) },
                        label = { Text(stringResource(origin.labelRes), fontSize = 11.5.sp) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = BrandColors.primaryTint,
                            selectedLabelColor = BrandColors.primary,
                        ),
                    )
                }
            }

            if (availableSectors.isNotEmpty()) {
                Text(
                    text = stringResource(R.string.map_filter_sector_title),
                    style = TacticalType.kicker.copy(fontSize = 10.sp),
                    color = ZonePulseColors.muted,
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    FilterChip(
                        selected = selectedSector == null,
                        onClick = { onSelectSector(null) },
                        label = { Text(stringResource(R.string.map_filter_all_sectors), fontSize = 11.sp) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = BrandColors.primaryTint,
                            selectedLabelColor = BrandColors.primary,
                        ),
                    )
                    availableSectors.forEach { sec ->
                        val sel = sec == selectedSector
                        FilterChip(
                            selected = sel,
                            onClick = { onSelectSector(if (sel) null else sec) },
                            label = { Text(sec, fontSize = 11.sp) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = BrandColors.secondaryTint,
                                selectedLabelColor = BrandColors.secondary,
                            ),
                        )
                    }
                }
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
                Text(stringResource(R.string.map_filter_apply_btn), fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Preview(showBackground = true, backgroundColor = 0xFF090A0D)
@Composable
private fun MapScreenPreview() {
    ZonePulseTheme {
        MapScreen(
            state = CompanionUiState(),
            onSelectMode = {},
            onSelectMap = {},
            onFocusInScanner = {},
        )
    }
}
