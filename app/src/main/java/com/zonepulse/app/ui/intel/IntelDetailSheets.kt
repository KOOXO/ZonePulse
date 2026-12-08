package com.zonepulse.app.ui.intel

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Map
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarBorder
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalLocale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zonepulse.app.R
import com.zonepulse.app.data.GameCatalog
import com.zonepulse.app.data.knowledge.BunkerAccessType
import com.zonepulse.app.data.knowledge.BunkerIntelRecord
import com.zonepulse.app.data.knowledge.CodeValidityScope
import com.zonepulse.app.data.knowledge.KnowledgeDataOrigin
import com.zonepulse.app.data.knowledge.PoiCategory
import com.zonepulse.app.data.knowledge.PoiRecord
import com.zonepulse.app.data.prefs.HistoricalScanSnapshot
import com.zonepulse.app.scanner.HistoricalScanReevaluation
import com.zonepulse.app.scanner.HistoricalScanReevaluator
import com.zonepulse.app.scanner.ScannerTrustStatus
import com.zonepulse.app.ui.components.DataOriginBadge
import com.zonepulse.app.ui.components.SourceStampRow
import com.zonepulse.app.ui.components.StatusPill
import com.zonepulse.app.ui.components.TacticalCard
import com.zonepulse.app.ui.components.TacticalCardHeader
import com.zonepulse.app.ui.components.TrustStatusBadge
import com.zonepulse.app.ui.map.MapTacticalChecklistBuilder
import com.zonepulse.app.ui.map.TacticalChecklist
import com.zonepulse.app.ui.map.TacticalChecklistCard
import com.zonepulse.app.ui.theme.BrandColors
import com.zonepulse.app.ui.theme.TacticalShapes
import com.zonepulse.app.ui.theme.TacticalType
import com.zonepulse.app.ui.theme.TrustSemanticColors
import com.zonepulse.app.ui.theme.ZonePulseColors
import java.text.SimpleDateFormat
import java.util.Date

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
internal fun PoiIntelDetailSheet(
    entry: IntelPoiEntry,
    isFavorite: Boolean,
    onToggleFavorite: () -> Unit,
    onOpenOnMap: (PoiRecord) -> Unit,
    onAddPersonalNote: (PoiRecord) -> Unit,
    onDeleteUserPin: (PoiRecord) -> Unit,
    onDeleteUserNote: (BunkerIntelRecord) -> Unit,
    onDismiss: () -> Unit,
    showOpenOnMapButton: Boolean = true,
    onOpenInIntel: ((PoiRecord) -> Unit)? = null,
    onOpenInScanner: (() -> Unit)? = null,
    onSpeakRadio: ((String) -> Unit)? = null,
    onShowMessage: ((String) -> Unit)? = null,
    checklist: TacticalChecklist? = null,
    onToggleChecklistStep: ((String) -> Unit)? = null,
    onResetChecklist: (() -> Unit)? = null,
) {
    val poi = entry.poi
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var confirmDeletePin by remember { mutableStateOf(false) }
    var notePendingDelete by remember { mutableStateOf<BunkerIntelRecord?>(null) }
    val languageCode = LocalLocale.current.platformLocale.language
    var localChecklist by remember(poi.id, entry.bunkerIntel, languageCode) {
        mutableStateOf(
            MapTacticalChecklistBuilder.buildChecklistForPoi(
                poiId = poi.id,
                poiName = poi.name,
                categoryName = poi.category.name,
                sector = poi.sector,
                hasDynamicCode = entry.bunkerIntel.any { it.requiresInMatchVerification },
                hasStaticVerifiedCode = entry.bunkerIntel.any { it.isPermanent },
                languageCode = languageCode,
            ),
        )
    }
    val effectiveChecklist = checklist ?: localChecklist

    val mapLabel = remember(poi.mapId) {
        GameCatalog.maps.firstOrNull { it.id == poi.mapId }?.name ?: poi.mapId
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = ZonePulseColors.surface,
        contentColor = ZonePulseColors.text,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "$mapLabel · ${poi.modeId} · ${poi.category.name}",
                        style = TacticalType.kicker,
                        color = BrandColors.primary,
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = poi.name,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = ZonePulseColors.text,
                    )
                }
                IconButton(onClick = onToggleFavorite) {
                    Icon(
                        imageVector = if (isFavorite) Icons.Rounded.Star else Icons.Rounded.StarBorder,
                        contentDescription = stringResource(
                            if (isFavorite) R.string.intel_poi_favorite_remove else R.string.intel_poi_favorite_add,
                        ),
                        tint = if (isFavorite) TrustSemanticColors.observationGold else ZonePulseColors.muted,
                    )
                }
            }

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                DataOriginBadge(origin = poi.dataOrigin)
                TrustStatusBadge(verificationStatus = poi.verificationStatus)
                if (poi.sector.isNotBlank()) {
                    StatusPill(
                        text = stringResource(R.string.intel_poi_sector_label, poi.sector),
                        containerColor = ZonePulseColors.raised,
                        borderColor = ZonePulseColors.borderStrong,
                        contentColor = ZonePulseColors.text,
                    )
                }
            }

            val coordText = if (poi.hasCoordinates) {
                stringResource(R.string.intel_poi_coords, poi.normalizedX!!, poi.normalizedY!!, poi.layerId)
            } else {
                stringResource(R.string.intel_poi_unplaced)
            }
            Text(
                text = coordText,
                style = TacticalType.telemetry,
                color = ZonePulseColors.muted,
            )

            if (poi.notes.isNotBlank()) {
                Text(
                    text = poi.notes,
                    style = MaterialTheme.typography.bodySmall,
                    color = ZonePulseColors.text,
                )
            }

            if (!poi.sourceUrl.isNullOrBlank()) {
                SourceStampRow(
                    sourceUrl = poi.sourceUrl,
                    checkedAt = poi.checkedAt ?: poi.updatedAt,
                )
            }

            // Tactical Field Checklist for Bunker / Keycard / Easter Egg / Rotation
            TacticalChecklistCard(
                checklist = effectiveChecklist,
                onToggleStep = { stepId ->
                    if (onToggleChecklistStep != null) {
                        onToggleChecklistStep(stepId)
                    } else {
                        localChecklist = localChecklist.toggleStep(stepId)
                    }
                },
                onResetChecklist = {
                    if (onResetChecklist != null) {
                        onResetChecklist()
                    } else {
                        localChecklist = localChecklist.reset()
                    }
                },
                onSpeakRadio = onSpeakRadio,
                onShowMessage = onShowMessage,
            )

            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (showOpenOnMapButton) {
                    OutlinedButton(
                        onClick = { onOpenOnMap(poi) },
                        shape = TacticalShapes.innerTile,
                        border = BorderStroke(1.dp, BrandColors.primaryBorder),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = BrandColors.primary),
                    ) {
                        Icon(Icons.Rounded.Map, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(text = stringResource(R.string.intel_poi_open_map_btn), maxLines = 1)
                    }
                }
                if (onOpenInIntel != null) {
                    OutlinedButton(
                        onClick = { onOpenInIntel(poi) },
                        shape = TacticalShapes.innerTile,
                        border = BorderStroke(1.dp, BrandColors.primaryBorder),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = BrandColors.primary),
                    ) {
                        Text(text = stringResource(R.string.map_poi_open_intel_btn), maxLines = 1)
                    }
                }
                if (onOpenInScanner != null) {
                    OutlinedButton(
                        onClick = onOpenInScanner,
                        shape = TacticalShapes.innerTile,
                        border = BorderStroke(1.dp, BrandColors.secondaryBorder),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = BrandColors.secondary),
                    ) {
                        Text(text = stringResource(R.string.map_poi_open_scanner_btn), maxLines = 1)
                    }
                }

                Button(
                    onClick = { onAddPersonalNote(poi) },
                    shape = TacticalShapes.innerTile,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = TrustSemanticColors.observationTint,
                        contentColor = TrustSemanticColors.observationGold,
                    ),
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(text = stringResource(R.string.intel_poi_add_note_btn), maxLines = 1)
                }
            }

            HorizontalDivider(color = ZonePulseColors.border)

            Text(
                text = stringResource(R.string.intel_poi_intel_count, entry.bunkerIntel.size),
                style = TacticalType.kicker,
                color = BrandColors.secondary,
            )

            if (entry.bunkerIntel.isEmpty()) {
                Text(
                    text = stringResource(R.string.intel_poi_no_intel),
                    style = MaterialTheme.typography.bodySmall,
                    color = ZonePulseColors.muted,
                )
            } else {
                entry.bunkerIntel.forEach { intel ->
                    BunkerIntelDetailCard(
                        intel = intel,
                        onShowMessage = onShowMessage,
                        onDeleteClick = if (intel.dataOrigin == KnowledgeDataOrigin.USER_OBSERVATION) {
                            { notePendingDelete = intel }
                        } else {
                            null
                        },
                    )
                }
            }

            // Guarded deletion ONLY for own USER_OBSERVATION POI pins
            if (poi.dataOrigin == KnowledgeDataOrigin.USER_OBSERVATION) {
                OutlinedButton(
                    onClick = { confirmDeletePin = true },
                    modifier = Modifier.fillMaxWidth(),
                    shape = TacticalShapes.innerTile,
                    border = BorderStroke(1.dp, TrustSemanticColors.revokedBorder),
                    colors = ButtonDefaults.outlinedButtonColors(
                        contentColor = TrustSemanticColors.revokedRed,
                    ),
                ) {
                    Icon(Icons.Rounded.DeleteOutline, contentDescription = null, modifier = Modifier.size(17.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(text = stringResource(R.string.intel_poi_delete_btn))
                }
            }
        }
    }

    if (confirmDeletePin) {
        AlertDialog(
            onDismissRequest = { confirmDeletePin = false },
            containerColor = ZonePulseColors.raised,
            titleContentColor = ZonePulseColors.text,
            textContentColor = ZonePulseColors.muted,
            title = { Text(stringResource(R.string.intel_delete_pin_confirm_title)) },
            text = { Text(stringResource(R.string.intel_delete_pin_confirm_body, poi.name)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        confirmDeletePin = false
                        onDeleteUserPin(poi)
                    },
                ) {
                    Text(
                        text = stringResource(R.string.intel_delete_confirm_action),
                        color = TrustSemanticColors.revokedRed,
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmDeletePin = false }) {
                    Text(stringResource(R.string.intel_delete_cancel_action), color = ZonePulseColors.text)
                }
            },
        )
    }

    notePendingDelete?.let { pending ->
        AlertDialog(
            onDismissRequest = { notePendingDelete = null },
            containerColor = ZonePulseColors.raised,
            titleContentColor = ZonePulseColors.text,
            textContentColor = ZonePulseColors.muted,
            title = { Text(stringResource(R.string.intel_delete_note_confirm_title)) },
            text = { Text(stringResource(R.string.intel_delete_note_confirm_body)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        notePendingDelete = null
                        onDeleteUserNote(pending)
                    },
                ) {
                    Text(
                        text = stringResource(R.string.intel_delete_confirm_action),
                        color = TrustSemanticColors.revokedRed,
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { notePendingDelete = null }) {
                    Text(stringResource(R.string.intel_delete_cancel_action), color = ZonePulseColors.text)
                }
            },
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun BunkerIntelDetailCard(
    intel: BunkerIntelRecord,
    onDeleteClick: (() -> Unit)?,
    onShowMessage: ((String) -> Unit)? = null,
) {
    val clipboard = LocalClipboardManager.current
    val copiedCodeMessage = stringResource(R.string.map_hajin_code_copied)
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = TacticalShapes.innerTile,
        color = ZonePulseColors.raised,
        border = BorderStroke(
            1.dp,
            TrustSemanticColors.forDataOrigin(intel.dataOrigin).borderColor,
        ),
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                FlowRow(
                    modifier = Modifier.weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    DataOriginBadge(origin = intel.dataOrigin)
                    TrustStatusBadge(verificationStatus = intel.verificationStatus)
                    TrustStatusBadge(freshnessStatus = intel.freshness)
                }
                if (onDeleteClick != null) {
                    IconButton(onClick = onDeleteClick, modifier = Modifier.size(32.dp)) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteOutline,
                            contentDescription = stringResource(R.string.intel_delete_confirm_action),
                            tint = TrustSemanticColors.revokedRed,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (intel.accessCode.isNotBlank()) {
                    StatusPill(
                        text = intel.accessCode,
                        containerColor = ZonePulseColors.surface,
                        borderColor = if (intel.isPermanent) {
                            TrustSemanticColors.verifiedBorder
                        } else {
                            TrustSemanticColors.aiBorder
                        },
                        contentColor = if (intel.isPermanent) {
                            TrustSemanticColors.verifiedGreen
                        } else {
                            TrustSemanticColors.aiAmber
                        },
                        icon = Icons.Rounded.Lock,
                    )
                    TextButton(
                        onClick = {
                            clipboard.setText(AnnotatedString(intel.accessCode))
                            onShowMessage?.invoke(copiedCodeMessage)
                        },
                    ) {
                        Text(stringResource(R.string.map_hajin_copy_code))
                    }
                }
                Text(
                    text = "${intel.accessType.name} · ${intel.validityType.name}",
                    style = TacticalType.telemetry,
                    color = ZonePulseColors.muted,
                )
            }

            if (intel.isPermanent) {
                StatusPill(
                    text = stringResource(R.string.intel_permanent_badge),
                    containerColor = TrustSemanticColors.verifiedTint,
                    borderColor = TrustSemanticColors.verifiedBorder,
                    contentColor = TrustSemanticColors.verifiedGreen,
                    icon = Icons.Rounded.Verified,
                )
            } else if (intel.requiresInMatchVerification) {
                Text(
                    text = stringResource(R.string.intel_in_match_verify_note),
                    style = MaterialTheme.typography.bodySmall,
                    color = TrustSemanticColors.aiAmber,
                )
            }

            if (intel.instructions.isNotBlank()) {
                Text(
                    text = intel.instructions,
                    style = MaterialTheme.typography.bodySmall,
                    color = ZonePulseColors.text,
                )
            }

            if (!intel.sourceUrl.isNullOrBlank()) {
                SourceStampRow(
                    sourceUrl = intel.sourceUrl,
                    checkedAt = intel.verifiedAt,
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
internal fun CreateUserPinSheet(
    mapName: String,
    modeLabel: String,
    onSave: (name: String, sector: String, category: PoiCategory, notes: String) -> Unit,
    onDismiss: () -> Unit,
    initialSector: String = "",
    normalizedX: Double? = null,
    normalizedY: Double? = null,
    layerId: String = "surface",
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var name by remember { mutableStateOf("") }
    var sector by remember(initialSector) { mutableStateOf(initialSector) }
    var notes by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf(PoiCategory.BUNKER) }
    val selectableCategories = remember {
        listOf(
            PoiCategory.BUNKER,
            PoiCategory.ACCESS_SYSTEM,
            PoiCategory.KEYCARD_DOOR,
            PoiCategory.SECRET_ROOM,
            PoiCategory.LANDMARK,
            PoiCategory.EXFIL,
        )
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = ZonePulseColors.surface,
        contentColor = ZonePulseColors.text,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = stringResource(R.string.intel_create_pin_title),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = ZonePulseColors.text,
            )
            Text(
                text = stringResource(R.string.intel_create_pin_subtitle, mapName, modeLabel),
                style = MaterialTheme.typography.bodySmall,
                color = TrustSemanticColors.observationGold,
            )
            if (normalizedX != null && normalizedY != null) {
                StatusPill(
                    text = stringResource(R.string.intel_poi_coords, normalizedX, normalizedY, layerId),
                    containerColor = TrustSemanticColors.observationTint,
                    borderColor = TrustSemanticColors.observationBorder,
                    contentColor = TrustSemanticColors.observationGold,
                )
            }

            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text(stringResource(R.string.intel_create_pin_name_label)) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            OutlinedTextField(
                value = sector,
                onValueChange = { sector = it },
                label = { Text(stringResource(R.string.intel_create_pin_sector_label)) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )

            Text(
                text = stringResource(R.string.intel_create_pin_category_label),
                style = TacticalType.kicker,
                color = ZonePulseColors.muted,
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                selectableCategories.forEach { category ->
                    FilterChip(
                        selected = selectedCategory == category,
                        onClick = { selectedCategory = category },
                        label = { Text(category.name, fontSize = 11.sp) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = TrustSemanticColors.observationTint,
                            selectedLabelColor = TrustSemanticColors.observationGold,
                        ),
                    )
                }
            }

            OutlinedTextField(
                value = notes,
                onValueChange = { notes = it },
                label = { Text(stringResource(R.string.intel_create_pin_notes_label)) },
                minLines = 2,
                maxLines = 4,
                modifier = Modifier.fillMaxWidth(),
            )

            Button(
                onClick = { onSave(name.trim(), sector.trim(), selectedCategory, notes.trim()) },
                enabled = name.trim().isNotEmpty(),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(46.dp),
                shape = TacticalShapes.innerTile,
                colors = ButtonDefaults.buttonColors(
                    containerColor = BrandColors.primary,
                    contentColor = ZonePulseColors.background,
                ),
            ) {
                Text(stringResource(R.string.intel_create_pin_save), fontWeight = FontWeight.Bold)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
internal fun CreateUserBunkerNoteSheet(
    poi: PoiRecord,
    onSave: (
        accessType: BunkerAccessType,
        accessCode: String,
        instructions: String,
        validityScope: CodeValidityScope,
    ) -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var accessType by remember { mutableStateOf(BunkerAccessType.STATIC_CODE) }
    var accessCode by remember { mutableStateOf("") }
    var instructions by remember { mutableStateOf("") }
    var validityScope by remember { mutableStateOf(CodeValidityScope.SEASONAL) }

    val selectableTypes = remember {
        listOf(
            BunkerAccessType.STATIC_CODE,
            BunkerAccessType.SEASONAL_CODE,
            BunkerAccessType.DYNAMIC_MATCH_CODE,
            BunkerAccessType.KEYCARD,
            BunkerAccessType.PUZZLE,
        )
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = ZonePulseColors.surface,
        contentColor = ZonePulseColors.text,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = stringResource(R.string.intel_create_note_title),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = ZonePulseColors.text,
            )
            Text(
                text = stringResource(R.string.intel_create_note_subtitle, poi.name),
                style = MaterialTheme.typography.bodySmall,
                color = TrustSemanticColors.observationGold,
            )

            Text(
                text = stringResource(R.string.intel_create_note_type_label),
                style = TacticalType.kicker,
                color = ZonePulseColors.muted,
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                selectableTypes.forEach { type ->
                    FilterChip(
                        selected = accessType == type,
                        onClick = {
                            accessType = type
                            if (type == BunkerAccessType.DYNAMIC_MATCH_CODE) {
                                validityScope = CodeValidityScope.DYNAMIC
                            }
                        },
                        label = { Text(type.name, fontSize = 11.sp) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = TrustSemanticColors.observationTint,
                            selectedLabelColor = TrustSemanticColors.observationGold,
                        ),
                    )
                }
            }

            OutlinedTextField(
                value = accessCode,
                onValueChange = { accessCode = it },
                label = { Text(stringResource(R.string.intel_create_note_code_label)) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            OutlinedTextField(
                value = instructions,
                onValueChange = { instructions = it },
                label = { Text(stringResource(R.string.intel_create_note_instructions_label)) },
                minLines = 2,
                maxLines = 4,
                modifier = Modifier.fillMaxWidth(),
            )

            Text(
                text = stringResource(R.string.intel_create_note_validity_label),
                style = TacticalType.kicker,
                color = ZonePulseColors.muted,
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                CodeValidityScope.entries.forEach { scope ->
                    val enabled = accessType != BunkerAccessType.DYNAMIC_MATCH_CODE ||
                        scope == CodeValidityScope.DYNAMIC
                    FilterChip(
                        selected = validityScope == scope,
                        enabled = enabled,
                        onClick = { validityScope = scope },
                        label = { Text(scope.name, fontSize = 11.sp) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = TrustSemanticColors.observationTint,
                            selectedLabelColor = TrustSemanticColors.observationGold,
                        ),
                    )
                }
            }

            Button(
                onClick = { onSave(accessType, accessCode.trim(), instructions.trim(), validityScope) },
                enabled = accessCode.trim().isNotEmpty() || instructions.trim().isNotEmpty(),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(46.dp),
                shape = TacticalShapes.innerTile,
                colors = ButtonDefaults.buttonColors(
                    containerColor = BrandColors.primary,
                    contentColor = ZonePulseColors.background,
                ),
            ) {
                Text(stringResource(R.string.intel_create_note_save), fontWeight = FontWeight.Bold)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
internal fun SavedScanDetailSheet(
    snapshot: HistoricalScanSnapshot,
    activeCatalogPatchId: String?,
    reevaluator: HistoricalScanReevaluator?,
    onDeleteScan: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val locale = LocalLocale.current.platformLocale
    val languageCode = locale.language
    val dateFormat = remember(locale) { SimpleDateFormat("yyyy-MM-dd HH:mm", locale) }

    var reevaluation by remember(snapshot.scanId, activeCatalogPatchId) {
        mutableStateOf<HistoricalScanReevaluation?>(null)
    }

    LaunchedEffect(snapshot, activeCatalogPatchId, reevaluator) {
        if (reevaluator != null) {
            reevaluation = reevaluator.reevaluate(
                snapshot = snapshot,
                activePatchId = activeCatalogPatchId,
                languageCode = languageCode,
            )
        }
    }

    val immediatePatchMismatch = remember(snapshot.patchIdAtScan, activeCatalogPatchId) {
        HistoricalScanReevaluator.computeScanPatchMismatch(
            patchIdAtScan = snapshot.patchIdAtScan,
            currentPatchId = activeCatalogPatchId,
        )
    }
    val patchMismatch = reevaluation?.isPatchMismatch ?: immediatePatchMismatch

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = ZonePulseColors.surface,
        contentColor = ZonePulseColors.text,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = snapshot.titleAtScan.ifBlank { snapshot.normalizedText.ifBlank { snapshot.rawText } },
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = ZonePulseColors.text,
            )
            Text(
                text = "${snapshot.mapId} · ${snapshot.modeId} · ${dateFormat.format(Date(snapshot.scannedAtEpochMs))}",
                style = TacticalType.telemetry,
                color = ZonePulseColors.muted,
            )

            if (patchMismatch) {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = TacticalShapes.innerTile,
                    color = TrustSemanticColors.staleTint,
                    border = BorderStroke(1.dp, TrustSemanticColors.staleBorder),
                ) {
                    Row(
                        modifier = Modifier.padding(10.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.WarningAmber,
                            contentDescription = null,
                            tint = TrustSemanticColors.staleOrange,
                            modifier = Modifier.size(18.dp),
                        )
                        Text(
                            text = stringResource(R.string.intel_scan_patch_mismatch),
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.SemiBold,
                            color = TrustSemanticColors.staleOrange,
                        )
                    }
                }
            }

            // 1. Immutable Historical Snapshot Block
            TacticalCard(
                borderColor = ZonePulseColors.borderStrong,
                bracketColor = ZonePulseColors.muted.copy(alpha = 0.7f),
            ) {
                TacticalCardHeader(
                    title = stringResource(R.string.intel_scan_historical_kicker),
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
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = stringResource(R.string.intel_scan_at_time, snapshot.trustStatusAtScan),
                    style = MaterialTheme.typography.bodySmall,
                    color = ZonePulseColors.text,
                )
                Text(
                    text = stringResource(
                        R.string.intel_scan_patch_at_time,
                        snapshot.patchIdAtScan?.takeIf { it.isNotBlank() }
                            ?: stringResource(R.string.intel_scan_patch_none),
                    ),
                    style = TacticalType.telemetry,
                    color = ZonePulseColors.muted,
                )
                if (snapshot.rawText.isNotBlank()) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = stringResource(R.string.intel_scan_raw_ocr),
                        style = TacticalType.kicker.copy(fontSize = 9.5.sp),
                        color = ZonePulseColors.muted,
                    )
                    Text(
                        text = snapshot.rawText,
                        style = TacticalType.telemetry,
                        color = ZonePulseColors.text,
                    )
                }
            }

            // 2. Live Knowledge Engine Re-evaluation Block (strictly separated)
            TacticalCard(
                borderColor = BrandColors.primaryBorder,
                bracketColor = BrandColors.primary.copy(alpha = 0.8f),
            ) {
                val liveStatus = reevaluation?.liveTrustStatus ?: ScannerTrustStatus.UNKNOWN
                TacticalCardHeader(
                    title = stringResource(R.string.intel_scan_live_kicker),
                    titleColor = BrandColors.primary,
                ) {
                    TrustStatusBadge(trustStatus = liveStatus)
                }
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = stringResource(
                        R.string.intel_scan_live_patch,
                        activeCatalogPatchId ?: stringResource(R.string.intel_scan_patch_none),
                    ),
                    style = TacticalType.telemetry,
                    color = ZonePulseColors.muted,
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = stringResource(R.string.intel_scan_live_never_auto_promote),
                    style = MaterialTheme.typography.bodySmall,
                    color = ZonePulseColors.muted,
                )

                Spacer(modifier = Modifier.height(8.dp))
                val evaluated = reevaluation
                when {
                    evaluated == null && reevaluator != null -> {
                        Text(
                            text = stringResource(R.string.intel_scan_live_checking),
                            style = MaterialTheme.typography.bodySmall,
                            color = BrandColors.primary,
                        )
                    }

                    evaluated?.liveIntel != null -> {
                        BunkerIntelDetailCard(
                            intel = evaluated.liveIntel,
                            onDeleteClick = null,
                        )
                    }

                    evaluated?.liveResult != null && evaluated.liveResult.matches.isNotEmpty() -> {
                        evaluated.liveResult.matches.take(3).forEach { hit ->
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Text(
                                    text = hit.title,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = ZonePulseColors.text,
                                )
                                TrustStatusBadge(trustStatus = hit.trustStatus)
                            }
                            if (hit.subtitle.isNotBlank()) {
                                Text(
                                    text = hit.subtitle,
                                    style = TacticalType.telemetry,
                                    color = ZonePulseColors.muted,
                                )
                            }
                        }
                    }

                    else -> {
                        Text(
                            text = stringResource(R.string.intel_scan_live_no_match),
                            style = MaterialTheme.typography.bodySmall,
                            color = ZonePulseColors.muted,
                        )
                    }
                }
            }

            OutlinedButton(
                onClick = { onDeleteScan(snapshot.scanId) },
                modifier = Modifier.fillMaxWidth(),
                shape = TacticalShapes.innerTile,
                border = BorderStroke(1.dp, TrustSemanticColors.revokedBorder),
                colors = ButtonDefaults.outlinedButtonColors(
                    contentColor = TrustSemanticColors.revokedRed,
                ),
            ) {
                Icon(Icons.Rounded.DeleteOutline, contentDescription = null, modifier = Modifier.size(17.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(text = stringResource(R.string.intel_scan_delete_btn))
            }
        }
    }
}
