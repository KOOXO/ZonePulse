package com.zonepulse.app.ui.arsenal

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ThumbDown
import androidx.compose.material.icons.rounded.ThumbUp
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zonepulse.app.R
import com.zonepulse.app.arsenal.CommunityPulse
import com.zonepulse.app.ui.components.StatusPill
import com.zonepulse.app.ui.components.performTacticalHaptic
import com.zonepulse.app.ui.theme.BrandColors
import com.zonepulse.app.ui.theme.TacticalPalette
import com.zonepulse.app.ui.theme.TacticalShapes
import com.zonepulse.app.ui.theme.TacticalType
import com.zonepulse.app.ui.theme.ZonePulseColors

@Composable
internal fun CommunityPulseBar(
    weaponId: String,
    weaponName: String,
    userVotes: Map<String, Int>,
    onSetVote: ((Int) -> Unit)?,
    modifier: Modifier = Modifier,
    compact: Boolean = false,
) {
    val haptic = LocalHapticFeedback.current
    val status = remember(weaponId, userVotes) {
        CommunityPulse.evaluate(weaponId = weaponId, userVotes = userVotes)
    }
    val summaryText = if (status.hasVotes && status.approvalPercent != null) {
        stringResource(R.string.community_pulse_summary, status.approvalPercent, status.totalVotes)
    } else {
        stringResource(R.string.community_pulse_empty)
    }
    val sentimentColor = when {
        !status.hasVotes || status.approvalPercent == null -> ZonePulseColors.muted
        status.approvalPercent >= 50 -> TacticalPalette.tacticalGreen
        else -> TacticalPalette.signalRed
    }

    if (compact) {
        Row(
            modifier = modifier,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            PulseVoteChip(
                isLike = true,
                selected = status.isLikedByUser,
                count = if (status.hasVotes) status.likes else null,
                contentDescription = stringResource(R.string.community_pulse_like_cd, weaponName),
                enabled = onSetVote != null,
                compact = true,
                onClick = {
                    performTacticalHaptic(haptic)
                    onSetVote?.invoke(CommunityPulse.nextVoteOnTap(status.userVote, CommunityPulse.VOTE_LIKE))
                },
            )
            PulseVoteChip(
                isLike = false,
                selected = status.isDislikedByUser,
                count = if (status.hasVotes) status.dislikes else null,
                contentDescription = stringResource(R.string.community_pulse_dislike_cd, weaponName),
                enabled = onSetVote != null,
                compact = true,
                onClick = {
                    performTacticalHaptic(haptic)
                    onSetVote?.invoke(CommunityPulse.nextVoteOnTap(status.userVote, CommunityPulse.VOTE_DISLIKE))
                },
            )
            if (status.hasVotes && status.approvalPercent != null) {
                Text(
                    text = "${status.approvalPercent}%",
                    style = TacticalType.telemetry.copy(fontSize = 10.5.sp, fontWeight = FontWeight.SemiBold),
                    color = sentimentColor,
                    maxLines = 1,
                    softWrap = false,
                )
            }
        }
        return
    }

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = TacticalShapes.innerTile,
        color = ZonePulseColors.raised,
        border = BorderStroke(1.dp, ZonePulseColors.borderStrong),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(R.string.community_pulse_kicker),
                    style = TacticalType.kicker.copy(fontSize = 10.sp),
                    color = BrandColors.primary,
                )
                StatusPill(
                    text = stringResource(R.string.community_pulse_disclaimer),
                    containerColor = ZonePulseColors.surface,
                    borderColor = ZonePulseColors.border,
                    contentColor = ZonePulseColors.muted,
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = summaryText,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = sentimentColor,
                    modifier = Modifier.weight(1f),
                )

                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    PulseVoteChip(
                        isLike = true,
                        selected = status.isLikedByUser,
                        count = status.likes,
                        contentDescription = stringResource(R.string.community_pulse_like_cd, weaponName),
                        enabled = onSetVote != null,
                        compact = false,
                        onClick = {
                            performTacticalHaptic(haptic)
                            onSetVote?.invoke(CommunityPulse.nextVoteOnTap(status.userVote, CommunityPulse.VOTE_LIKE))
                        },
                    )
                    PulseVoteChip(
                        isLike = false,
                        selected = status.isDislikedByUser,
                        count = status.dislikes,
                        contentDescription = stringResource(R.string.community_pulse_dislike_cd, weaponName),
                        enabled = onSetVote != null,
                        compact = false,
                        onClick = {
                            performTacticalHaptic(haptic)
                            onSetVote?.invoke(CommunityPulse.nextVoteOnTap(status.userVote, CommunityPulse.VOTE_DISLIKE))
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun PulseVoteChip(
    isLike: Boolean,
    selected: Boolean,
    count: Int?,
    contentDescription: String,
    enabled: Boolean,
    compact: Boolean,
    onClick: () -> Unit,
) {
    val activeColor = if (isLike) TacticalPalette.tacticalGreen else TacticalPalette.signalRed
    val activeTint = if (isLike) TacticalPalette.signalTint else TacticalPalette.dangerTint
    val activeBorder = if (isLike) TacticalPalette.signalBorder else TacticalPalette.dangerBorder

    Surface(
        onClick = onClick,
        enabled = enabled,
        shape = TacticalShapes.pill,
        color = if (selected) activeTint else ZonePulseColors.surface,
        border = BorderStroke(1.dp, if (selected) activeBorder else ZonePulseColors.borderStrong),
    ) {
        Row(
            modifier = Modifier.padding(
                horizontal = if (compact) 6.dp else 10.dp,
                vertical = if (compact) 4.dp else 6.dp,
            ),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = if (isLike) Icons.Rounded.ThumbUp else Icons.Rounded.ThumbDown,
                contentDescription = contentDescription,
                tint = if (selected) activeColor else ZonePulseColors.muted,
                modifier = Modifier.size(if (compact) 13.dp else 15.dp),
            )
            if (count != null) {
                Text(
                    text = count.toString(),
                    style = TacticalType.telemetry.copy(
                        fontSize = if (compact) 10.sp else 11.sp,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                    ),
                    color = if (selected) activeColor else ZonePulseColors.muted,
                )
            }
        }
    }
}
