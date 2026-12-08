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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.CompareArrows
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AttachFile
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.BookmarkAdd
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.ChatBubbleOutline
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarBorder
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.ClipEntry
import com.zonepulse.app.ui.components.EmptyIntelState
import com.zonepulse.app.ui.components.OperatorAvatarBadge
import com.zonepulse.app.ui.components.performTacticalHaptic
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.SliderState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zonepulse.app.R
import com.zonepulse.app.arsenal.MetaScoreInputs
import com.zonepulse.app.arsenal.MetaScoreScenario
import com.zonepulse.app.arsenal.TrustLevel
import com.zonepulse.app.arsenal.evaluateMetaScore
import com.zonepulse.app.data.CatalogRepository
import com.zonepulse.app.data.GameMode
import com.zonepulse.app.data.OfficialCatalogSeeder
import com.zonepulse.app.data.account.OperatorAvatar
import com.zonepulse.app.ui.components.StatusPill
import com.zonepulse.app.ui.components.TacticalCard
import com.zonepulse.app.ui.theme.BrandColors
import com.zonepulse.app.ui.theme.TacticalPalette
import com.zonepulse.app.ui.theme.TacticalShapes
import com.zonepulse.app.ui.theme.TacticalType
import com.zonepulse.app.ui.theme.TrustSemanticColors
import com.zonepulse.app.ui.theme.ZonePulseColors
import java.time.LocalDate
import java.util.UUID
import kotlin.math.roundToInt
import kotlinx.coroutines.launch
import kotlinx.coroutines.delay

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun WeaponDossierSheet(
    weapon: MetaWeaponItem,
    buildsForWeapon: List<MetaBuildItem>,
    modeId: String,
    modeLabel: String,
    onCustomizeCopy: (MetaBuildItem) -> Unit,
    onCreateLoadoutForWeapon: (MetaWeaponItem) -> Unit,
    onOpenApexDetail: (MetaApexItem) -> Unit,
    onDismiss: () -> Unit,
    isWatched: Boolean = false,
    onToggleWatched: (() -> Unit)? = null,
    favoriteBuildIds: Set<String> = emptySet(),
    onToggleFavoriteBuild: ((String) -> Unit)? = null,
    weaponPulseVotes: Map<String, Int> = emptyMap(),
    onSetWeaponPulseVote: ((Int) -> Unit)? = null,
    availableSetups: List<AttachedLoadoutSetup> = emptyList(),
    onSaveQuickSetup: ((setupName: String, slots: List<CatalogRepository.CustomBuildSlotInput>) -> Unit)? = null,
    onAdoptSetup: ((AttachedLoadoutSetup) -> Unit)? = null,
    comments: List<CommunityComment> = emptyList(),
    onAddComment: suspend (text: String, tags: List<String>, attachedSetup: AttachedLoadoutSetup?) -> CommunityCommentSubmitResult = { _, _, _ ->
        CommunityCommentSubmitResult(shouldClearInput = true)
    },
    onToggleCommentUpvote: (commentId: String) -> Unit = {},
    isLoadingComments: Boolean = false,
    cloudSessionActive: Boolean = false,
    activeOperatorName: String? = null,
    activeOperatorAvatarId: String? = null,
) {
    val context = LocalContext.current
    val clipboard = LocalClipboard.current
    val haptic = LocalHapticFeedback.current
    val coroutineScope = rememberCoroutineScope()
    var isSharingCard by remember { mutableStateOf(false) }
    var showQuickSetupDialog by rememberSaveable(weapon.id) { mutableStateOf(false) }
    var selectedBuildIdx by remember(weapon.id, modeId, buildsForWeapon) {
        mutableIntStateOf(preferredMetaBuildIndex(buildsForWeapon, modeId))
    }
    val activeBuild = buildsForWeapon.getOrNull(selectedBuildIdx) ?: buildsForWeapon.firstOrNull()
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
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top,
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(
                        text = stringResource(R.string.meta_dossier_kicker),
                        style = TacticalType.kicker,
                        color = ZonePulseColors.amber,
                    )
                    Text(
                        text = weapon.name,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = ZonePulseColors.text,
                    )
                    Text(
                        text = "${weapon.weaponClass} · ${stringResource(weapon.defaultRole.labelRes)}",
                        style = TacticalType.telemetry,
                        color = ZonePulseColors.muted,
                    )
                }
                Column(
                    horizontalAlignment = Alignment.End,
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    if (onToggleWatched != null) {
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
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                horizontalArrangement = Arrangement.spacedBy(5.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(
                                    imageVector = if (isWatched) Icons.Rounded.Star else Icons.Rounded.StarBorder,
                                    contentDescription = stringResource(R.string.meta_watch_cd, weapon.name),
                                    tint = if (isWatched) TacticalPalette.apexGold else ZonePulseColors.muted,
                                    modifier = Modifier.size(16.dp),
                                )
                                Text(
                                    text = stringResource(
                                        if (isWatched) R.string.meta_watching_btn else R.string.meta_watch_btn,
                                    ),
                                    style = TacticalType.kicker.copy(fontSize = 10.sp),
                                    color = if (isWatched) TacticalPalette.apexGold else ZonePulseColors.text,
                                )
                            }
                        }
                    }
                    if (weapon.compatibleApex.isNotEmpty() || activeBuild?.hasApexAttachment == true) {
                        StatusPill(
                            text = stringResource(R.string.meta_apex_conversion_badge),
                            containerColor = TacticalPalette.goldTint,
                            borderColor = TacticalPalette.goldBorder,
                            contentColor = TacticalPalette.apexGold,
                            icon = Icons.Rounded.Bolt,
                        )
                    }
                }
            }

            // Interactive Gunsmith Blueprint Silhouette Header (live editable hotspot pins)
            val initialSlotMap = remember(weapon.id, activeBuild?.id, activeBuild?.attachments) {
                activeBuild?.attachments
                    .orEmpty()
                    .filterNot(MetaBuildAttachmentItem::isApex)
                    .associate { att ->
                        att.slotId.uppercase() to CatalogRepository.CustomBuildSlotInput(
                            slotId = att.slotId.uppercase(),
                            attachmentName = att.attachmentName,
                            existingAttachmentId = att.attachmentId.takeIf { it.isNotBlank() },
                        )
                    }
            }
            val draftSlotMap = remember(weapon.id, activeBuild?.id) {
                mutableStateMapOf<String, CatalogRepository.CustomBuildSlotInput>().apply {
                    putAll(initialSlotMap)
                }
            }
            var savedCustomBannerName by remember(weapon.id, activeBuild?.id) {
                mutableStateOf<String?>(null)
            }
            val activeApexAttachment = remember(activeBuild) {
                activeBuild?.attachments?.firstOrNull(MetaBuildAttachmentItem::isApex)
            }
            val blockedSlotIds = activeApexAttachment?.blockedSlotIds.orEmpty()
            val isDraftModified = remember(draftSlotMap.toMap(), initialSlotMap) {
                val draftNormalized = draftSlotMap.entries.associate { (k, v) ->
                    k.uppercase() to v.attachmentName.trim().lowercase()
                }
                val initialNormalized = initialSlotMap.entries.associate { (k, v) ->
                    k.uppercase() to v.attachmentName.trim().lowercase()
                }
                draftNormalized != initialNormalized
            }
            val blueprintAccent = if (activeBuild?.hasApexAttachment == true) {
                TacticalPalette.apexGold
            } else {
                BrandColors.primary
            }

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = stringResource(R.string.meta_dossier_blueprint_kicker),
                    style = TacticalType.kicker.copy(fontSize = 9.5.sp),
                    color = blueprintAccent,
                )
                InteractiveGunsmithBlueprint(
                    weapon = weapon,
                    weaponClass = weapon.weaponClass,
                    selectedSlots = draftSlotMap,
                    extraPresetAttachments = activeBuild?.attachments.orEmpty(),
                    blockedSlotIds = blockedSlotIds,
                    hasApexConversion = activeBuild?.hasApexAttachment == true,
                    onSlotSelected = { slotId, selection ->
                        val key = slotId.uppercase()
                        if (selection == null) {
                            draftSlotMap.remove(key)
                        } else {
                            draftSlotMap[key] = selection
                        }
                        savedCustomBannerName = null
                    },
                )
                MetaMetricsBar(
                    ttkMs = activeBuild?.ttkMs,
                    pickRatePercent = activeBuild?.pickRatePercent,
                    easeScore = activeBuild?.easeScore,
                )
                RecoilPatternCard(
                    baseRise = activeBuild?.baseRecoilRise,
                    baseDrift = activeBuild?.baseRecoilDrift,
                    baseSpread = activeBuild?.baseRecoilSpread,
                    metaRise = activeBuild?.metaRecoilRise,
                    metaDrift = activeBuild?.metaRecoilDrift,
                    metaSpread = activeBuild?.metaRecoilSpread,
                )
                if (onSaveQuickSetup != null && isDraftModified) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        if (draftSlotMap.isNotEmpty()) {
                            val customName = if (activeBuild != null) {
                                "${activeBuild.label} Custom"
                            } else {
                                "${weapon.name} Custom"
                            }
                            Button(
                                onClick = {
                                    performTacticalHaptic(haptic)
                                    val slotsToSave = draftSlotMap.values
                                        .take(CommunityCommentCodec.MAX_SETUP_ATTACHMENTS)
                                    onSaveQuickSetup(customName, slotsToSave)
                                    savedCustomBannerName = customName
                                },
                                modifier = Modifier.weight(1f),
                                shape = TacticalShapes.innerTile,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = BrandColors.primary,
                                    contentColor = ZonePulseColors.background,
                                ),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.BookmarkAdd,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp),
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = stringResource(R.string.meta_gunsmith_save_custom_btn),
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                        OutlinedButton(
                            onClick = {
                                performTacticalHaptic(haptic)
                                draftSlotMap.clear()
                                draftSlotMap.putAll(initialSlotMap)
                                savedCustomBannerName = null
                            },
                            shape = TacticalShapes.innerTile,
                            border = BorderStroke(1.dp, ZonePulseColors.borderStrong),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = ZonePulseColors.muted),
                        ) {
                            Text(
                                text = stringResource(R.string.meta_gunsmith_reset_draft_btn),
                                maxLines = 1,
                            )
                        }
                    }
                }
                if (!savedCustomBannerName.isNullOrBlank()) {
                    Surface(
                        shape = TacticalShapes.innerTile,
                        color = TacticalPalette.signalTint,
                        border = BorderStroke(1.dp, TacticalPalette.signalBorder),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Check,
                                contentDescription = null,
                                tint = ZonePulseColors.signal,
                                modifier = Modifier.size(15.dp),
                            )
                            Text(
                                text = stringResource(
                                    R.string.meta_gunsmith_saved_banner,
                                    savedCustomBannerName.orEmpty(),
                                ),
                                style = MaterialTheme.typography.bodySmall,
                                color = ZonePulseColors.signal,
                            )
                        }
                    }
                }
            }

            // Community Pulse (strictly separated from objective MetaScore)
            CommunityPulseBar(
                weaponId = weapon.id,
                weaponName = weapon.name,
                userVotes = weaponPulseVotes,
                onSetVote = onSetWeaponPulseVote,
                compact = false,
            )

            HorizontalDivider(color = ZonePulseColors.border)

            // 1. Verified Meta Loadouts & Equipped Attachments (Top Priority)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(R.string.meta_dossier_loadouts_title),
                    style = TacticalType.kicker,
                    color = ZonePulseColors.amber,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                if (onSaveQuickSetup != null) {
                    Surface(
                        onClick = {
                            performTacticalHaptic(haptic)
                            showQuickSetupDialog = true
                        },
                        shape = TacticalShapes.pill,
                        color = BrandColors.primaryTint,
                        border = BorderStroke(1.dp, BrandColors.primaryBorder),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Build,
                                contentDescription = null,
                                tint = BrandColors.primary,
                                modifier = Modifier.size(13.dp),
                            )
                            Text(
                                text = stringResource(R.string.meta_dossier_quick_setup_btn),
                                style = TacticalType.kicker.copy(fontSize = 9.5.sp),
                                color = BrandColors.primary,
                                maxLines = 1,
                                softWrap = false,
                            )
                        }
                    }
                }
            }

            if (activeBuild != null) {
                if (buildsForWeapon.size > 1) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        buildsForWeapon.forEachIndexed { index, candidate ->
                            val isSelected = index == selectedBuildIdx
                            FilterChip(
                                selected = isSelected,
                                onClick = { selectedBuildIdx = index },
                                shape = TacticalShapes.innerTile,
                                label = { Text(candidate.label, maxLines = 1) },
                                colors = FilterChipDefaults.filterChipColors(
                                    containerColor = ZonePulseColors.raised,
                                    labelColor = ZonePulseColors.muted,
                                    selectedContainerColor = TacticalPalette.amberTint,
                                    selectedLabelColor = ZonePulseColors.amber,
                                ),
                                border = FilterChipDefaults.filterChipBorder(
                                    enabled = true,
                                    selected = isSelected,
                                    borderColor = ZonePulseColors.border,
                                    selectedBorderColor = TacticalPalette.amberBorder,
                                ),
                            )
                        }
                    }
                }

                val activeScoreText = activeBuild.scoreResult.score?.toString() ?: "—"
                val activeRoleLabel = stringResource(activeBuild.roleFilter.labelRes)
                val activeSlotsShare = if (activeBuild.attachments.isEmpty()) {
                    stringResource(R.string.meta_build_no_slots)
                } else {
                    activeBuild.attachments
                        .map { slot -> localizedSlotName(slot.slotId) to slot.attachmentName }
                        .joinToString("\n") { (slotName, attName) -> "• $slotName: $attName" }
                }
                val shareBuildBody = stringResource(
                    R.string.meta_build_share_text,
                    activeBuild.weaponName,
                    activeBuild.label,
                    modeLabel,
                    activeRoleLabel,
                    activeScoreText,
                    activeSlotsShare,
                    activeBuild.patchId,
                )

                Surface(
                    shape = TacticalShapes.innerTile,
                    color = ZonePulseColors.raised,
                    border = BorderStroke(1.dp, TacticalPalette.amberBorder),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.Top,
                        ) {
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(3.dp),
                            ) {
                                Text(
                                    text = activeBuild.label,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = ZonePulseColors.text,
                                )
                                Text(
                                    text = "$modeLabel · $activeRoleLabel",
                                    style = TacticalType.telemetry.copy(fontSize = 10.5.sp),
                                    color = ZonePulseColors.muted,
                                )
                            }
                            if (onToggleFavoriteBuild != null) {
                                val isBuildFav = activeBuild.id in favoriteBuildIds
                                Surface(
                                    onClick = {
                                        performTacticalHaptic(haptic)
                                        onToggleFavoriteBuild(activeBuild.id)
                                    },
                                    shape = TacticalShapes.pill,
                                    color = if (isBuildFav) TacticalPalette.goldTint else ZonePulseColors.surface,
                                    border = BorderStroke(
                                        1.dp,
                                        if (isBuildFav) TacticalPalette.goldBorder else ZonePulseColors.borderStrong,
                                    ),
                                ) {
                                    Icon(
                                        imageVector = if (isBuildFav) Icons.Rounded.Star else Icons.Rounded.StarBorder,
                                        contentDescription = stringResource(R.string.meta_build_favorite_cd, activeBuild.label),
                                        tint = if (isBuildFav) TacticalPalette.apexGold else ZonePulseColors.muted,
                                        modifier = Modifier
                                            .padding(5.dp)
                                            .size(16.dp),
                                    )
                                }
                            }
                        }

                        activeBuild.focusLabel.ifBlank { activeBuild.rationale }
                            .takeIf(String::isNotBlank)?.let { description ->
                            Text(
                                text = description,
                                style = MaterialTheme.typography.bodySmall,
                                color = ZonePulseColors.muted,
                                lineHeight = 18.sp,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        activeBuild.buildCode?.takeIf(String::isNotBlank)?.let { buildCode ->
                            var isBuildCodeCopied by remember(activeBuild.id, buildCode) {
                                mutableStateOf(false)
                            }
                            Surface(
                                shape = TacticalShapes.innerTile,
                                color = ZonePulseColors.surface,
                                border = BorderStroke(1.dp, ZonePulseColors.border),
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 10.dp, vertical = 7.dp),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Column(
                                        modifier = Modifier.weight(1f),
                                        verticalArrangement = Arrangement.spacedBy(2.dp),
                                    ) {
                                        Text(
                                            text = stringResource(R.string.meta_build_code_label),
                                            style = TacticalType.kicker.copy(fontSize = 9.sp),
                                            color = ZonePulseColors.muted,
                                        )
                                        Text(
                                            text = buildCode,
                                            style = TacticalType.telemetry,
                                            color = ZonePulseColors.text,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                    OutlinedButton(
                                        onClick = {
                                            coroutineScope.launch {
                                                clipboard.setClipEntry(
                                                    ClipEntry(ClipData.newPlainText("MW4 Build Code", buildCode)),
                                                )
                                                isBuildCodeCopied = true
                                                delay(1_500)
                                                isBuildCodeCopied = false
                                            }
                                        },
                                        contentPadding = PaddingValues(horizontal = 9.dp, vertical = 5.dp),
                                        shape = TacticalShapes.pill,
                                        border = BorderStroke(1.dp, BrandColors.primaryBorder),
                                    ) {
                                        Icon(
                                            imageVector = if (isBuildCodeCopied) Icons.Rounded.Check else Icons.Rounded.ContentCopy,
                                            contentDescription = null,
                                            modifier = Modifier.size(13.dp),
                                            tint = BrandColors.primary,
                                        )
                                        Spacer(Modifier.width(5.dp))
                                        Text(
                                            text = stringResource(
                                                if (isBuildCodeCopied) R.string.meta_build_code_copied
                                                else R.string.meta_build_code_copy
                                            ),
                                            style = TacticalType.kicker.copy(fontSize = 9.sp),
                                            color = BrandColors.primary,
                                            maxLines = 1,
                                        )
                                    }
                                }
                            }
                        }

                        Button(
                            onClick = {
                                performTacticalHaptic(haptic)
                                isSharingCard = true
                                coroutineScope.launch {
                                    val spec = LoadoutShareHelper.createSpecFromBuild(activeBuild, modeLabel)
                                    LoadoutShareHelper.shareLoadoutCard(context, spec)
                                    isSharingCard = false
                                }
                            },
                            enabled = !isSharingCard,
                            modifier = Modifier.fillMaxWidth(),
                            shape = TacticalShapes.innerTile,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = BrandColors.primary,
                                contentColor = ZonePulseColors.background,
                            ),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Share,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = if (isSharingCard) stringResource(R.string.meta_share_card_rendering) else stringResource(R.string.meta_share_card_btn),
                                fontWeight = FontWeight.Bold,
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Button(
                                onClick = { onCustomizeCopy(activeBuild) },
                                modifier = Modifier.weight(1f),
                                shape = TacticalShapes.innerTile,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = TacticalPalette.amberTint,
                                    contentColor = ZonePulseColors.amber,
                                ),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.ContentCopy,
                                    contentDescription = null,
                                    modifier = Modifier.size(15.dp),
                                )
                                Spacer(modifier = Modifier.size(6.dp))
                                Text(
                                    text = stringResource(R.string.meta_dossier_copy_to_custom),
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            OutlinedButton(
                                onClick = {
                                    shareVerifiedText(
                                        context,
                                        "${activeBuild.weaponName} · ${activeBuild.label}",
                                        shareBuildBody,
                                    )
                                },
                                shape = TacticalShapes.innerTile,
                                border = BorderStroke(1.dp, ZonePulseColors.borderStrong),
                                colors = ButtonDefaults.outlinedButtonColors(
                                    contentColor = ZonePulseColors.text,
                                ),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Share,
                                    contentDescription = stringResource(R.string.meta_build_share_btn),
                                    modifier = Modifier.size(15.dp),
                                )
                            }
                        }
                    }
                }
            } else {
                Surface(
                    shape = TacticalShapes.innerTile,
                    color = ZonePulseColors.raised,
                    border = BorderStroke(1.dp, ZonePulseColors.border),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.meta_dossier_no_loadout_title),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = ZonePulseColors.gold,
                        )
                        Text(
                            text = stringResource(R.string.meta_dossier_no_loadout_desc, weapon.name, modeLabel),
                            style = MaterialTheme.typography.bodySmall,
                            color = ZonePulseColors.muted,
                            lineHeight = 18.sp,
                        )
                    }
                }
            }

            HorizontalDivider(color = ZonePulseColors.border)

            // Community Field Reports / Comments Section (always available, incl. DMZ without active build)
            CommunityCommentsSection(
                weaponId = weapon.id,
                weaponName = weapon.name,
                comments = comments,
                onAddComment = onAddComment,
                onToggleUpvote = onToggleCommentUpvote,
                isLoadingComments = isLoadingComments,
                cloudSessionActive = cloudSessionActive,
                activeOperatorName = activeOperatorName,
                activeOperatorAvatarId = activeOperatorAvatarId,
                availableSetups = availableSetups,
                onAdoptSetup = onAdoptSetup,
                onOpenQuickSetupBuilder = if (onSaveQuickSetup != null) {
                    { showQuickSetupDialog = true }
                } else {
                    null
                },
            )

            if (weapon.compatibleApex.isNotEmpty()) {
                HorizontalDivider(color = ZonePulseColors.border)
                Text(
                    text = stringResource(R.string.meta_dossier_apex_title),
                    style = TacticalType.kicker,
                    color = ZonePulseColors.gold,
                )
                weapon.compatibleApex.forEach { apex ->
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(TacticalShapes.innerTile)
                            .clickable { onOpenApexDetail(apex) },
                        shape = TacticalShapes.innerTile,
                        color = ZonePulseColors.raised,
                        border = BorderStroke(1.dp, TacticalPalette.goldBorder),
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
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(3.dp),
                                ) {
                                    Text(
                                        text = apex.name,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = ZonePulseColors.text,
                                    )
                                    Text(
                                        text = localizedApexEffect(apex.id, apex.effect),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = ZonePulseColors.muted,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                Icon(
                                    imageVector = Icons.Rounded.ChevronRight,
                                    contentDescription = null,
                                    tint = ZonePulseColors.gold,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                            if (apex.blockedSlotIds.isNotEmpty()) {
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    apex.blockedSlotIds.sorted().forEach { blockedId ->
                                        StatusPill(
                                            text = stringResource(
                                                R.string.meta_apex_slot_blocked_badge,
                                                localizedSlotName(blockedId),
                                            ),
                                            containerColor = TacticalPalette.dangerTint,
                                            borderColor = TacticalPalette.dangerBorder,
                                            contentColor = ZonePulseColors.danger,
                                            icon = Icons.Rounded.Block,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            HorizontalDivider(color = ZonePulseColors.border)

            Text(
                text = stringResource(R.string.meta_dossier_patches_title),
                style = TacticalType.kicker,
                color = ZonePulseColors.gold,
            )

            if (weapon.allPatchChanges.isEmpty()) {
                Surface(
                    shape = TacticalShapes.innerTile,
                    color = ZonePulseColors.raised,
                    border = BorderStroke(1.dp, ZonePulseColors.border),
                ) {
                    Text(
                        text = stringResource(R.string.meta_dossier_no_patches),
                        style = MaterialTheme.typography.bodySmall,
                        color = ZonePulseColors.muted,
                        lineHeight = 18.sp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                    )
                }
            } else {
                weapon.allPatchChanges.forEach { change ->
                    Surface(
                        shape = TacticalShapes.innerTile,
                        color = ZonePulseColors.raised,
                        border = BorderStroke(1.dp, ZonePulseColors.border),
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = "${change.patchLabel} · ${change.publishedAt}",
                                    style = TacticalType.telemetry.copy(fontSize = 10.5.sp),
                                    color = ZonePulseColors.amber,
                                )
                                PatchTypeBadge(changeType = change.changeType)
                            }
                            Text(
                                text = localizedPatchSummary(change.id, change.summary),
                                style = MaterialTheme.typography.bodySmall,
                                color = ZonePulseColors.text.copy(alpha = 0.92f),
                                lineHeight = 18.sp,
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(4.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Button(
                    onClick = { onCreateLoadoutForWeapon(weapon) },
                    modifier = Modifier.weight(1f),
                    shape = TacticalShapes.innerTile,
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
                    Spacer(modifier = Modifier.size(6.dp))
                    Text(
                        text = stringResource(R.string.meta_dossier_build_for_weapon_btn, weapon.name),
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                if (weapon.sourceUrl.isNotBlank()) {
                    OutlinedButton(
                        onClick = { openExternalUrl(context, weapon.sourceUrl) },
                        shape = TacticalShapes.innerTile,
                        border = BorderStroke(1.dp, ZonePulseColors.borderStrong),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = ZonePulseColors.text),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                            contentDescription = stringResource(R.string.meta_detail_open_source),
                            modifier = Modifier.size(16.dp),
                        )
                    }
                }
            }
        }
    }

    if (showQuickSetupDialog && onSaveQuickSetup != null) {
        QuickWeaponSetupDialog(
            weapon = weapon,
            onSave = { setupName, slotInputs ->
                onSaveQuickSetup(setupName, slotInputs)
                showQuickSetupDialog = false
            },
            onDismiss = { showQuickSetupDialog = false },
        )
    }
}

@Composable
private fun QuickWeaponSetupDialog(
    weapon: MetaWeaponItem,
    onSave: (setupName: String, slots: List<CatalogRepository.CustomBuildSlotInput>) -> Unit,
    onDismiss: () -> Unit,
) {
    val haptic = LocalHapticFeedback.current
    val defaultName = stringResource(R.string.meta_quick_setup_default_name, weapon.name)
    var setupName by rememberSaveable(weapon.id) { mutableStateOf(defaultName) }
    val selectedSlots = remember(weapon.id) {
        mutableStateMapOf<String, CatalogRepository.CustomBuildSlotInput>()
    }
    val activeSlotCount = selectedSlots.size

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = ZonePulseColors.surface,
        titleContentColor = ZonePulseColors.text,
        textContentColor = ZonePulseColors.text,
        title = {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = stringResource(R.string.meta_quick_setup_kicker),
                        style = TacticalType.kicker,
                        color = BrandColors.primary,
                    )
                    StatusPill(
                        text = stringResource(
                            R.string.meta_quick_setup_slots_count,
                            activeSlotCount.coerceAtMost(CommunityCommentCodec.MAX_SETUP_ATTACHMENTS),
                        ),
                        containerColor = if (activeSlotCount >= CommunityCommentCodec.MAX_SETUP_ATTACHMENTS) {
                            TacticalPalette.amberTint
                        } else {
                            BrandColors.primaryTint
                        },
                        borderColor = if (activeSlotCount >= CommunityCommentCodec.MAX_SETUP_ATTACHMENTS) {
                            TacticalPalette.amberBorder
                        } else {
                            BrandColors.primaryBorder
                        },
                        contentColor = if (activeSlotCount >= CommunityCommentCodec.MAX_SETUP_ATTACHMENTS) {
                            ZonePulseColors.amber
                        } else {
                            BrandColors.primary
                        },
                    )
                }
                Text(
                    text = stringResource(R.string.meta_quick_setup_title, weapon.name),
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
                    .heightIn(max = 520.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                OutlinedTextField(
                    value = setupName,
                    onValueChange = { setupName = it },
                    label = { Text(stringResource(R.string.meta_quick_setup_name_label)) },
                    singleLine = true,
                    shape = TacticalShapes.innerTile,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = ZonePulseColors.raised,
                        unfocusedContainerColor = ZonePulseColors.raised,
                        focusedBorderColor = BrandColors.primaryBorder,
                        unfocusedBorderColor = ZonePulseColors.border,
                        focusedTextColor = ZonePulseColors.text,
                        unfocusedTextColor = ZonePulseColors.text,
                    ),
                    modifier = Modifier.fillMaxWidth(),
                )

                InteractiveGunsmithBlueprint(
                    weapon = weapon,
                    weaponClass = weapon.weaponClass,
                    selectedSlots = selectedSlots,
                    onSlotSelected = { slotId, selection ->
                        val key = slotId.uppercase()
                        if (selection == null) {
                            selectedSlots.remove(key)
                        } else {
                            selectedSlots[key] = selection
                        }
                    },
                )
            }
        },
        confirmButton = {
            val chosenSlots = selectedSlots.values
                .take(CommunityCommentCodec.MAX_SETUP_ATTACHMENTS)
            Button(
                onClick = {
                    performTacticalHaptic(haptic)
                    onSave(setupName.trim().ifEmpty { defaultName }, chosenSlots)
                },
                enabled = chosenSlots.isNotEmpty() && setupName.isNotBlank(),
                shape = TacticalShapes.pill,
                colors = ButtonDefaults.buttonColors(
                    containerColor = BrandColors.primary,
                    contentColor = ZonePulseColors.background,
                ),
            ) {
                Text(
                    text = stringResource(R.string.meta_quick_setup_save_btn),
                    fontWeight = FontWeight.Bold,
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(
                    text = stringResource(R.string.account_cancel_btn),
                    color = ZonePulseColors.muted,
                )
            }
        },
    )
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
internal fun CustomLoadoutEditorSheet(
    weapons: List<MetaWeaponItem>,
    initialWeaponId: String?,
    initialMode: GameMode,
    initialRole: MetaRoleFilter,
    editingBuild: MetaBuildItem?,
    templateBuild: MetaBuildItem? = null,
    isSaving: Boolean,
    errorMessage: String? = null,
    onSave: (
        buildId: String,
        weaponId: String,
        modeId: String,
        roleId: String,
        label: String,
        slots: List<CatalogRepository.CustomBuildSlotInput>,
        measurement: CatalogRepository.CustomBuildMeasurementInput?,
    ) -> Unit,
    onDismiss: () -> Unit,
) {
    val seedBuild = editingBuild ?: templateBuild
    val defaultWeapon = remember(weapons, seedBuild, initialWeaponId) {
        val targetId = seedBuild?.weaponId ?: initialWeaponId
        weapons.firstOrNull { it.id == targetId } ?: weapons.firstOrNull()
    }
    var selectedWeaponId by remember(defaultWeapon?.id) {
        mutableStateOf(defaultWeapon?.id.orEmpty())
    }
    val selectedWeapon = remember(weapons, selectedWeaponId) {
        weapons.firstOrNull { it.id == selectedWeaponId } ?: weapons.firstOrNull()
    }

    var selectedMode by remember(seedBuild, initialMode) {
        mutableStateOf(
            when (seedBuild?.modeId) {
                "BATTLE_ROYALE" -> GameMode.BattleRoyale
                "RESURGENCE" -> initialMode.takeIf { it in GameMode.selectableModes } ?: GameMode.BattleRoyale
                "DMZ" -> GameMode.Dmz
                else -> initialMode
            },
        )
    }

    var selectedRole by remember(seedBuild, initialRole, defaultWeapon?.defaultRole) {
        mutableStateOf(
            seedBuild?.roleFilter
                ?: initialRole.takeIf { it != MetaRoleFilter.ALL }
                ?: defaultWeapon?.defaultRole
                ?: MetaRoleFilter.LONG_RANGE,
        )
    }

    var labelText by remember(editingBuild, templateBuild) {
        mutableStateOf(
            when {
                editingBuild != null -> editingBuild.label
                templateBuild != null -> "${templateBuild.label} Custom"
                else -> ""
            },
        )
    }

    var selectedApexId by remember(seedBuild) {
        mutableStateOf(
            seedBuild?.attachments?.firstOrNull(MetaBuildAttachmentItem::isApex)?.attachmentId,
        )
    }

    val slotValues = remember(seedBuild) {
        mutableStateMapOf<String, String>().apply {
            GunsmithSlot.entries.forEach { slot ->
                val existing = seedBuild?.attachments
                    ?.firstOrNull { !it.isApex && it.slotId.equals(slot.id, ignoreCase = true) }
                    ?.attachmentName
                    .orEmpty()
                put(slot.id, existing)
            }
        }
    }

    val existingMeasurement = editingBuild?.measurement
    var includeMeasurement by remember(editingBuild) {
        mutableStateOf(existingMeasurement != null)
    }
    var armorProfile by remember(editingBuild) {
        mutableStateOf(existingMeasurement?.scenarioId ?: "3-plates-warzone")
    }
    var trustLevel by remember(editingBuild) {
        mutableStateOf(
            existingMeasurement?.confidence?.takeIf { it != TrustLevel.NONE } ?: TrustLevel.B,
        )
    }
    var sampleCount by remember(editingBuild) {
        mutableFloatStateOf((existingMeasurement?.sampleCount ?: 3).toFloat())
    }
    var damagePressure by remember(editingBuild) {
        mutableFloatStateOf((existingMeasurement?.damagePressure ?: 75.0).toFloat())
    }
    var control by remember(editingBuild) {
        mutableFloatStateOf((existingMeasurement?.control ?: 75.0).toFloat())
    }
    var handling by remember(editingBuild) {
        mutableFloatStateOf((existingMeasurement?.handling ?: 75.0).toFloat())
    }
    var magazineUptime by remember(editingBuild) {
        mutableFloatStateOf((existingMeasurement?.magazineUptime ?: 75.0).toFloat())
    }
    var roleFit by remember(editingBuild) {
        mutableFloatStateOf((existingMeasurement?.roleFit ?: 80.0).toFloat())
    }

    val selectedApex = remember(selectedWeapon, selectedApexId) {
        selectedWeapon?.compatibleApex?.firstOrNull { it.id == selectedApexId }
    }
    val blockedSlots = selectedApex?.blockedSlotIds ?: emptySet()

    val previewScoreResult = remember(
        includeMeasurement,
        selectedMode,
        armorProfile,
        trustLevel,
        damagePressure,
        control,
        handling,
        magazineUptime,
        roleFit,
    ) {
        if (!includeMeasurement) {
            evaluateMetaScore(
                inputs = MetaScoreInputs(null, null, null, null, null),
                trustLevel = TrustLevel.NONE,
                scenario = null,
            )
        } else {
            evaluateMetaScore(
                inputs = MetaScoreInputs(
                    damagePressure = damagePressure.roundToInt().toDouble(),
                    control = control.roundToInt().toDouble(),
                    handling = handling.roundToInt().toDouble(),
                    magazineUptime = magazineUptime.roundToInt().toDouble(),
                    roleFit = roleFit.roundToInt().toDouble(),
                ),
                trustLevel = trustLevel,
                scenario = MetaScoreScenario(
                    modeId = modeStorageId(selectedMode),
                    patchVersion = OfficialCatalogSeeder.CURRENT_PATCH_ID,
                    armorProfile = armorProfile,
                    testProtocol = "user-firing-range",
                ),
            )
        }
    }

    val textFieldColors = OutlinedTextFieldDefaults.colors(
        focusedBorderColor = ZonePulseColors.amber,
        unfocusedBorderColor = ZonePulseColors.borderStrong,
        disabledBorderColor = TacticalPalette.dangerBorder,
        focusedTextColor = ZonePulseColors.text,
        unfocusedTextColor = ZonePulseColors.text,
        disabledTextColor = ZonePulseColors.dim,
        focusedLabelColor = ZonePulseColors.amber,
        unfocusedLabelColor = ZonePulseColors.muted,
        disabledLabelColor = ZonePulseColors.danger,
        cursorColor = ZonePulseColors.amber,
    )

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
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = stringResource(
                        if (editingBuild != null) R.string.meta_editor_kicker_edit
                        else R.string.meta_editor_kicker_new,
                    ),
                    style = TacticalType.kicker,
                    color = ZonePulseColors.amber,
                )
                Text(
                    text = selectedWeapon?.name ?: stringResource(R.string.meta_header_title),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = ZonePulseColors.text,
                )
            }

            // Weapon chips
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = stringResource(R.string.meta_editor_weapon_label),
                    style = TacticalType.kicker,
                    color = ZonePulseColors.muted,
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    weapons.forEach { weapon ->
                        val isSelected = weapon.id == selectedWeapon?.id
                        FilterChip(
                            selected = isSelected,
                            onClick = {
                                selectedWeaponId = weapon.id
                                if (editingBuild == null) {
                                    selectedRole = weapon.defaultRole
                                }
                                if (weapon.compatibleApex.none { it.id == selectedApexId }) {
                                    selectedApexId = null
                                }
                            },
                            shape = TacticalShapes.innerTile,
                            label = {
                                Text(
                                    text = "${weapon.name} (${weapon.weaponClass})",
                                    maxLines = 1,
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
                                selected = isSelected,
                                borderColor = ZonePulseColors.border,
                                selectedBorderColor = TacticalPalette.amberBorder,
                            ),
                        )
                    }
                }
            }

            // Mode selector
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = stringResource(R.string.meta_editor_mode_label),
                    style = TacticalType.kicker,
                    color = ZonePulseColors.muted,
                )
                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    GameMode.selectableModes.forEachIndexed { index, mode ->
                        val selected = mode == selectedMode
                        SegmentedButton(
                            selected = selected,
                            onClick = { selectedMode = mode },
                            shape = SegmentedButtonDefaults.itemShape(
                                index = index,
                                count = GameMode.selectableModes.size,
                                baseShape = TacticalShapes.innerTile,
                            ),
                            colors = SegmentedButtonDefaults.colors(
                                activeContainerColor = TacticalPalette.amberTint,
                                activeContentColor = ZonePulseColors.amber,
                                activeBorderColor = TacticalPalette.amberBorder,
                                inactiveContainerColor = ZonePulseColors.raised,
                                inactiveContentColor = ZonePulseColors.muted,
                                inactiveBorderColor = ZonePulseColors.border,
                            ),
                            icon = {},
                        ) {
                            Text(
                                text = mode.label,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }

            // Role selector
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = stringResource(R.string.meta_editor_role_label),
                    style = TacticalType.kicker,
                    color = ZonePulseColors.muted,
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    listOf(
                        MetaRoleFilter.CLOSE,
                        MetaRoleFilter.LONG_RANGE,
                        MetaRoleFilter.SNIPER_SUPPORT,
                    ).forEach { role ->
                        val selected = role == selectedRole
                        FilterChip(
                            selected = selected,
                            onClick = { selectedRole = role },
                            shape = TacticalShapes.innerTile,
                            label = { Text(text = stringResource(role.labelRes)) },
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

            // Loadout label
            OutlinedTextField(
                value = labelText,
                onValueChange = { labelText = it },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                shape = TacticalShapes.innerTile,
                label = { Text(stringResource(R.string.meta_editor_name_label)) },
                placeholder = { Text(stringResource(R.string.meta_editor_name_placeholder)) },
                colors = textFieldColors,
            )

            // Optional compatible Apex conversion
            val compatibleApex = selectedWeapon?.compatibleApex.orEmpty()
            if (compatibleApex.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = stringResource(R.string.meta_editor_apex_label),
                        style = TacticalType.kicker,
                        color = ZonePulseColors.gold,
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        compatibleApex.forEach { apex ->
                            val selected = selectedApexId == apex.id
                            FilterChip(
                                selected = selected,
                                onClick = {
                                    selectedApexId = if (selected) null else apex.id
                                },
                                shape = TacticalShapes.innerTile,
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Rounded.Bolt,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp),
                                    )
                                },
                                label = { Text(apex.name) },
                                colors = FilterChipDefaults.filterChipColors(
                                    containerColor = ZonePulseColors.raised,
                                    labelColor = ZonePulseColors.muted,
                                    selectedContainerColor = TacticalPalette.goldTint,
                                    selectedLabelColor = ZonePulseColors.gold,
                                    selectedLeadingIconColor = ZonePulseColors.gold,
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
                }
            }

            // Gunsmith slots
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = stringResource(R.string.meta_editor_slots_label),
                    style = TacticalType.kicker,
                    color = ZonePulseColors.amber,
                )
                GunsmithSlot.entries.forEach { slot ->
                    val isBlocked = slot.id in blockedSlots
                    val quickPicks = remember(selectedWeapon, slot.id) {
                        GunsmithAttachmentCatalog.optionsForWeaponSlot(selectedWeapon, slot)
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        OutlinedTextField(
                            value = if (isBlocked) "" else slotValues[slot.id].orEmpty(),
                            onValueChange = { if (!isBlocked) slotValues[slot.id] = it },
                            enabled = !isBlocked,
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true,
                            shape = TacticalShapes.innerTile,
                            label = { Text(stringResource(slot.labelRes)) },
                            placeholder = {
                                Text(
                                    text = if (isBlocked) {
                                        stringResource(
                                            R.string.meta_editor_slot_blocked_hint,
                                            selectedApex?.name.orEmpty(),
                                        )
                                    } else {
                                        stringResource(R.string.meta_editor_slot_hint)
                                    },
                                )
                            },
                            leadingIcon = if (isBlocked) {
                                {
                                    Icon(
                                        imageVector = Icons.Rounded.Block,
                                        contentDescription = null,
                                        tint = ZonePulseColors.danger,
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                            } else {
                                null
                            },
                            colors = textFieldColors,
                        )
                        if (!isBlocked && quickPicks.isNotEmpty()) {
                            Text(
                                text = stringResource(R.string.meta_editor_quick_pick_hint),
                                style = TacticalType.telemetry.copy(fontSize = 10.sp),
                                color = ZonePulseColors.muted,
                            )
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                quickPicks.forEach { option ->
                                    val current = slotValues[slot.id].orEmpty().trim()
                                    val isPicked = current.equals(option.name, ignoreCase = true)
                                    FilterChip(
                                        selected = isPicked,
                                        onClick = {
                                            slotValues[slot.id] = if (isPicked) "" else option.name
                                        },
                                        shape = TacticalShapes.innerTile,
                                        label = {
                                            Text(
                                                text = option.name,
                                                maxLines = 1,
                                            )
                                        },
                                        colors = FilterChipDefaults.filterChipColors(
                                            containerColor = ZonePulseColors.raised,
                                            labelColor = ZonePulseColors.muted,
                                            selectedContainerColor = TacticalPalette.signalTint,
                                            selectedLabelColor = ZonePulseColors.signal,
                                        ),
                                        border = FilterChipDefaults.filterChipBorder(
                                            enabled = true,
                                            selected = isPicked,
                                            borderColor = ZonePulseColors.border,
                                            selectedBorderColor = TacticalPalette.signalBorder,
                                        ),
                                    )
                                }
                            }
                        }
                    }
                }
            }

            HorizontalDivider(color = ZonePulseColors.border)

            // Optional Firing-Range Score Inputs
            Surface(
                shape = TacticalShapes.innerTile,
                color = ZonePulseColors.raised,
                border = BorderStroke(1.dp, ZonePulseColors.border),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(R.string.meta_editor_score_toggle),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = ZonePulseColors.text,
                            )
                            Text(
                                text = stringResource(R.string.meta_editor_score_toggle_hint),
                                style = MaterialTheme.typography.bodySmall,
                                color = ZonePulseColors.muted,
                            )
                        }
                        Switch(
                            checked = includeMeasurement,
                            onCheckedChange = { includeMeasurement = it },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = ZonePulseColors.background,
                                checkedTrackColor = ZonePulseColors.amber,
                                uncheckedThumbColor = ZonePulseColors.muted,
                                uncheckedTrackColor = ZonePulseColors.surface,
                            ),
                        )
                    }

                    if (includeMeasurement) {
                        Text(
                            text = stringResource(R.string.meta_editor_scenario_label),
                            style = TacticalType.kicker,
                            color = ZonePulseColors.muted,
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf(
                                "3-plates-warzone" to R.string.meta_editor_scenario_3plates,
                                "2-plates" to R.string.meta_editor_scenario_2plates,
                            ).forEach { (id, labelRes) ->
                                val selected = armorProfile == id
                                FilterChip(
                                    selected = selected,
                                    onClick = { armorProfile = id },
                                    shape = TacticalShapes.innerTile,
                                    label = { Text(stringResource(labelRes)) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        containerColor = ZonePulseColors.surface,
                                        labelColor = ZonePulseColors.muted,
                                        selectedContainerColor = TacticalPalette.amberTint,
                                        selectedLabelColor = ZonePulseColors.amber,
                                    ),
                                )
                            }
                        }

                        Text(
                            text = stringResource(R.string.meta_editor_trust_label),
                            style = TacticalType.kicker,
                            color = ZonePulseColors.muted,
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf(TrustLevel.A, TrustLevel.B, TrustLevel.C).forEach { level ->
                                val selected = trustLevel == level
                                FilterChip(
                                    selected = selected,
                                    onClick = { trustLevel = level },
                                    shape = TacticalShapes.innerTile,
                                    label = { Text(level.name) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        containerColor = ZonePulseColors.surface,
                                        labelColor = ZonePulseColors.muted,
                                        selectedContainerColor = TacticalPalette.signalTint,
                                        selectedLabelColor = ZonePulseColors.signal,
                                    ),
                                )
                            }
                        }

                        EditorSliderRow(
                            label = stringResource(R.string.meta_editor_samples_label, sampleCount.roundToInt()),
                            value = sampleCount,
                            range = 1f..10f,
                            steps = 8,
                            onValueChange = { sampleCount = it },
                        )
                        EditorSliderRow(
                            label = stringResource(
                                R.string.meta_editor_factor_value,
                                stringResource(R.string.arsenal_factor_damage),
                                damagePressure.roundToInt(),
                            ),
                            value = damagePressure,
                            range = 0f..100f,
                            steps = 19,
                            onValueChange = { damagePressure = it },
                        )
                        EditorSliderRow(
                            label = stringResource(
                                R.string.meta_editor_factor_value,
                                stringResource(R.string.arsenal_factor_control),
                                control.roundToInt(),
                            ),
                            value = control,
                            range = 0f..100f,
                            steps = 19,
                            onValueChange = { control = it },
                        )
                        EditorSliderRow(
                            label = stringResource(
                                R.string.meta_editor_factor_value,
                                stringResource(R.string.arsenal_factor_handling),
                                handling.roundToInt(),
                            ),
                            value = handling,
                            range = 0f..100f,
                            steps = 19,
                            onValueChange = { handling = it },
                        )
                        EditorSliderRow(
                            label = stringResource(
                                R.string.meta_editor_factor_value,
                                stringResource(R.string.arsenal_factor_uptime),
                                magazineUptime.roundToInt(),
                            ),
                            value = magazineUptime,
                            range = 0f..100f,
                            steps = 19,
                            onValueChange = { magazineUptime = it },
                        )
                        EditorSliderRow(
                            label = stringResource(
                                R.string.meta_editor_factor_value,
                                stringResource(R.string.arsenal_factor_role),
                                roleFit.roundToInt(),
                            ),
                            value = roleFit,
                            range = 0f..100f,
                            steps = 19,
                            onValueChange = { roleFit = it },
                        )

                        Text(
                            text = stringResource(
                                R.string.meta_editor_preview_score,
                                previewScoreResult.score?.toString() ?: "—",
                            ),
                            style = TacticalType.telemetry,
                            color = ZonePulseColors.signal,
                        )
                    }
                }
            }

            if (!errorMessage.isNullOrBlank()) {
                Surface(
                    shape = TacticalShapes.innerTile,
                    color = TacticalPalette.dangerTint,
                    border = BorderStroke(1.dp, TacticalPalette.dangerBorder),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = errorMessage,
                        style = MaterialTheme.typography.bodySmall,
                        color = TrustSemanticColors.revokedRed,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                OutlinedButton(
                    onClick = onDismiss,
                    modifier = Modifier.weight(1f),
                    shape = TacticalShapes.innerTile,
                    border = BorderStroke(1.dp, ZonePulseColors.borderStrong),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = ZonePulseColors.text),
                ) {
                    Text(stringResource(R.string.meta_editor_cancel_btn))
                }
                Button(
                    onClick = {
                        val weapon = selectedWeapon ?: return@Button
                        val buildId = editingBuild?.id ?: "custom-${UUID.randomUUID()}"
                        val chosenSlots = buildList {
                            if (selectedApex != null) {
                                add(
                                    CatalogRepository.CustomBuildSlotInput(
                                        slotId = "APEX",
                                        attachmentName = selectedApex.name,
                                        existingAttachmentId = selectedApex.id,
                                    ),
                                )
                            }
                            GunsmithSlot.entries.forEach { slot ->
                                if (slot.id !in blockedSlots) {
                                    val name = slotValues[slot.id].orEmpty().trim()
                                    if (name.isNotEmpty()) {
                                        val matchedCatalogId = weapon.compatibleAttachments
                                            .firstOrNull {
                                                !it.isApex &&
                                                    it.slotId.equals(slot.id, ignoreCase = true) &&
                                                    it.name.equals(name, ignoreCase = true)
                                            }
                                            ?.id
                                        add(
                                            CatalogRepository.CustomBuildSlotInput(
                                                slotId = slot.id,
                                                attachmentName = name,
                                                existingAttachmentId = matchedCatalogId,
                                            ),
                                        )
                                    }
                                }
                            }
                        }
                        val today = LocalDate.now().toString()
                        val measurementInput = if (includeMeasurement) {
                            CatalogRepository.CustomBuildMeasurementInput(
                                scenarioId = armorProfile,
                                damagePressure = damagePressure.roundToInt().toDouble(),
                                control = control.roundToInt().toDouble(),
                                handling = handling.roundToInt().toDouble(),
                                magazineUptime = magazineUptime.roundToInt().toDouble(),
                                roleFit = roleFit.roundToInt().toDouble(),
                                confidence = trustLevel.name,
                                sampleCount = sampleCount.roundToInt().coerceAtLeast(1),
                                measuredAt = today,
                            )
                        } else {
                            null
                        }
                        onSave(
                            buildId,
                            weapon.id,
                            modeStorageId(selectedMode),
                            roleStorageId(selectedRole),
                            labelText.trim(),
                            chosenSlots,
                            measurementInput,
                        )
                    },
                    enabled = labelText.trim().isNotEmpty() && selectedWeapon != null && !isSaving,
                    modifier = Modifier.weight(1f),
                    shape = TacticalShapes.innerTile,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = ZonePulseColors.amber,
                        contentColor = ZonePulseColors.background,
                    ),
                ) {
                    Text(
                        text = stringResource(R.string.meta_editor_save_btn),
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
        }
    }
}

