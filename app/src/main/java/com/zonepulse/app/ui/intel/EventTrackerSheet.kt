package com.zonepulse.app.ui.intel

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.EventAvailable
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLocale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zonepulse.app.R
import com.zonepulse.app.data.prefs.BlueprintSource
import com.zonepulse.app.data.prefs.SavedWeaponBlueprint
import com.zonepulse.app.events.EventCountdownCalculator
import com.zonepulse.app.events.EventCountdownStatus
import com.zonepulse.app.events.EventDataSource
import com.zonepulse.app.events.EventRewardItem
import com.zonepulse.app.events.EventRewardType
import com.zonepulse.app.events.TrackedEventType
import com.zonepulse.app.events.TrackedSeasonEvent
import com.zonepulse.app.ui.arsenal.WeaponClassSilhouette
import com.zonepulse.app.ui.components.EmptyIntelState
import com.zonepulse.app.ui.components.StatusPill
import com.zonepulse.app.ui.components.TacticalCard
import com.zonepulse.app.ui.components.TacticalCardHeader
import com.zonepulse.app.ui.components.performTacticalHaptic
import com.zonepulse.app.ui.theme.TacticalPalette
import com.zonepulse.app.ui.theme.TacticalShapes
import com.zonepulse.app.ui.theme.TacticalType
import com.zonepulse.app.ui.theme.ZonePulseColors
import kotlinx.coroutines.delay

enum class EventTrackerFilter {
    ALL,
    BATTLE_PASS,
    EVENTS,
}

@Composable
internal fun rememberTickerEpochMs(intervalMs: Long = 30_000L): Long {
    var nowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(intervalMs) {
        while (true) {
            delay(intervalMs)
            nowMs = System.currentTimeMillis()
        }
    }
    return nowMs
}

internal fun filterTrackedEvents(
    events: List<TrackedSeasonEvent>,
    filter: EventTrackerFilter,
): List<TrackedSeasonEvent> = when (filter) {
    EventTrackerFilter.ALL -> events
    EventTrackerFilter.BATTLE_PASS -> events.filter { it.type == TrackedEventType.BATTLE_PASS }
    EventTrackerFilter.EVENTS -> events.filter {
        it.type == TrackedEventType.LIMITED_EVENT || it.type == TrackedEventType.WEEKLY_CHALLENGE
    }
}

internal fun buildVaultBlueprintFromReward(
    event: TrackedSeasonEvent,
    reward: EventRewardItem,
    savedAtEpochMs: Long = System.currentTimeMillis(),
): SavedWeaponBlueprint? {
    if (reward.rewardType != EventRewardType.WEAPON_BLUEPRINT) return null
    val weaponId = reward.baseWeaponId?.trim()?.takeIf { it.isNotEmpty() } ?: return null
    val weaponName = reward.baseWeaponName?.trim()?.takeIf { it.isNotEmpty() } ?: weaponId
    val weaponClass = reward.weaponClass?.trim()?.takeIf { it.isNotEmpty() } ?: "AR"
    val source = when (event.type) {
        TrackedEventType.BATTLE_PASS -> BlueprintSource.BATTLE_PASS
        TrackedEventType.LIMITED_EVENT,
        TrackedEventType.WEEKLY_CHALLENGE,
        -> BlueprintSource.EVENT
    }
    return SavedWeaponBlueprint(
        id = "bp-event-${reward.id}",
        blueprintName = reward.title,
        baseWeaponId = weaponId,
        baseWeaponName = weaponName,
        weaponClass = weaponClass,
        source = source,
        attachments = emptyMap(),
        savedAtEpochMs = savedAtEpochMs,
    )
}

