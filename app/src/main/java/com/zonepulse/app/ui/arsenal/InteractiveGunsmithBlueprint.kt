package com.zonepulse.app.ui.arsenal

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material3.AlertDialog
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zonepulse.app.R
import com.zonepulse.app.data.CatalogRepository
import com.zonepulse.app.ui.components.performTacticalHaptic
import com.zonepulse.app.ui.theme.BrandColors
import com.zonepulse.app.ui.theme.TacticalPalette
import com.zonepulse.app.ui.theme.TacticalShapes
import com.zonepulse.app.ui.theme.TacticalType
import com.zonepulse.app.ui.theme.ZonePulseColors

@Composable
internal fun InteractiveGunsmithBlueprint(
    weapon: MetaWeaponItem?,
    weaponClass: String,
    selectedSlots: Map<String, CatalogRepository.CustomBuildSlotInput>,
    onSlotSelected: (slotId: String, selection: CatalogRepository.CustomBuildSlotInput?) -> Unit,
    modifier: Modifier = Modifier,
    extraPresetAttachments: List<MetaBuildAttachmentItem> = emptyList(),
    blockedSlotIds: Set<String> = emptySet(),
    hasApexConversion: Boolean = false,
) {
    val haptic = LocalHapticFeedback.current
    var pickerSlot by remember { mutableStateOf<GunsmithSlot?>(null) }

    val orderedSlots = remember(weapon, extraPresetAttachments, selectedSlots.keys.toList()) {
        val catalogSlots = GunsmithAttachmentCatalog.slotsForWeapon(weapon, extraPresetAttachments)
        val selectedOnlySlots = selectedSlots.keys.mapNotNull { key ->
            GunsmithSlot.entries.firstOrNull { it.id.equals(key, ignoreCase = true) }
        }
        (catalogSlots + selectedOnlySlots).distinct()
    }

    val blueprintAttachments = remember(selectedSlots.values.toList(), hasApexConversion) {
        val pairs = selectedSlots.values.map { slot -> slot.slotId to slot.attachmentName }
        val base = WeaponBlueprintAttachments.fromAttachments(pairs)
        if (hasApexConversion) base.copy(hasApexConversion = true) else base
    }
    val activeSlotCount = selectedSlots.size.coerceAtMost(CommunityCommentCodec.MAX_SETUP_ATTACHMENTS)
    val accentColor = if (hasApexConversion) TacticalPalette.apexGold else BrandColors.primary

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        // 1. Clean, unobstructed 2.5D hologram blueprint (drag to tilt/rotate)
        InteractiveHologramWeaponBlueprint(
            weaponClass = weaponClass,
            accentColor = accentColor,
            blueprintAttachments = blueprintAttachments,
            hudBadgeLabel = "2.5D HOLO · DRAG",
            mirrored = false,
            showHudBadge = true,
            modifier = Modifier
                .fillMaxWidth()
                .height(152.dp),
        )

        // 2. Compact 5-Slot Gunsmith Status Bar ("MODIFIKATIONEN X/5")
        Surface(
            shape = TacticalShapes.innerTile,
            color = ZonePulseColors.raised,
            border = BorderStroke(
                1.dp,
                if (activeSlotCount > 0) BrandColors.primaryBorder else ZonePulseColors.border,
            ),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = stringResource(
                            R.string.meta_gunsmith_modifications_count,
                            activeSlotCount,
                        ),
                        style = TacticalType.kicker.copy(fontSize = 10.sp),
                        color = if (activeSlotCount > 0) BrandColors.primary else ZonePulseColors.muted,
                    )
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        repeat(CommunityCommentCodec.MAX_SETUP_ATTACHMENTS) { idx ->
                            val filled = idx < activeSlotCount
                            Box(
                                modifier = Modifier
                                    .width(16.dp)
                                    .height(6.dp)
                                    .clip(TacticalShapes.pill)
                                    .background(
                                        when {
                                            filled && hasApexConversion -> TacticalPalette.apexGold
                                            filled -> BrandColors.primary
                                            else -> ZonePulseColors.borderStrong.copy(alpha = 0.55f)
                                        },
                                    ),
                            )
                        }
                    }
                }
                Text(
                    text = stringResource(R.string.meta_gunsmith_tap_pin_hint),
                    style = TacticalType.telemetry.copy(fontSize = 10.sp),
                    color = ZonePulseColors.muted,
                )
            }
        }

        // 3. Sleek tappable slot list: one clean row per slot with full attachment name
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            orderedSlots.forEach { slot ->
                val selectedName = selectedSlots[slot.id]?.attachmentName
                GunsmithSlotListRow(
                    slot = slot,
                    selectedName = selectedName,
                    isBlocked = slot.id in blockedSlotIds,
                    onClick = {
                        performTacticalHaptic(haptic)
                        pickerSlot = slot
                    },
                )
            }
        }
    }

    val activePickerSlot = pickerSlot
    if (activePickerSlot != null) {
        val options = remember(weapon, activePickerSlot.id, extraPresetAttachments) {
            GunsmithAttachmentCatalog.optionsForWeaponSlot(
                weapon = weapon,
                slot = activePickerSlot,
                extraPresetAttachments = extraPresetAttachments,
            )
        }
        val currentSelection = selectedSlots[activePickerSlot.id]
        GunsmithSlotPickerDialog(
            slot = activePickerSlot,
            options = options,
            currentAttachmentName = currentSelection?.attachmentName,
            isBlocked = activePickerSlot.id in blockedSlotIds,
            isSlotLimitReached = activeSlotCount >= CommunityCommentCodec.MAX_SETUP_ATTACHMENTS &&
                currentSelection == null,
            onSelect = { chosen ->
                onSlotSelected(activePickerSlot.id, chosen)
                pickerSlot = null
            },
            onDismiss = { pickerSlot = null },
        )
    }
}

