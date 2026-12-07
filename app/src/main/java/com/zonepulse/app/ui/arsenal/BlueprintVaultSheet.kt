package com.zonepulse.app.ui.arsenal

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.BottomSheetDefaults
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
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zonepulse.app.R
import com.zonepulse.app.arsenal.BlueprintMetaEvaluation
import com.zonepulse.app.arsenal.BlueprintMetaEvaluator
import com.zonepulse.app.arsenal.BlueprintMetaReference
import com.zonepulse.app.arsenal.BlueprintMetaVerdict
import com.zonepulse.app.data.GameMode
import com.zonepulse.app.data.prefs.BlueprintSource
import com.zonepulse.app.data.prefs.SavedWeaponBlueprint
import com.zonepulse.app.scanner.BlueprintOcrParser
import com.zonepulse.app.scanner.CatalogAttachmentHint
import com.zonepulse.app.scanner.CatalogWeaponHint
import com.zonepulse.app.ui.components.EmptyIntelState
import com.zonepulse.app.ui.components.StatusPill
import com.zonepulse.app.ui.components.TacticalCard
import com.zonepulse.app.ui.components.TacticalCardHeader
import com.zonepulse.app.ui.components.performTacticalHaptic
import com.zonepulse.app.ui.theme.TacticalPalette
import com.zonepulse.app.ui.theme.TacticalShapes
import com.zonepulse.app.ui.theme.TacticalType
import com.zonepulse.app.ui.theme.ZonePulseColors
import java.util.UUID

/**
 * Public entry point used by ScannerScreen after OCR or Demo Blueprint detection.
 */