internal fun isEventRewardInVault(
    reward: EventRewardItem,
    savedBlueprints: List<SavedWeaponBlueprint>,
): Boolean {
    val expectedId = "bp-event-${reward.id}"
    return savedBlueprints.any { bp ->
        bp.id == expectedId || (
            bp.blueprintName.equals(reward.title, ignoreCase = true) &&
                !reward.baseWeaponId.isNullOrBlank() &&
                bp.baseWeaponId.equals(reward.baseWeaponId, ignoreCase = true)
            )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EventTrackerSheet(
    events: List<TrackedSeasonEvent>,
    claimedRewardIds: Set<String>,
    savedBlueprints: List<SavedWeaponBlueprint>,
    onToggleRewardClaimed: (String) -> Unit,
    onTransferBlueprintToVault: (SavedWeaponBlueprint) -> Unit,
    onDismiss: () -> Unit,
) {
    var selectedFilter by rememberSaveable { mutableStateOf(EventTrackerFilter.ALL) }
    val nowMs = rememberTickerEpochMs()
    val filteredEvents = remember(events, selectedFilter) {
        filterTrackedEvents(events, selectedFilter)
    }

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
            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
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
            }

            EventTrackerFilterRow(
                selectedFilter = selectedFilter,
                onSelectFilter = { selectedFilter = it },
            )

            if (filteredEvents.isEmpty()) {
                EmptyIntelState(
                    icon = Icons.Rounded.EventAvailable,
                    title = stringResource(R.string.event_tracker_empty_title),
                    badgeText = stringResource(R.string.event_tracker_kicker),
                    description = stringResource(R.string.event_tracker_empty_desc),
                    accentColor = ZonePulseColors.amber,
                )
            } else {
                filteredEvents.forEach { event ->
                    TrackedSeasonEventCard(
                        event = event,
                        nowEpochMs = nowMs,
                        claimedRewardIds = claimedRewardIds,
                        savedBlueprints = savedBlueprints,
                        onToggleRewardClaimed = onToggleRewardClaimed,
                        onTransferBlueprintToVault = onTransferBlueprintToVault,
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))
        }
    }
}