@Composable
private fun GunsmithSlotListRow(
    slot: GunsmithSlot,
    selectedName: String?,
    isBlocked: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val slotLabel = localizedSlotName(slot.id)
    val isPopulated = !selectedName.isNullOrBlank()
    val noneLabel = stringResource(R.string.meta_quick_setup_none_option)

    Surface(
        onClick = onClick,
        shape = TacticalShapes.innerTile,
        color = when {
            isBlocked -> TacticalPalette.dangerTint.copy(alpha = 0.45f)
            isPopulated -> BrandColors.primary.copy(alpha = 0.06f)
            else -> ZonePulseColors.raised
        },
        border = BorderStroke(
            1.dp,
            when {
                isBlocked -> TacticalPalette.dangerBorder
                isPopulated -> BrandColors.primaryBorder.copy(alpha = 0.65f)
                else -> ZonePulseColors.border
            },
        ),
        modifier = modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 9.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(20.dp)
                    .clip(CircleShape)
                    .background(
                        when {
                            isBlocked -> ZonePulseColors.danger.copy(alpha = 0.16f)
                            isPopulated -> BrandColors.primary.copy(alpha = 0.16f)
                            else -> ZonePulseColors.surface
                        },
                    )
                    .border(
                        1.dp,
                        when {
                            isBlocked -> ZonePulseColors.danger
                            isPopulated -> BrandColors.primary
                            else -> ZonePulseColors.borderStrong
                        },
                        CircleShape,
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = when {
                        isBlocked -> Icons.Rounded.Block
                        isPopulated -> Icons.Rounded.Check
                        else -> Icons.Rounded.Add
                    },
                    contentDescription = null,
                    tint = when {
                        isBlocked -> ZonePulseColors.danger
                        isPopulated -> BrandColors.primary
                        else -> ZonePulseColors.muted
                    },
                    modifier = Modifier.size(12.dp),
                )
            }

            Text(
                text = slotLabel.uppercase(),
                style = TacticalType.kicker.copy(fontSize = 9.5.sp),
                color = when {
                    isBlocked -> ZonePulseColors.danger
                    isPopulated -> BrandColors.primary
                    else -> ZonePulseColors.muted
                },
                maxLines = 1,
                modifier = Modifier.width(88.dp),
            )

            Text(
                text = when {
                    isBlocked -> stringResource(R.string.meta_gunsmith_slot_blocked_badge)
                    !selectedName.isNullOrBlank() -> selectedName
                    else -> noneLabel
                },
                style = MaterialTheme.typography.bodyMedium.copy(
                    fontWeight = if (isPopulated) FontWeight.SemiBold else FontWeight.Normal,
                ),
                color = when {
                    isBlocked -> ZonePulseColors.danger
                    isPopulated -> ZonePulseColors.text
                    else -> ZonePulseColors.muted
                },
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )

            Icon(
                imageVector = Icons.Rounded.ChevronRight,
                contentDescription = slotLabel,
                tint = if (isPopulated) BrandColors.primary else ZonePulseColors.dim,
                modifier = Modifier.size(18.dp),
            )
        }
    }
}