@Composable
fun ScannerBlueprintCheckSheet(
    selectedMode: GameMode,
    rawOcrText: String,
    onSaveBlueprint: (SavedWeaponBlueprint) -> Unit,
    onDismiss: () -> Unit,
) {
    val catalogData = rememberMetaCatalogData(selectedMode)
    val weaponHints = remember(catalogData.weapons) {
        catalogData.weapons.map { CatalogWeaponHint(it.id, it.name, it.weaponClass) }
    }
    val attachmentHints = remember(catalogData.weapons) {
        catalogData.weapons
            .flatMap { it.compatibleAttachments }
            .distinctBy { it.id }
            .map { CatalogAttachmentHint(it.id, it.name, it.slotId) }
    }
    val parsed = remember(rawOcrText, weaponHints, attachmentHints) {
        BlueprintOcrParser.parse(
            rawText = rawOcrText,
            weapons = weaponHints,
            catalogAttachments = attachmentHints,
        )
    }

    val defaultWeapon = remember(parsed, catalogData.weapons) {
        parsed.matchedWeapon?.id
            ?.let { matchedId -> catalogData.weapons.firstOrNull { it.id == matchedId } }
            ?: catalogData.weapons.firstOrNull()
    }

    BlueprintCheckResultSheet(
        catalogData = catalogData,
        modeLabel = selectedMode.label,
        initialBlueprintName = parsed.blueprintName,
        initialBaseWeapon = defaultWeapon,
        initialAttachments = parsed.detectedAttachments,
        initialSource = BlueprintSource.SHOP,
        onSaveBlueprint = onSaveBlueprint,
        onDismiss = onDismiss,
    )
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
internal fun BlueprintVaultSheet(
    savedBlueprints: List<SavedWeaponBlueprint>,
    selectedMode: GameMode,
    catalogData: MetaCatalogUiData,
    onSaveBlueprint: (SavedWeaponBlueprint) -> Unit,
    onDeleteBlueprint: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val haptic = LocalHapticFeedback.current
    var showManualCreator by remember { mutableStateOf(false) }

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
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.arsenal_vault_kicker),
                        style = TacticalType.kicker,
                        color = ZonePulseColors.gold,
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = stringResource(R.string.vault_sheet_title, savedBlueprints.size),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = ZonePulseColors.text,
                    )
                    Text(
                        text = "${selectedMode.label} · ${catalogData.activePatchLabel}",
                        style = TacticalType.telemetry.copy(fontSize = 11.sp),
                        color = ZonePulseColors.muted,
                    )
                }

                if (catalogData.weapons.isNotEmpty()) {
                    Button(
                        onClick = {
                            performTacticalHaptic(haptic)
                            showManualCreator = true
                        },
                        shape = TacticalShapes.innerTile,
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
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
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = stringResource(R.string.vault_add_manual_btn),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                        )
                    }
                }
            }

            if (savedBlueprints.isEmpty()) {
                EmptyIntelState(
                    icon = Icons.Rounded.Inventory2,
                    title = stringResource(R.string.vault_empty_title),
                    badgeText = stringResource(R.string.arsenal_vault_kicker),
                    description = stringResource(R.string.vault_empty_desc),
                    accentColor = ZonePulseColors.gold,
                )
            } else {
                savedBlueprints.forEach { blueprint ->
                    val reference = remember(blueprint.baseWeaponId, catalogData.builds) {
                        findTopMetaReferenceForWeapon(blueprint.baseWeaponId, catalogData.builds)
                    }
                    val evaluation = remember(blueprint, reference) {
                        BlueprintMetaEvaluator.evaluate(blueprint, reference)
                    }
                    VaultBlueprintCard(
                        blueprint = blueprint,
                        evaluation = evaluation,
                        onDelete = {
                            performTacticalHaptic(haptic)
                            onDeleteBlueprint(blueprint.id)
                        },
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))
        }
    }

    if (showManualCreator && catalogData.weapons.isNotEmpty()) {
        BlueprintCheckResultSheet(
            catalogData = catalogData,
            modeLabel = selectedMode.label,
            initialBlueprintName = "",
            initialBaseWeapon = catalogData.weapons.firstOrNull(),
            initialAttachments = emptyMap(),
            initialSource = BlueprintSource.CUSTOM,
            onSaveBlueprint = { saved ->
                onSaveBlueprint(saved)
                showManualCreator = false
            },
            onDismiss = { showManualCreator = false },
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun VaultBlueprintCard(
    blueprint: SavedWeaponBlueprint,
    evaluation: BlueprintMetaEvaluation,
    onDelete: () -> Unit,
) {
    val verdictStyle = resolveVerdictStyle(evaluation.verdict)
    val blueprintAttachments = remember(blueprint.attachments) {
        WeaponBlueprintAttachments.fromAttachments(blueprint.attachments.toList())
    }

    TacticalCard(
        borderColor = verdictStyle.borderColor,
        bracketColor = verdictStyle.accentColor.copy(alpha = 0.7f),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            WeaponClassSilhouette(
                weaponClass = blueprint.weaponClass,
                accentColor = if (blueprintAttachments.hasApexConversion) TacticalPalette.apexGold else verdictStyle.accentColor,
                showGrid = true,
                blueprintAttachments = blueprintAttachments,
                modifier = Modifier
                    .width(92.dp)
                    .height(48.dp),
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = blueprint.blueprintName,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = ZonePulseColors.text,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = "${blueprint.baseWeaponName} · ${blueprint.weaponClass}",
                    style = TacticalType.telemetry.copy(fontSize = 11.sp),
                    color = ZonePulseColors.muted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            IconButton(
                onClick = onDelete,
                modifier = Modifier.size(36.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.DeleteOutline,
                    contentDescription = stringResource(R.string.vault_delete_cd, blueprint.blueprintName),
                    tint = ZonePulseColors.danger,
                    modifier = Modifier.size(19.dp),
                )
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            StatusPill(
                text = stringResource(sourceLabelRes(blueprint.source)),
                containerColor = ZonePulseColors.raised,
                borderColor = ZonePulseColors.borderStrong,
                contentColor = ZonePulseColors.gold,
            )
            StatusPill(
                text = stringResource(verdictStyle.labelRes),
                containerColor = verdictStyle.tintColor,
                borderColor = verdictStyle.borderColor,
                contentColor = verdictStyle.accentColor,
                icon = verdictStyle.icon,
            )
            if (evaluation.verdict != BlueprintMetaVerdict.NO_META_REFERENCE) {
                StatusPill(
                    text = stringResource(
                        R.string.vault_meta_match_summary,
                        evaluation.matchedSlotCount,
                        evaluation.totalEvaluatedSlots,
                        evaluation.matchPercent,
                    ),
                    containerColor = ZonePulseColors.raised,
                    borderColor = verdictStyle.borderColor,
                    contentColor = ZonePulseColors.text,
                )
            }
        }

        if (evaluation.referenceBuildLabel != null) {
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = stringResource(R.string.vault_meta_ref_label, evaluation.referenceBuildLabel),
                style = TacticalType.telemetry.copy(fontSize = 10.5.sp),
                color = ZonePulseColors.muted,
            )
        } else {
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = stringResource(R.string.vault_no_meta_ref_note),
                style = MaterialTheme.typography.bodySmall,
                color = ZonePulseColors.muted,
                lineHeight = 17.sp,
            )
        }

        if (blueprint.attachments.isNotEmpty()) {
            Spacer(modifier = Modifier.height(8.dp))
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                blueprint.attachments.forEach { (slot, name) ->
                    Surface(
                        shape = TacticalShapes.innerTile,
                        color = ZonePulseColors.raised,
                        border = BorderStroke(1.dp, ZonePulseColors.border),
                    ) {
                        Text(
                            text = "${localizedSlotTitle(slot)}: $name",
                            style = TacticalType.telemetry.copy(fontSize = 10.5.sp),
                            color = ZonePulseColors.text,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        )
                    }
                }
            }
        }

        if (evaluation.swapRecommendations.isNotEmpty()) {
            Spacer(modifier = Modifier.height(8.dp))
            HorizontalDivider(color = ZonePulseColors.border)
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = stringResource(R.string.vault_swaps_title, evaluation.swapRecommendations.size),
                style = TacticalType.kicker.copy(fontSize = 10.sp),
                color = ZonePulseColors.amber,
            )
            Spacer(modifier = Modifier.height(4.dp))
            val emptySlotLabel = stringResource(R.string.vault_slot_empty)
            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                evaluation.swapRecommendations.forEach { swap ->
                    Text(
                        text = stringResource(
                            R.string.vault_swap_line,
                            localizedSlotTitle(swap.slotId),
                            swap.currentAttachment ?: emptySlotLabel,
                            swap.recommendedAttachment,
                        ),
                        style = TacticalType.telemetry.copy(fontSize = 11.sp),
                        color = ZonePulseColors.text,
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
internal fun BlueprintCheckResultSheet(
    catalogData: MetaCatalogUiData,
    modeLabel: String,
    initialBlueprintName: String,
    initialBaseWeapon: MetaWeaponItem?,
    initialAttachments: Map<String, String>,
    initialSource: BlueprintSource,
    onSaveBlueprint: (SavedWeaponBlueprint) -> Unit,
    onDismiss: () -> Unit,
) {
    val haptic = LocalHapticFeedback.current
    var selectedWeaponId by remember(initialBaseWeapon?.id) {
        mutableStateOf(initialBaseWeapon?.id ?: catalogData.weapons.firstOrNull()?.id.orEmpty())
    }
    val selectedWeapon = remember(catalogData.weapons, selectedWeaponId) {
        catalogData.weapons.firstOrNull { it.id == selectedWeaponId } ?: catalogData.weapons.firstOrNull()
    }
    var blueprintName by remember(initialBlueprintName, selectedWeapon?.name) {
        mutableStateOf(
            initialBlueprintName.ifBlank {
                selectedWeapon?.let { "${it.name} Blueprint" } ?: "Custom Blueprint"
            },
        )
    }
    var selectedSource by remember(initialSource) { mutableStateOf(initialSource) }
    val attachmentMap = remember(initialAttachments) {
        mutableStateMapOf<String, String>().apply {
            initialAttachments.forEach { (slot, name) ->
                val cleanSlot = BlueprintMetaEvaluator.normalizeSlotId(slot)
                val cleanName = name.trim()
                if (cleanSlot.isNotEmpty() && cleanName.isNotEmpty()) {
                    put(cleanSlot, cleanName)
                }
            }
        }
    }

    var activeSlotId by remember { mutableStateOf(GunsmithSlot.MUZZLE.id) }
    var draftAttachmentName by remember { mutableStateOf("") }

    val reference = remember(selectedWeapon?.id, catalogData.builds) {
        selectedWeapon?.let { findTopMetaReferenceForWeapon(it.id, catalogData.builds) }
    }
    val evaluation = remember(selectedWeapon?.id, attachmentMap.toMap(), reference) {
        BlueprintMetaEvaluator.evaluate(
            attachments = attachmentMap.toMap(),
            baseWeaponId = selectedWeapon?.id.orEmpty(),
            reference = reference,
        )
    }
    val blueprintVisual = remember(attachmentMap.toMap()) {
        WeaponBlueprintAttachments.fromAttachments(attachmentMap.entries.map { it.key to it.value })
    }
    val verdictStyle = resolveVerdictStyle(evaluation.verdict)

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
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = stringResource(R.string.blueprint_check_kicker),
                style = TacticalType.kicker,
                color = ZonePulseColors.amber,
            )
            Text(
                text = stringResource(R.string.blueprint_check_title),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = ZonePulseColors.text,
            )

            // Dynamic Blueprint Preview + Live Meta Verdict
            TacticalCard(
                borderColor = verdictStyle.borderColor,
                bracketColor = verdictStyle.accentColor.copy(alpha = 0.75f),
            ) {
                TacticalCardHeader(
                    title = "${selectedWeapon?.name ?: "WEAPON"} · $modeLabel",
                    titleColor = verdictStyle.accentColor,
                ) {
                    StatusPill(
                        text = stringResource(verdictStyle.labelRes),
                        containerColor = verdictStyle.tintColor,
                        borderColor = verdictStyle.borderColor,
                        contentColor = verdictStyle.accentColor,
                        icon = verdictStyle.icon,
                    )
                }

                Spacer(modifier = Modifier.height(8.dp))

                WeaponClassSilhouette(
                    weaponClass = selectedWeapon?.weaponClass ?: "AR",
                    accentColor = if (blueprintVisual.hasApexConversion) TacticalPalette.apexGold else verdictStyle.accentColor,
                    showGrid = true,
                    blueprintAttachments = blueprintVisual,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(88.dp),
                )

                Spacer(modifier = Modifier.height(8.dp))

                if (evaluation.verdict != BlueprintMetaVerdict.NO_META_REFERENCE) {
                    Text(
                        text = stringResource(
                            R.string.vault_meta_match_summary,
                            evaluation.matchedSlotCount,
                            evaluation.totalEvaluatedSlots,
                            evaluation.matchPercent,
                        ),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = ZonePulseColors.text,
                    )
                    if (evaluation.referenceBuildLabel != null) {
                        Text(
                            text = stringResource(R.string.vault_meta_ref_label, evaluation.referenceBuildLabel),
                            style = TacticalType.telemetry.copy(fontSize = 11.sp),
                            color = ZonePulseColors.muted,
                        )
                    }
                    if (evaluation.matchingSlots.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = stringResource(R.string.vault_matches_title, evaluation.matchingSlots.size),
                            style = TacticalType.kicker.copy(fontSize = 10.sp),
                            color = ZonePulseColors.signal,
                        )
                        evaluation.matchingSlots.forEach { match ->
                            Text(
                                text = "✓ ${localizedSlotTitle(match.slotId)}: ${match.attachmentName}",
                                style = TacticalType.telemetry.copy(fontSize = 11.sp),
                                color = ZonePulseColors.signal,
                            )
                        }
                    }
                    if (evaluation.swapRecommendations.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = stringResource(R.string.vault_swaps_title, evaluation.swapRecommendations.size),
                            style = TacticalType.kicker.copy(fontSize = 10.sp),
                            color = ZonePulseColors.amber,
                        )
                        val emptyLabel = stringResource(R.string.vault_slot_empty)
                        evaluation.swapRecommendations.forEach { swap ->
                            Text(
                                text = stringResource(
                                    R.string.vault_swap_line,
                                    localizedSlotTitle(swap.slotId),
                                    swap.currentAttachment ?: emptyLabel,
                                    swap.recommendedAttachment,
                                ),
                                style = TacticalType.telemetry.copy(fontSize = 11.sp),
                                color = ZonePulseColors.text,
                            )
                        }
                    }
                } else {
                    Text(
                        text = stringResource(R.string.vault_no_meta_ref_note),
                        style = MaterialTheme.typography.bodySmall,
                        color = ZonePulseColors.muted,
                        lineHeight = 17.sp,
                    )
                }
            }

            // Blueprint Name
            OutlinedTextField(
                value = blueprintName,
                onValueChange = { blueprintName = it },
                label = { Text(stringResource(R.string.blueprint_name_label)) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = ZonePulseColors.amber,
                    unfocusedBorderColor = ZonePulseColors.borderStrong,
                    focusedLabelColor = ZonePulseColors.amber,
                    unfocusedLabelColor = ZonePulseColors.muted,
                    cursorColor = ZonePulseColors.amber,
                ),
            )

            // Base Weapon Selector
            Text(
                text = stringResource(R.string.blueprint_base_weapon_label),
                style = TacticalType.kicker.copy(fontSize = 10.sp),
                color = ZonePulseColors.muted,
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                catalogData.weapons.forEach { weapon ->
                    val selected = weapon.id == selectedWeapon?.id
                    FilterChip(
                        selected = selected,
                        onClick = {
                            performTacticalHaptic(haptic)
                            selectedWeaponId = weapon.id
                        },
                        shape = TacticalShapes.innerTile,
                        label = { Text(weapon.name, maxLines = 1) },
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

            // Source Origin Selector
            Text(
                text = stringResource(R.string.blueprint_source_label),
                style = TacticalType.kicker.copy(fontSize = 10.sp),
                color = ZonePulseColors.muted,
            )
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                BlueprintSource.entries.forEach { source ->
                    val selected = source == selectedSource
                    FilterChip(
                        selected = selected,
                        onClick = {
                            performTacticalHaptic(haptic)
                            selectedSource = source
                        },
                        shape = TacticalShapes.innerTile,
                        label = { Text(stringResource(sourceLabelRes(source)), maxLines = 1) },
                        colors = FilterChipDefaults.filterChipColors(
                            containerColor = ZonePulseColors.raised,
                            labelColor = ZonePulseColors.muted,
                            selectedContainerColor = TacticalPalette.goldTint,
                            selectedLabelColor = ZonePulseColors.gold,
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

            // Detected & Editable Attachments
            Text(
                text = stringResource(R.string.blueprint_attachments_label, attachmentMap.size),
                style = TacticalType.kicker.copy(fontSize = 10.sp),
                color = ZonePulseColors.muted,
            )
            if (attachmentMap.isNotEmpty()) {
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    attachmentMap.entries.toList().forEach { (slot, name) ->
                        Surface(
                            onClick = {
                                performTacticalHaptic(haptic)
                                attachmentMap.remove(slot)
                            },
                            shape = TacticalShapes.innerTile,
                            color = ZonePulseColors.raised,
                            border = BorderStroke(1.dp, TacticalPalette.amberBorder),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Text(
                                    text = "${localizedSlotTitle(slot)}: $name",
                                    style = TacticalType.telemetry.copy(fontSize = 10.5.sp),
                                    color = ZonePulseColors.text,
                                )
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = null,
                                    tint = ZonePulseColors.muted,
                                    modifier = Modifier.size(13.dp),
                                )
                            }
                        }
                    }
                }
            }

            // Add / Override a Gunsmith Slot
            Surface(
                shape = TacticalShapes.innerTile,
                color = ZonePulseColors.raised,
                border = BorderStroke(1.dp, ZonePulseColors.border),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = stringResource(R.string.blueprint_add_slot_btn),
                        style = TacticalType.kicker.copy(fontSize = 10.sp),
                        color = ZonePulseColors.amber,
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        val slotIds = GunsmithSlot.entries.map { it.id } + "APEX"
                        slotIds.forEach { slotId ->
                            val selected = activeSlotId == slotId
                            FilterChip(
                                selected = selected,
                                onClick = { activeSlotId = slotId },
                                shape = TacticalShapes.innerTile,
                                label = { Text(localizedSlotTitle(slotId), fontSize = 11.sp) },
                                colors = FilterChipDefaults.filterChipColors(
                                    containerColor = ZonePulseColors.surface,
                                    labelColor = ZonePulseColors.muted,
                                    selectedContainerColor = TacticalPalette.amberTint,
                                    selectedLabelColor = ZonePulseColors.amber,
                                ),
                            )
                        }
                    }

                    val quickAttachments = remember(selectedWeapon, activeSlotId) {
                        selectedWeapon?.compatibleAttachments
                            ?.filter { it.slotId.equals(activeSlotId, ignoreCase = true) }
                            .orEmpty()
                    }
                    if (quickAttachments.isNotEmpty()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            quickAttachments.forEach { att ->
                                Surface(
                                    onClick = {
                                        performTacticalHaptic(haptic)
                                        attachmentMap[activeSlotId] = att.name
                                        draftAttachmentName = ""
                                    },
                                    shape = TacticalShapes.pill,
                                    color = TacticalPalette.signalTint,
                                    border = BorderStroke(1.dp, TacticalPalette.signalBorder),
                                ) {
                                    Text(
                                        text = "+ ${att.name}",
                                        style = TacticalType.telemetry.copy(fontSize = 10.5.sp),
                                        color = ZonePulseColors.signal,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                    )
                                }
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        OutlinedTextField(
                            value = draftAttachmentName,
                            onValueChange = { draftAttachmentName = it },
                            placeholder = {
                                Text(
                                    text = stringResource(R.string.blueprint_attachment_name_hint),
                                    style = MaterialTheme.typography.bodySmall,
                                )
                            },
                            singleLine = true,
                            modifier = Modifier.weight(1f),
                        )
                        OutlinedButton(
                            onClick = {
                                val clean = draftAttachmentName.trim()
                                if (clean.isNotEmpty()) {
                                    performTacticalHaptic(haptic)
                                    attachmentMap[activeSlotId] = clean
                                    draftAttachmentName = ""
                                }
                            },
                            enabled = draftAttachmentName.isNotBlank(),
                            shape = TacticalShapes.innerTile,
                            border = BorderStroke(1.dp, TacticalPalette.amberBorder),
                        ) {
                            Text(stringResource(R.string.blueprint_apply_slot_btn))
                        }
                    }
                }
            }

            Button(
                onClick = {
                    val weapon = selectedWeapon ?: return@Button
                    performTacticalHaptic(haptic)
                    val cleanName = blueprintName.trim().ifEmpty { "${weapon.name} Blueprint" }
                    onSaveBlueprint(
                        SavedWeaponBlueprint(
                            id = "bp-${UUID.randomUUID()}",
                            blueprintName = cleanName,
                            baseWeaponId = weapon.id,
                            baseWeaponName = weapon.name,
                            weaponClass = weapon.weaponClass,
                            source = selectedSource,
                            attachments = attachmentMap.toMap(),
                            savedAtEpochMs = System.currentTimeMillis(),
                        ),
                    )
                    onDismiss()
                },
                enabled = selectedWeapon != null && blueprintName.isNotBlank(),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp),
                shape = TacticalShapes.innerTile,
                colors = ButtonDefaults.buttonColors(
                    containerColor = ZonePulseColors.amber,
                    contentColor = ZonePulseColors.background,
                ),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Inventory2,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = stringResource(R.string.blueprint_save_vault_btn),
                    fontWeight = FontWeight.Bold,
                )
            }

            Spacer(modifier = Modifier.height(12.dp))
        }
    }
}