@Composable
internal fun EventTrackerFilterRow(
    selectedFilter: EventTrackerFilter,
    onSelectFilter: (EventTrackerFilter) -> Unit,
) {
    val haptic = LocalHapticFeedback.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        EventTrackerFilter.entries.forEach { filter ->
            val selected = filter == selectedFilter
            val labelRes = when (filter) {
                EventTrackerFilter.ALL -> R.string.event_tracker_filter_all
                EventTrackerFilter.BATTLE_PASS -> R.string.event_tracker_filter_battle_pass
                EventTrackerFilter.EVENTS -> R.string.event_tracker_filter_events
            }
            FilterChip(
                selected = selected,
                onClick = {
                    performTacticalHaptic(haptic)
                    onSelectFilter(filter)
                },
                shape = TacticalShapes.innerTile,
                label = { Text(text = stringResource(labelRes), maxLines = 1) },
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
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun TrackedSeasonEventCard(
    event: TrackedSeasonEvent,
    nowEpochMs: Long,
    claimedRewardIds: Set<String>,
    savedBlueprints: List<SavedWeaponBlueprint>,
    onToggleRewardClaimed: (String) -> Unit,
    onTransferBlueprintToVault: (SavedWeaponBlueprint) -> Unit,
    modifier: Modifier = Modifier,
) {
    val haptic = LocalHapticFeedback.current
    val locale = LocalLocale.current.platformLocale
    val isGerman = locale.language.equals("de", ignoreCase = true)

    val countdown = remember(event.endsAtEpochMs, nowEpochMs) {
        EventCountdownCalculator.evaluate(event.endsAtEpochMs, nowEpochMs)
    }
    val progress = remember(event.rewards, claimedRewardIds) {
        EventCountdownCalculator.calculateProgress(event.rewards, claimedRewardIds)
    }

    val statusColor = countdownStatusAccent(countdown.status)
    val statusBorder = countdownStatusBorder(countdown.status)
    val statusTint = countdownStatusTint(countdown.status)

    val typeLabelRes = when (event.type) {
        TrackedEventType.BATTLE_PASS -> R.string.event_type_battle_pass
        TrackedEventType.LIMITED_EVENT -> R.string.event_type_limited_event
        TrackedEventType.WEEKLY_CHALLENGE -> R.string.event_type_weekly_challenge
    }
    val sourceLabelRes = when (event.dataSource) {
        EventDataSource.SIGNED_CATALOG -> R.string.event_source_catalog
        EventDataSource.OFFLINE_SEED -> R.string.event_source_seed
    }

    TacticalCard(
        modifier = modifier,
        borderColor = statusBorder,
        bracketColor = statusColor.copy(alpha = 0.8f),
    ) {
        TacticalCardHeader(
            title = "${stringResource(typeLabelRes)} // ${stringResource(sourceLabelRes)}",
            titleColor = statusColor,
        ) {
            StatusPill(
                text = countdown.compactLabel(isGerman),
                containerColor = statusTint,
                borderColor = statusBorder,
                contentColor = statusColor,
                icon = Icons.Rounded.Schedule,
            )
        }

        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = event.title,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = ZonePulseColors.text,
        )
        if (event.seasonLabel.isNotBlank()) {
            Text(
                text = event.seasonLabel,
                style = TacticalType.telemetry.copy(fontSize = 10.5.sp),
                color = ZonePulseColors.muted,
            )
        }

        Spacer(modifier = Modifier.height(8.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = stringResource(
                    R.string.event_rewards_progress,
                    progress.completedCount,
                    progress.totalCount,
                    progress.percent,
                ),
                style = TacticalType.kicker.copy(fontSize = 10.sp),
                color = if (progress.completedCount == progress.totalCount && progress.totalCount > 0) {
                    ZonePulseColors.signal
                } else {
                    ZonePulseColors.muted
                },
            )
            if (countdown.status == EventCountdownStatus.ENDING_SOON) {
                StatusPill(
                    text = stringResource(R.string.dashboard_event_ending_soon_pill),
                    containerColor = TacticalPalette.dangerTint,
                    borderColor = TacticalPalette.dangerBorder,
                    contentColor = TacticalPalette.signalRed,
                )
            }
        }

        Spacer(modifier = Modifier.height(5.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(6.dp)
                .clip(TacticalShapes.pill)
                .background(ZonePulseColors.raised),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(progress.fraction)
                    .fillMaxHeight()
                    .background(
                        if (progress.completedCount == progress.totalCount && progress.totalCount > 0) {
                            ZonePulseColors.signal
                        } else {
                            statusColor
                        },
                    ),
            )
        }

        Spacer(modifier = Modifier.height(10.dp))
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            event.rewards.forEach { reward ->
                val isClaimed = reward.id in claimedRewardIds
                val alreadyInVault = remember(reward, savedBlueprints) {
                    isEventRewardInVault(reward, savedBlueprints)
                }
                val vaultBlueprint = remember(event, reward) {
                    buildVaultBlueprintFromReward(event, reward)
                }

                Surface(
                    onClick = {
                        performTacticalHaptic(haptic)
                        onToggleRewardClaimed(reward.id)
                    },
                    shape = TacticalShapes.innerTile,
                    color = if (isClaimed) TacticalPalette.signalTint.copy(alpha = 0.4f) else ZonePulseColors.raised,
                    border = BorderStroke(
                        1.dp,
                        if (isClaimed) TacticalPalette.signalBorder else ZonePulseColors.border,
                    ),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                imageVector = if (isClaimed) {
                                    Icons.Rounded.CheckCircle
                                } else {
                                    Icons.Rounded.RadioButtonUnchecked
                                },
                                contentDescription = null,
                                tint = if (isClaimed) ZonePulseColors.signal else ZonePulseColors.muted,
                                modifier = Modifier.size(22.dp),
                            )

                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = reward.title,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = ZonePulseColors.text,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                if (!reward.baseWeaponName.isNullOrBlank()) {
                                    Text(
                                        text = "${reward.baseWeaponName} · ${reward.weaponClass.orEmpty()}",
                                        style = TacticalType.telemetry.copy(fontSize = 10.5.sp),
                                        color = ZonePulseColors.amber,
                                    )
                                }
                                if (reward.unlockCriteria.isNotBlank()) {
                                    Text(
                                        text = reward.unlockCriteria,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = ZonePulseColors.muted,
                                        lineHeight = 16.sp,
                                    )
                                }
                            }

                            if (reward.rewardType == EventRewardType.WEAPON_BLUEPRINT && !reward.weaponClass.isNullOrBlank()) {
                                WeaponClassSilhouette(
                                    weaponClass = reward.weaponClass,
                                    accentColor = if (isClaimed) ZonePulseColors.signal else ZonePulseColors.amber,
                                    showGrid = false,
                                    modifier = Modifier
                                        .width(64.dp)
                                        .height(32.dp),
                                )
                            }
                        }

                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            when (reward.rewardType) {
                                EventRewardType.APEX_CONVERSION -> StatusPill(
                                    text = stringResource(R.string.meta_apex_conversion_badge),
                                    containerColor = TacticalPalette.goldTint,
                                    borderColor = TacticalPalette.goldBorder,
                                    contentColor = TacticalPalette.apexGold,
                                    icon = Icons.Rounded.Bolt,
                                )
                                EventRewardType.WEAPON_BLUEPRINT -> StatusPill(
                                    text = stringResource(R.string.event_reward_type_blueprint),
                                    containerColor = ZonePulseColors.surface,
                                    borderColor = ZonePulseColors.borderStrong,
                                    contentColor = ZonePulseColors.amber,
                                )
                                EventRewardType.CAMO -> StatusPill(
                                    text = stringResource(R.string.event_reward_type_camo),
                                    containerColor = ZonePulseColors.surface,
                                    borderColor = ZonePulseColors.border,
                                    contentColor = ZonePulseColors.muted,
                                )
                                EventRewardType.COSMETIC -> StatusPill(
                                    text = stringResource(R.string.event_reward_type_cosmetic),
                                    containerColor = ZonePulseColors.surface,
                                    borderColor = ZonePulseColors.border,
                                    contentColor = ZonePulseColors.muted,
                                )
                            }
                        }

                        if (isClaimed && vaultBlueprint != null) {
                            FilledTonalButton(
                                onClick = {
                                    if (!alreadyInVault) {
                                        performTacticalHaptic(haptic)
                                        onTransferBlueprintToVault(vaultBlueprint)
                                    }
                                },
                                enabled = !alreadyInVault,
                                shape = TacticalShapes.innerTile,
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                colors = ButtonDefaults.filledTonalButtonColors(
                                    containerColor = TacticalPalette.goldTint,
                                    contentColor = TacticalPalette.apexGold,
                                    disabledContainerColor = TacticalPalette.signalTint,
                                    disabledContentColor = ZonePulseColors.signal,
                                ),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Inventory2,
                                    contentDescription = null,
                                    modifier = Modifier.size(15.dp),
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = stringResource(
                                        if (alreadyInVault) R.string.event_reward_in_vault
                                        else R.string.event_reward_transfer_vault,
                                    ),
                                    style = TacticalType.kicker.copy(fontSize = 10.sp),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

internal fun countdownStatusAccent(status: EventCountdownStatus): Color = when (status) {
    EventCountdownStatus.ACTIVE -> TacticalPalette.tacticalGreen
    EventCountdownStatus.ENDING_SOON -> TacticalPalette.signalRed
    EventCountdownStatus.EXPIRED -> ZonePulseColors.muted
}

internal fun countdownStatusBorder(status: EventCountdownStatus): Color = when (status) {
    EventCountdownStatus.ACTIVE -> TacticalPalette.signalBorder
    EventCountdownStatus.ENDING_SOON -> TacticalPalette.dangerBorder
    EventCountdownStatus.EXPIRED -> ZonePulseColors.border
}

internal fun countdownStatusTint(status: EventCountdownStatus): Color = when (status) {
    EventCountdownStatus.ACTIVE -> TacticalPalette.signalTint
    EventCountdownStatus.ENDING_SOON -> TacticalPalette.dangerTint
    EventCountdownStatus.EXPIRED -> ZonePulseColors.raised
}