@Composable
private fun EditorSliderRow(
    label: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    steps: Int,
    onValueChange: (Float) -> Unit,
) {
    val sliderState = remember(steps, range) {
        SliderState(
            value = value,
            steps = steps,
            trackRange = range,
        )
    }
    LaunchedEffect(value) {
        if (kotlin.math.abs(sliderState.value - value) > 0.0001f) {
            sliderState.value = value
        }
    }
    Column {
        Text(
            text = label,
            style = TacticalType.telemetry.copy(fontSize = 11.sp),
            color = ZonePulseColors.text,
        )
        Slider(
            state = sliderState,
            onValueChange = { updated ->
                sliderState.value = updated
                onValueChange(updated)
            },
            colors = SliderDefaults.colors(
                thumbColor = ZonePulseColors.amber,
                activeTrackColor = ZonePulseColors.amber,
                inactiveTrackColor = ZonePulseColors.borderStrong,
            ),
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun MetaBuildCompareSheet(
    buildA: MetaBuildItem,
    buildB: MetaBuildItem,
    onClearCompare: () -> Unit,
    onDismiss: () -> Unit,
) {
    val scenarioMismatch = buildA.modeId != buildB.modeId ||
        buildA.patchId != buildB.patchId ||
        buildA.scoreResult.trustLevel != buildB.scoreResult.trustLevel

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
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.meta_compare_kicker),
                        style = TacticalType.kicker,
                        color = ZonePulseColors.amber,
                    )
                    Text(
                        text = stringResource(R.string.meta_compare_title),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = ZonePulseColors.text,
                    )
                }
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.CompareArrows,
                    contentDescription = null,
                    tint = ZonePulseColors.amber,
                    modifier = Modifier.size(24.dp),
                )
            }

            if (scenarioMismatch) {
                Surface(
                    shape = TacticalShapes.innerTile,
                    color = TacticalPalette.goldTint,
                    border = BorderStroke(1.dp, TacticalPalette.goldBorder),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(10.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Warning,
                            contentDescription = null,
                            tint = ZonePulseColors.gold,
                            modifier = Modifier.size(18.dp),
                        )
                        Text(
                            text = stringResource(R.string.meta_compare_mismatch_warning),
                            style = MaterialTheme.typography.bodySmall,
                            color = ZonePulseColors.gold,
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                CompareHeaderCard(build = buildA, modifier = Modifier.weight(1f))
                CompareHeaderCard(build = buildB, modifier = Modifier.weight(1f))
            }

            CompareMetricRow(
                label = stringResource(R.string.meta_compare_score_row),
                left = buildA.scoreResult.score?.toString() ?: "—",
                right = buildB.scoreResult.score?.toString() ?: "—",
            )
            CompareMetricRow(
                label = stringResource(R.string.meta_compare_trust_row),
                left = buildA.scoreResult.trustLevel.name,
                right = buildB.scoreResult.trustLevel.name,
            )
            CompareMetricRow(
                label = stringResource(R.string.meta_compare_mode_row),
                left = "${buildA.modeId} · ${stringResource(buildA.roleFilter.labelRes)}",
                right = "${buildB.modeId} · ${stringResource(buildB.roleFilter.labelRes)}",
            )

            if (buildA.measurement != null || buildB.measurement != null) {
                HorizontalDivider(color = ZonePulseColors.border)
                Text(
                    text = stringResource(R.string.meta_build_subscores_title),
                    style = TacticalType.kicker,
                    color = ZonePulseColors.amber,
                )
                CompareMetricRow(
                    label = stringResource(R.string.arsenal_factor_damage),
                    left = buildA.measurement?.damagePressure?.roundToInt()?.toString() ?: "—",
                    right = buildB.measurement?.damagePressure?.roundToInt()?.toString() ?: "—",
                )
                CompareMetricRow(
                    label = stringResource(R.string.arsenal_factor_control),
                    left = buildA.measurement?.control?.roundToInt()?.toString() ?: "—",
                    right = buildB.measurement?.control?.roundToInt()?.toString() ?: "—",
                )
                CompareMetricRow(
                    label = stringResource(R.string.arsenal_factor_handling),
                    left = buildA.measurement?.handling?.roundToInt()?.toString() ?: "—",
                    right = buildB.measurement?.handling?.roundToInt()?.toString() ?: "—",
                )
                CompareMetricRow(
                    label = stringResource(R.string.arsenal_factor_uptime),
                    left = buildA.measurement?.magazineUptime?.roundToInt()?.toString() ?: "—",
                    right = buildB.measurement?.magazineUptime?.roundToInt()?.toString() ?: "—",
                )
                CompareMetricRow(
                    label = stringResource(R.string.arsenal_factor_role),
                    left = buildA.measurement?.roleFit?.roundToInt()?.toString() ?: "—",
                    right = buildB.measurement?.roleFit?.roundToInt()?.toString() ?: "—",
                )
            }

            HorizontalDivider(color = ZonePulseColors.border)
            Text(
                text = stringResource(R.string.meta_build_slots_title),
                style = TacticalType.kicker,
                color = ZonePulseColors.amber,
            )

            val apexA = buildA.attachments.firstOrNull(MetaBuildAttachmentItem::isApex)?.attachmentName ?: "—"
            val apexB = buildB.attachments.firstOrNull(MetaBuildAttachmentItem::isApex)?.attachmentName ?: "—"
            if (apexA != "—" || apexB != "—") {
                CompareMetricRow(
                    label = stringResource(R.string.arsenal_apex_pill),
                    left = apexA,
                    right = apexB,
                )
            }
            GunsmithSlot.entries.forEach { slot ->
                val left = buildA.attachments.firstOrNull { it.slotId.equals(slot.id, ignoreCase = true) }?.attachmentName ?: "—"
                val right = buildB.attachments.firstOrNull { it.slotId.equals(slot.id, ignoreCase = true) }?.attachmentName ?: "—"
                if (left != "—" || right != "—") {
                    CompareMetricRow(
                        label = stringResource(slot.labelRes),
                        left = left,
                        right = right,
                    )
                }
            }

            TextButton(
                onClick = {
                    onClearCompare()
                    onDismiss()
                },
                modifier = Modifier.align(Alignment.End),
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
            ) {
                Text(
                    text = stringResource(R.string.meta_compare_clear_btn),
                    color = ZonePulseColors.amber,
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ImportLoadoutSheet(
    onImportLoadout: (ZonePulseLoadoutExport) -> Unit,
    onDismiss: () -> Unit,
    isImporting: Boolean = false,
    errorMessage: String? = null,
) {
    val clipboard = LocalClipboard.current
    val scope = rememberCoroutineScope()
    var inputText by remember { mutableStateOf("") }
    val parsedExport = remember(inputText) { LoadoutExportCodec.parseLoadoutJson(inputText) }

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
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.meta_import_kicker),
                        style = TacticalType.kicker,
                        color = BrandColors.primary,
                    )
                    Text(
                        text = stringResource(R.string.meta_import_title),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = ZonePulseColors.text,
                    )
                }
                OutlinedButton(
                    onClick = {
                        scope.launch {
                            val clipData = clipboard.getClipEntry()?.clipData
                            val clipText = clipData
                                ?.takeIf { it.itemCount > 0 }
                                ?.getItemAt(0)
                                ?.text
                                ?.toString()
                                .orEmpty()
                            if (clipText.isNotBlank()) {
                                inputText = clipText
                            }
                        }
                    },
                    shape = TacticalShapes.pill,
                    border = BorderStroke(1.dp, BrandColors.primaryBorder),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.ContentCopy,
                        contentDescription = null,
                        tint = BrandColors.primary,
                        modifier = Modifier.size(14.dp),
                    )
                    Spacer(modifier = Modifier.size(4.dp))
                    Text(
                        text = stringResource(R.string.meta_import_paste_btn),
                        style = TacticalType.kicker.copy(fontSize = 10.sp),
                        color = BrandColors.primary,
                    )
                }
            }

            OutlinedTextField(
                value = inputText,
                onValueChange = { inputText = it },
                placeholder = { Text(stringResource(R.string.meta_import_hint), fontSize = 12.sp, color = ZonePulseColors.muted) },
                minLines = 4,
                maxLines = 8,
                shape = TacticalShapes.innerTile,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = ZonePulseColors.raised,
                    unfocusedContainerColor = ZonePulseColors.raised,
                    focusedBorderColor = BrandColors.primaryBorder,
                    unfocusedBorderColor = ZonePulseColors.border,
                    focusedTextColor = ZonePulseColors.text,
                    unfocusedTextColor = ZonePulseColors.text,
                ),
                modifier = Modifier.fillMaxWidth(),
            )

            if (inputText.isNotBlank() && parsedExport == null) {
                Text(
                    text = stringResource(R.string.meta_import_invalid),
                    style = MaterialTheme.typography.bodySmall,
                    color = TrustSemanticColors.revokedRed,
                )
            }

            if (parsedExport != null) {
                Surface(
                    shape = TacticalShapes.innerTile,
                    color = ZonePulseColors.raised,
                    border = BorderStroke(1.dp, BrandColors.primaryBorder),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            text = stringResource(
                                R.string.meta_import_preview_title,
                                parsedExport.weaponName,
                                parsedExport.label,
                            ),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = ZonePulseColors.text,
                        )
                        Text(
                            text = stringResource(
                                R.string.meta_import_preview_meta,
                                parsedExport.modeId,
                                parsedExport.slots.size,
                            ),
                            style = TacticalType.telemetry.copy(fontSize = 11.sp),
                            color = BrandColors.primary,
                        )
                        parsedExport.slots.forEach { slot ->
                            Text(
                                text = "• ${slot.slotId}: ${slot.attachmentName}",
                                style = MaterialTheme.typography.bodySmall,
                                color = ZonePulseColors.muted,
                            )
                        }
                    }
                }

                if (!errorMessage.isNullOrBlank()) {
                    Surface(
                        shape = TacticalShapes.innerTile,
                        color = TacticalPalette.dangerTint,
                        border = BorderStroke(1.dp, TacticalPalette.dangerBorder),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = errorMessage,
                            style = MaterialTheme.typography.bodySmall,
                            color = TrustSemanticColors.revokedRed,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        )
                    }
                }

                Button(
                    onClick = { onImportLoadout(parsedExport) },
                    enabled = !isImporting,
                    shape = TacticalShapes.pill,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = BrandColors.primary,
                        contentColor = ZonePulseColors.background,
                    ),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = stringResource(R.string.meta_import_save_btn),
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
        }
    }
}