internal fun findTopMetaReferenceForWeapon(
    weaponId: String,
    builds: List<MetaBuildItem>,
): BlueprintMetaReference? {
    val cleanWeaponId = weaponId.trim()
    if (cleanWeaponId.isEmpty()) return null
    val bestBuild = builds
        .asSequence()
        .filter { !it.isUserCustom && it.weaponId.equals(cleanWeaponId, ignoreCase = true) && it.attachments.isNotEmpty() }
        .sortedWith(
            compareBy<MetaBuildItem>(
                {
                    when (it.recommendationTier.uppercase()) {
                        "RECOMMENDED" -> 0
                        "ALTERNATIVE" -> 1
                        else -> 2
                    }
                },
                { -(it.scoreResult.score ?: -1) },
                { -it.attachments.size },
            ),
        )
        .firstOrNull()
        ?: return null

    return BlueprintMetaReference(
        buildId = bestBuild.id,
        buildLabel = bestBuild.label,
        weaponId = bestBuild.weaponId,
        slots = bestBuild.attachments.associate { it.slotId to it.attachmentName },
    )
}

private data class VerdictUiStyle(
    val labelRes: Int,
    val accentColor: Color,
    val tintColor: Color,
    val borderColor: Color,
    val icon: androidx.compose.ui.graphics.vector.ImageVector,
)