@Composable
private fun GunsmithSlotPickerDialog(
    slot: GunsmithSlot,
    options: List<GunsmithDropdownOption>,
    currentAttachmentName: String?,
    isBlocked: Boolean,
    isSlotLimitReached: Boolean,
    onSelect: (CatalogRepository.CustomBuildSlotInput?) -> Unit,
    onDismiss: () -> Unit,
) {
    val haptic = LocalHapticFeedback.current
    val slotLabel = localizedSlotName(slot.id)
    val noneLabel = stringResource(R.string.meta_quick_setup_none_option)

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = ZonePulseColors.surface,
        titleContentColor = ZonePulseColors.text,
        textContentColor = ZonePulseColors.text,
        title = {
            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(
                    text = slotLabel.uppercase(),
                    style = TacticalType.kicker,
                    color = BrandColors.primary,
                )
                Text(
                    text = stringResource(R.string.meta_gunsmith_slot_picker_title, slotLabel),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = ZonePulseColors.text,
                )
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 360.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (isBlocked) {
                    Surface(
                        shape = TacticalShapes.innerTile,
                        color = TacticalPalette.dangerTint,
                        border = BorderStroke(1.dp, TacticalPalette.dangerBorder),
                    ) {
                        Text(
                            text = stringResource(R.string.meta_gunsmith_slot_blocked_banner),
                            style = MaterialTheme.typography.bodySmall,
                            color = ZonePulseColors.danger,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(10.dp),
                        )
                    }
                } else {
                    if (isSlotLimitReached) {
                        Surface(
                            shape = TacticalShapes.innerTile,
                            color = TacticalPalette.amberTint,
                            border = BorderStroke(1.dp, TacticalPalette.amberBorder),
                        ) {
                            Text(
                                text = stringResource(R.string.meta_gunsmith_slot_limit_banner),
                                style = MaterialTheme.typography.bodySmall,
                                color = ZonePulseColors.amber,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(10.dp),
                            )
                        }
                    }

                    val isNoneActive = currentAttachmentName.isNullOrBlank()
                    Surface(
                        onClick = {
                            performTacticalHaptic(haptic)
                            onSelect(null)
                        },
                        shape = TacticalShapes.innerTile,
                        color = if (isNoneActive) BrandColors.primaryTint.copy(alpha = 0.4f) else ZonePulseColors.raised,
                        border = BorderStroke(
                            1.dp,
                            if (isNoneActive) BrandColors.primaryBorder else ZonePulseColors.border,
                        ),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = noneLabel,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = if (isNoneActive) FontWeight.Bold else FontWeight.Medium,
                                color = if (isNoneActive) BrandColors.primary else ZonePulseColors.muted,
                            )
                            if (isNoneActive) {
                                Icon(
                                    imageVector = Icons.Rounded.Check,
                                    contentDescription = null,
                                    tint = BrandColors.primary,
                                    modifier = Modifier.size(16.dp),
                                )
                            }
                        }
                    }

                    HorizontalDivider(color = ZonePulseColors.border)

                    options.forEach { option ->
                        val isOptionSelected = currentAttachmentName
                            ?.equals(option.name, ignoreCase = true) == true
                        val canChoose = !isSlotLimitReached || isOptionSelected
                        Surface(
                            onClick = {
                                if (canChoose) {
                                    performTacticalHaptic(haptic)
                                    onSelect(
                                        CatalogRepository.CustomBuildSlotInput(
                                            slotId = slot.id,
                                            attachmentName = option.name,
                                            existingAttachmentId = option.existingAttachmentId,
                                        ),
                                    )
                                }
                            },
                            enabled = canChoose,
                            shape = TacticalShapes.innerTile,
                            color = when {
                                isOptionSelected -> BrandColors.primaryTint.copy(alpha = 0.5f)
                                canChoose -> ZonePulseColors.raised
                                else -> ZonePulseColors.raised.copy(alpha = 0.5f)
                            },
                            border = BorderStroke(
                                1.dp,
                                if (isOptionSelected) BrandColors.primary else ZonePulseColors.border,
                            ),
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(2.dp),
                                ) {
                                    Text(
                                        text = option.name,
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = if (isOptionSelected) FontWeight.Bold else FontWeight.SemiBold,
                                        color = if (canChoose) ZonePulseColors.text else ZonePulseColors.dim,
                                    )
                                    if (option.effect.isNotBlank()) {
                                        Text(
                                            text = option.effect,
                                            style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp),
                                            color = ZonePulseColors.muted,
                                        )
                                    }
                                }
                                if (isOptionSelected) {
                                    Icon(
                                        imageVector = Icons.Rounded.Check,
                                        contentDescription = null,
                                        tint = BrandColors.primary,
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(
                    text = stringResource(R.string.account_cancel_btn),
                    color = ZonePulseColors.muted,
                )
            }
        },
    )
}