@Composable
private fun CompareHeaderCard(
    build: MetaBuildItem,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier,
        shape = TacticalShapes.innerTile,
        color = ZonePulseColors.raised,
        border = BorderStroke(1.dp, TacticalPalette.amberBorder),
    ) {
        Column(
            modifier = Modifier.padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = build.weaponName,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = ZonePulseColors.text,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = build.label,
                style = MaterialTheme.typography.bodySmall,
                color = ZonePulseColors.amber,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun CompareMetricRow(
    label: String,
    left: String,
    right: String,
) {
    Surface(
        shape = TacticalShapes.innerTile,
        color = ZonePulseColors.raised,
        border = BorderStroke(1.dp, ZonePulseColors.border),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                text = label,
                style = TacticalType.kicker.copy(fontSize = 10.sp),
                color = ZonePulseColors.muted,
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = left,
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.SemiBold,
                    color = ZonePulseColors.text,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    text = right,
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.SemiBold,
                    color = ZonePulseColors.text,
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun CommunityCommentsSection(
    weaponId: String,
    weaponName: String,
    comments: List<CommunityComment>,
    onAddComment: suspend (text: String, tags: List<String>, attachedSetup: AttachedLoadoutSetup?) -> CommunityCommentSubmitResult,
    onToggleUpvote: (commentId: String) -> Unit,
    modifier: Modifier = Modifier,
    isLoadingComments: Boolean = false,
    cloudSessionActive: Boolean = false,
    activeOperatorName: String? = null,
    activeOperatorAvatarId: String? = null,
    availableSetups: List<AttachedLoadoutSetup> = emptyList(),
    onAdoptSetup: ((AttachedLoadoutSetup) -> Unit)? = null,
    onOpenQuickSetupBuilder: (() -> Unit)? = null,
) {
    val haptic = LocalHapticFeedback.current
    val locale = androidx.compose.ui.platform.LocalLocale.current.platformLocale
    val coroutineScope = rememberCoroutineScope()
    var sortOrder by rememberSaveable(weaponId) { mutableStateOf(CommentSortOrder.TOP) }
    var selectedTags by remember(weaponId) { mutableStateOf(setOf<String>()) }
    var newCommentText by rememberSaveable(weaponId) { mutableStateOf("") }
    var attachedSetup by remember(weaponId) { mutableStateOf<AttachedLoadoutSetup?>(null) }
    var showSetupPicker by remember(weaponId) { mutableStateOf(false) }
    var adoptedCommentIds by remember(weaponId) { mutableStateOf(setOf<String>()) }
    var isSubmitting by remember(weaponId) { mutableStateOf(false) }
    var feedbackNotice by remember(weaponId) { mutableStateOf<Pair<String, Boolean>?>(null) }

    val sortedComments = remember(comments, sortOrder) {
        CommunityCommentCodec.sortComments(comments, sortOrder)
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = stringResource(R.string.meta_comments_section_title),
                style = TacticalType.kicker,
                color = ZonePulseColors.amber,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )

            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                listOf(
                    CommentSortOrder.TOP to R.string.meta_comments_sort_top,
                    CommentSortOrder.NEWEST to R.string.meta_comments_sort_newest,
                ).forEach { (order, labelRes) ->
                    val isSelected = sortOrder == order
                    Surface(
                        selected = isSelected,
                        onClick = {
                            performTacticalHaptic(haptic)
                            sortOrder = order
                        },
                        shape = TacticalShapes.innerTile,
                        color = if (isSelected) TacticalPalette.amberTint else ZonePulseColors.raised,
                        border = BorderStroke(
                            1.dp,
                            if (isSelected) TacticalPalette.amberBorder else ZonePulseColors.border,
                        ),
                    ) {
                        Text(
                            text = stringResource(labelRes),
                            fontSize = 10.sp,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                            color = if (isSelected) ZonePulseColors.amber else ZonePulseColors.muted,
                            maxLines = 1,
                            softWrap = false,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                        )
                    }
                }
            }
        }

        if (isLoadingComments) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                LinearProgressIndicator(
                    modifier = Modifier.fillMaxWidth(),
                    color = BrandColors.primary,
                    trackColor = ZonePulseColors.raised,
                )
                Text(
                    text = stringResource(R.string.meta_comments_loading),
                    style = TacticalType.telemetry.copy(fontSize = 10.sp),
                    color = ZonePulseColors.muted,
                )
            }
        }

        if (sortedComments.isEmpty() && !isLoadingComments) {
            EmptyIntelState(
                icon = Icons.Rounded.ChatBubbleOutline,
                title = stringResource(R.string.meta_comments_empty_title),
                badgeText = weaponName,
                description = stringResource(R.string.meta_comments_empty_desc),
                accentColor = BrandColors.primary,
            )
        } else {
            sortedComments.forEach { comment ->
                val formattedTime = remember(comment.createdAtEpochMs, locale) {
                    CommunityCommentCodec.formatTimestamp(comment.createdAtEpochMs, locale)
                }
                val resolvedAvatar = remember(comment.avatarId) {
                    comment.avatarId?.let { OperatorAvatar.fromId(it) }
                }
                val displayAuthor = remember(comment.author, comment.isCloud) {
                    if (comment.isCloud && !comment.author.startsWith("@")) {
                        "@${comment.author}"
                    } else {
                        comment.author
                    }
                }
                TacticalCard(
                    borderColor = ZonePulseColors.borderStrong,
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Row(
                                modifier = Modifier.weight(1f),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                if (resolvedAvatar != null) {
                                    OperatorAvatarBadge(avatar = resolvedAvatar)
                                }
                                Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                                    Text(
                                        text = displayAuthor,
                                        style = TacticalType.kicker.copy(fontSize = 10.5.sp),
                                        color = BrandColors.primary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        text = if (resolvedAvatar != null) {
                                            "${resolvedAvatar.label.uppercase()} · $formattedTime"
                                        } else {
                                            formattedTime
                                        },
                                        style = TacticalType.telemetry.copy(fontSize = 9.5.sp),
                                        color = ZonePulseColors.muted,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                            Surface(
                                onClick = {
                                    performTacticalHaptic(haptic)
                                    onToggleUpvote(comment.id)
                                },
                                shape = TacticalShapes.pill,
                                color = if (comment.isUpvotedByMe) TacticalPalette.signalTint else ZonePulseColors.surface,
                                border = BorderStroke(
                                    1.dp,
                                    if (comment.isUpvotedByMe) TacticalPalette.signalBorder else ZonePulseColors.border,
                                ),
                            ) {
                                Text(
                                    text = "👍 ${stringResource(R.string.meta_comments_upvote_btn, comment.upvotes)}",
                                    style = TacticalType.kicker.copy(fontSize = 9.5.sp),
                                    color = if (comment.isUpvotedByMe) ZonePulseColors.signal else ZonePulseColors.muted,
                                    maxLines = 1,
                                    softWrap = false,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                )
                            }
                        }

                        val statusBadgeLabel = when (comment.status) {
                            "PENDING" -> stringResource(R.string.meta_comments_status_pending)
                            "REJECTED" -> stringResource(R.string.meta_comments_status_rejected)
                            "REMOVED" -> stringResource(R.string.meta_comments_status_removed)
                            else -> null
                        }

                        if (comment.tags.isNotEmpty() || statusBadgeLabel != null) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                if (statusBadgeLabel != null) {
                                    val isDangerStatus = comment.status == "REJECTED" || comment.status == "REMOVED"
                                    StatusPill(
                                        text = statusBadgeLabel,
                                        containerColor = if (isDangerStatus) {
                                            TacticalPalette.dangerTint
                                        } else {
                                            TacticalPalette.amberTint
                                        },
                                        borderColor = if (isDangerStatus) {
                                            TacticalPalette.dangerBorder
                                        } else {
                                            TacticalPalette.amberBorder
                                        },
                                        contentColor = if (isDangerStatus) {
                                            ZonePulseColors.danger
                                        } else {
                                            ZonePulseColors.amber
                                        },
                                    )
                                }
                                comment.tags.forEach { tag ->
                                    val displayTag = if (tag == CommunityCommentCodec.TAG_APEX_CONVERSION) {
                                        stringResource(R.string.meta_comment_tag_apex_conversion)
                                    } else {
                                        tag
                                    }
                                    StatusPill(
                                        text = displayTag,
                                        containerColor = TacticalPalette.amberTint,
                                        borderColor = TacticalPalette.amberBorder,
                                        contentColor = ZonePulseColors.amber,
                                    )
                                }
                            }
                        }

                        if (comment.text.isNotBlank()) {
                            Text(
                                text = comment.text,
                                style = MaterialTheme.typography.bodyMedium,
                                color = ZonePulseColors.text,
                                lineHeight = 18.sp,
                            )
                        }

                        comment.attachedSetup?.let { setup ->
                            AttachedSetupMiniCard(
                                setup = setup,
                                isAdopted = comment.id in adoptedCommentIds,
                                onAdopt = if (onAdoptSetup != null) {
                                    {
                                        performTacticalHaptic(haptic)
                                        adoptedCommentIds = adoptedCommentIds + comment.id
                                        onAdoptSetup(setup)
                                    }
                                } else {
                                    null
                                },
                            )
                        }
                    }
                }
            }
        }

        Surface(
            shape = TacticalShapes.innerTile,
            color = ZonePulseColors.raised,
            border = BorderStroke(1.dp, ZonePulseColors.border),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier.padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (cloudSessionActive && !activeOperatorName.isNullOrBlank()) {
                    val activeAvatar = OperatorAvatar.fromId(activeOperatorAvatarId)
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        OperatorAvatarBadge(avatar = activeAvatar)
                        Text(
                            text = stringResource(
                                R.string.meta_comments_posting_as,
                                activeOperatorName,
                                activeAvatar.label,
                            ),
                            style = TacticalType.telemetry.copy(fontSize = 10.5.sp),
                            color = BrandColors.primary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                } else {
                    Text(
                        text = stringResource(
                            if (cloudSessionActive) {
                                R.string.meta_comments_needs_profile_hint
                            } else {
                                R.string.meta_comments_local_hint
                            },
                        ),
                        style = TacticalType.telemetry.copy(fontSize = 10.sp),
                        color = ZonePulseColors.muted,
                        lineHeight = 14.sp,
                    )
                }

                Text(
                    text = stringResource(R.string.meta_comments_tags_label),
                    style = TacticalType.kicker.copy(fontSize = 9.5.sp),
                    color = ZonePulseColors.muted,
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    CommunityCommentCodec.QUICK_TAGS.forEach { tag ->
                        val selected = tag in selectedTags
                        val labelText = if (tag == CommunityCommentCodec.TAG_APEX_CONVERSION) {
                            stringResource(R.string.meta_comment_tag_apex_conversion)
                        } else {
                            tag
                        }
                        FilterChip(
                            selected = selected,
                            onClick = {
                                performTacticalHaptic(haptic)
                                selectedTags = if (selected) selectedTags - tag else selectedTags + tag
                            },
                            shape = TacticalShapes.pill,
                            label = { Text(labelText, fontSize = 10.sp) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = TacticalPalette.amberTint,
                                selectedLabelColor = ZonePulseColors.amber,
                            ),
                        )
                    }
                }

                // Compact button to attach a saved loadout setup + removable preview pill
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Surface(
                        onClick = {
                            performTacticalHaptic(haptic)
                            showSetupPicker = true
                        },
                        shape = TacticalShapes.pill,
                        color = if (attachedSetup != null) BrandColors.primaryTint else ZonePulseColors.surface,
                        border = BorderStroke(
                            1.dp,
                            if (attachedSetup != null) BrandColors.primaryBorder else ZonePulseColors.borderStrong,
                        ),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.AttachFile,
                                contentDescription = null,
                                tint = BrandColors.primary,
                                modifier = Modifier.size(14.dp),
                            )
                            Text(
                                text = stringResource(R.string.meta_comments_attach_setup_btn),
                                style = TacticalType.kicker.copy(fontSize = 9.5.sp),
                                color = BrandColors.primary,
                                maxLines = 1,
                                softWrap = false,
                            )
                        }
                    }

                    attachedSetup?.let { selected ->
                        Surface(
                            shape = TacticalShapes.pill,
                            color = TacticalPalette.amberTint,
                            border = BorderStroke(1.dp, TacticalPalette.amberBorder),
                            modifier = Modifier.weight(1f),
                        ) {
                            Row(
                                modifier = Modifier.padding(start = 9.dp, end = 5.dp, top = 4.dp, bottom = 4.dp),
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = stringResource(
                                        R.string.meta_comments_attached_preview,
                                        selected.name,
                                        selected.attachments.size,
                                    ),
                                    style = TacticalType.telemetry.copy(fontSize = 10.sp),
                                    color = ZonePulseColors.amber,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f),
                                )
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = stringResource(R.string.meta_comments_remove_setup_cd),
                                    tint = ZonePulseColors.amber,
                                    modifier = Modifier
                                        .size(16.dp)
                                        .clip(TacticalShapes.pill)
                                        .clickable { attachedSetup = null },
                                )
                            }
                        }
                    }
                }

                OutlinedTextField(
                    value = newCommentText,
                    onValueChange = {
                        newCommentText = it
                        feedbackNotice = null
                    },
                    placeholder = {
                        Text(
                            text = stringResource(R.string.meta_comments_input_placeholder),
                            fontSize = 11.5.sp,
                            color = ZonePulseColors.muted,
                        )
                    },
                    minLines = 2,
                    maxLines = 4,
                    shape = TacticalShapes.innerTile,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = ZonePulseColors.surface,
                        unfocusedContainerColor = ZonePulseColors.surface,
                        focusedBorderColor = BrandColors.primaryBorder,
                        unfocusedBorderColor = ZonePulseColors.border,
                        focusedTextColor = ZonePulseColors.text,
                        unfocusedTextColor = ZonePulseColors.text,
                    ),
                    modifier = Modifier.fillMaxWidth(),
                )

                feedbackNotice?.let { (message, isError) ->
                    if (message.isNotBlank()) {
                        val accentColor = if (isError) ZonePulseColors.danger else BrandColors.primary
                        Surface(
                            shape = TacticalShapes.innerTile,
                            color = accentColor.copy(alpha = 0.12f),
                            border = BorderStroke(1.dp, accentColor.copy(alpha = 0.45f)),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(
                                text = message,
                                style = MaterialTheme.typography.bodySmall,
                                color = accentColor,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                            )
                        }
                    }
                }

                Button(
                    onClick = {
                        val trimmed = newCommentText.trim()
                        val setupSnapshot = attachedSetup
                        if ((trimmed.isNotEmpty() || setupSnapshot != null) && !isSubmitting) {
                            performTacticalHaptic(haptic)
                            val tagsSnapshot = selectedTags.toList()
                            isSubmitting = true
                            feedbackNotice = null
                            coroutineScope.launch {
                                try {
                                    val result = onAddComment(trimmed, tagsSnapshot, setupSnapshot)
                                    if (result.shouldClearInput) {
                                        newCommentText = ""
                                        selectedTags = emptySet()
                                        attachedSetup = null
                                    }
                                    if (result.message.isNotBlank()) {
                                        feedbackNotice = result.message to result.isError
                                    }
                                } finally {
                                    isSubmitting = false
                                }
                            }
                        }
                    },
                    enabled = !isSubmitting && (newCommentText.isNotBlank() || attachedSetup != null),
                    shape = TacticalShapes.pill,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = BrandColors.primary,
                        contentColor = ZonePulseColors.background,
                        disabledContainerColor = ZonePulseColors.surface,
                        disabledContentColor = ZonePulseColors.muted,
                    ),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = stringResource(
                            if (isSubmitting) R.string.meta_comments_submitting_btn
                            else R.string.meta_comments_add_btn,
                        ),
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
        }
    }

    if (showSetupPicker) {
        SetupAttachmentPickerDialog(
            weaponName = weaponName,
            availableSetups = availableSetups,
            selectedSetup = attachedSetup,
            onSelect = { chosen ->
                attachedSetup = chosen
                showSetupPicker = false
            },
            onOpenBuilder = if (onOpenQuickSetupBuilder != null) {
                {
                    showSetupPicker = false
                    onOpenQuickSetupBuilder()
                }
            } else {
                null
            },
            onDismiss = { showSetupPicker = false },
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AttachedSetupMiniCard(
    setup: AttachedLoadoutSetup,
    isAdopted: Boolean,
    onAdopt: (() -> Unit)?,
) {
    Surface(
        shape = TacticalShapes.innerTile,
        color = ZonePulseColors.surface,
        border = BorderStroke(1.dp, BrandColors.primaryBorder),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(9.dp),
            verticalArrangement = Arrangement.spacedBy(7.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    imageVector = Icons.Rounded.Build,
                    contentDescription = null,
                    tint = BrandColors.primary,
                    modifier = Modifier.size(14.dp),
                )
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(1.dp),
                ) {
                    Text(
                        text = setup.name,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = ZonePulseColors.text,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = stringResource(R.string.meta_comments_setup_card_slots, setup.attachments.size),
                        style = TacticalType.kicker.copy(fontSize = 9.sp),
                        color = BrandColors.primary,
                    )
                }
                if (onAdopt != null) {
                    Surface(
                        onClick = { if (!isAdopted) onAdopt() },
                        shape = TacticalShapes.pill,
                        color = if (isAdopted) TacticalPalette.signalTint else BrandColors.primaryTint,
                        border = BorderStroke(
                            1.dp,
                            if (isAdopted) TacticalPalette.signalBorder else BrandColors.primaryBorder,
                        ),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                imageVector = if (isAdopted) Icons.Rounded.Check else Icons.Rounded.BookmarkAdd,
                                contentDescription = null,
                                tint = if (isAdopted) ZonePulseColors.signal else BrandColors.primary,
                                modifier = Modifier.size(13.dp),
                            )
                            Text(
                                text = stringResource(
                                    if (isAdopted) R.string.meta_comments_adopted_setup_btn
                                    else R.string.meta_comments_adopt_setup_btn,
                                ),
                                style = TacticalType.kicker.copy(fontSize = 9.5.sp),
                                color = if (isAdopted) ZonePulseColors.signal else BrandColors.primary,
                                maxLines = 1,
                                softWrap = false,
                            )
                        }
                    }
                }
            }

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(5.dp),
                verticalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                setup.attachments.entries.take(CommunityCommentCodec.MAX_SETUP_ATTACHMENTS).forEach { (slotId, attName) ->
                    Surface(
                        shape = TacticalShapes.pill,
                        color = ZonePulseColors.raised,
                        border = BorderStroke(1.dp, ZonePulseColors.border),
                    ) {
                        Text(
                            text = "${localizedSlotName(slotId)}: $attName",
                            style = TacticalType.telemetry.copy(fontSize = 10.sp),
                            color = ZonePulseColors.text,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SetupAttachmentPickerDialog(
    weaponName: String,
    availableSetups: List<AttachedLoadoutSetup>,
    selectedSetup: AttachedLoadoutSetup?,
    onSelect: (AttachedLoadoutSetup) -> Unit,
    onOpenBuilder: (() -> Unit)?,
    onDismiss: () -> Unit,
) {
    val haptic = LocalHapticFeedback.current
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = ZonePulseColors.surface,
        titleContentColor = ZonePulseColors.text,
        textContentColor = ZonePulseColors.text,
        title = {
            Text(
                text = stringResource(R.string.meta_comments_picker_title, weaponName),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = ZonePulseColors.text,
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 360.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (availableSetups.isEmpty()) {
                    Text(
                        text = stringResource(R.string.meta_comments_picker_empty, weaponName),
                        style = MaterialTheme.typography.bodySmall,
                        color = ZonePulseColors.muted,
                        lineHeight = 18.sp,
                    )
                } else {
                    availableSetups.forEach { setup ->
                        val isSelected = selectedSetup == setup
                        Surface(
                            onClick = {
                                performTacticalHaptic(haptic)
                                onSelect(setup)
                            },
                            shape = TacticalShapes.innerTile,
                            color = if (isSelected) BrandColors.primaryTint else ZonePulseColors.raised,
                            border = BorderStroke(
                                1.dp,
                                if (isSelected) BrandColors.primaryBorder else ZonePulseColors.borderStrong,
                            ),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(
                                modifier = Modifier.padding(10.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        text = setup.name,
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold,
                                        color = if (isSelected) BrandColors.primary else ZonePulseColors.text,
                                        modifier = Modifier.weight(1f),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        text = stringResource(
                                            R.string.meta_comments_setup_card_slots,
                                            setup.attachments.size,
                                        ),
                                        style = TacticalType.kicker.copy(fontSize = 9.sp),
                                        color = ZonePulseColors.amber,
                                    )
                                }
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    setup.attachments.entries.forEach { (slotId, attName) ->
                                        Surface(
                                            shape = TacticalShapes.pill,
                                            color = ZonePulseColors.surface,
                                            border = BorderStroke(1.dp, ZonePulseColors.border),
                                        ) {
                                            Text(
                                                text = "${localizedSlotName(slotId)}: $attName",
                                                style = TacticalType.telemetry.copy(fontSize = 9.5.sp),
                                                color = ZonePulseColors.muted,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            if (onOpenBuilder != null) {
                Button(
                    onClick = {
                        performTacticalHaptic(haptic)
                        onOpenBuilder()
                    },
                    shape = TacticalShapes.pill,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = BrandColors.primary,
                        contentColor = ZonePulseColors.background,
                    ),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = null,
                        modifier = Modifier.size(15.dp),
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = stringResource(R.string.meta_comments_picker_build_new),
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(
                    text = stringResource(R.string.account_cancel_btn),
                    color = ZonePulseColors.muted,
                )
            }
        },
    )
}