private fun resolveVerdictStyle(verdict: BlueprintMetaVerdict): VerdictUiStyle = when (verdict) {
    BlueprintMetaVerdict.META_READY -> VerdictUiStyle(
        labelRes = R.string.vault_verdict_meta_ready,
        accentColor = ZonePulseColors.signal,
        tintColor = TacticalPalette.signalTint,
        borderColor = TacticalPalette.signalBorder,
        icon = Icons.Rounded.Verified,
    )
    BlueprintMetaVerdict.SOLID_BASE -> VerdictUiStyle(
        labelRes = R.string.vault_verdict_solid_base,
        accentColor = ZonePulseColors.amber,
        tintColor = TacticalPalette.amberTint,
        borderColor = TacticalPalette.amberBorder,
        icon = Icons.Rounded.SwapHoriz,
    )
    BlueprintMetaVerdict.COSMETIC_ONLY -> VerdictUiStyle(
        labelRes = R.string.vault_verdict_cosmetic_only,
        accentColor = ZonePulseColors.danger,
        tintColor = TacticalPalette.dangerTint,
        borderColor = TacticalPalette.dangerBorder,
        icon = Icons.Rounded.WarningAmber,
    )
    BlueprintMetaVerdict.NO_META_REFERENCE -> VerdictUiStyle(
        labelRes = R.string.vault_verdict_no_reference,
        accentColor = ZonePulseColors.muted,
        tintColor = ZonePulseColors.raised,
        borderColor = ZonePulseColors.borderStrong,
        icon = Icons.Rounded.Check,
    )
}

private fun sourceLabelRes(source: BlueprintSource): Int = when (source) {
    BlueprintSource.SHOP -> R.string.vault_source_shop
    BlueprintSource.BATTLE_PASS -> R.string.vault_source_battle_pass
    BlueprintSource.EVENT -> R.string.vault_source_event
    BlueprintSource.CUSTOM -> R.string.vault_source_custom
}

@Composable
private fun localizedSlotTitle(slotId: String): String {
    val clean = BlueprintMetaEvaluator.normalizeSlotId(slotId)
    val slot = GunsmithSlot.entries.firstOrNull { it.id == clean }
    return if (slot != null) {
        stringResource(slot.labelRes)
    } else if (clean == "APEX") {
        "APEX"
    } else {
        clean
    }
}
