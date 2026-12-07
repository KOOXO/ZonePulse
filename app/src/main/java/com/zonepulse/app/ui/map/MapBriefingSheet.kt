package com.zonepulse.app.ui.map

import android.content.Context
import android.content.Intent
import androidx.core.net.toUri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.CenterFocusStrong
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zonepulse.app.R
import com.zonepulse.app.ui.components.StatusPill
import com.zonepulse.app.ui.theme.BrandColors
import com.zonepulse.app.ui.theme.TacticalShapes
import com.zonepulse.app.ui.theme.TacticalType
import com.zonepulse.app.ui.theme.TrustSemanticColors
import com.zonepulse.app.ui.theme.ZonePulseColors

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun MapBriefingSheet(
    activeMap: MapRotationItem,
    onFocusInScanner: () -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val checkedLabel = activeMap.checkedAt.takeIf { it.isNotBlank() }
        ?: stringResource(R.string.map_ext_date_unknown)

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
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.Top,
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(
                        text = stringResource(R.string.map_briefing_kicker),
                        style = TacticalType.kicker,
                        color = BrandColors.secondary,
                    )
                    Text(
                        text = "${activeMap.name} · ${activeMap.mode.label}",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = ZonePulseColors.text,
                    )
                    Text(
                        text = localizedMapDescription(activeMap.id, activeMap.detail),
                        style = MaterialTheme.typography.bodySmall,
                        color = ZonePulseColors.muted,
                    )
                }
                StatusPill(
                    text = stringResource(R.string.map_pill_confirmed),
                    containerColor = TrustSemanticColors.verifiedTint,
                    borderColor = TrustSemanticColors.verifiedBorder,
                    contentColor = TrustSemanticColors.verifiedGreen,
                    icon = Icons.Rounded.Verified,
                )
            }

            Surface(
                shape = TacticalShapes.innerTile,
                color = ZonePulseColors.raised,
                border = BorderStroke(1.dp, BrandColors.secondaryBorder),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = stringResource(R.string.map_briefing_mode_rules_title),
                        style = TacticalType.kicker,
                        color = BrandColors.secondary,
                    )
                    Text(
                        text = stringResource(verifiedModeBriefingDescRes(activeMap.mode)),
                        style = MaterialTheme.typography.bodyMedium,
                        color = ZonePulseColors.text.copy(alpha = 0.92f),
                        lineHeight = 20.sp,
                    )
                }
            }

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
                            text = stringResource(R.string.map_briefing_gaps_title),
                            style = TacticalType.kicker,
                            color = ZonePulseColors.gold,
                        )
                        StatusPill(
                            text = stringResource(R.string.map_pack_unavailable_pill),
                            containerColor = ZonePulseColors.surface,
                            borderColor = ZonePulseColors.borderStrong,
                            contentColor = ZonePulseColors.gold,
                            icon = Icons.Rounded.Layers,
                        )
                    }
                    Text(
                        text = stringResource(R.string.map_briefing_gaps_body),
                        style = MaterialTheme.typography.bodySmall,
                        color = ZonePulseColors.muted,
                        lineHeight = 18.sp,
                    )
                }
            }

            HorizontalDivider(color = ZonePulseColors.border)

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
                        text = stringResource(R.string.map_briefing_source_title),
                        style = TacticalType.kicker,
                        color = ZonePulseColors.muted,
                    )
                    Text(
                        text = activeMap.sourcePublisher,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = ZonePulseColors.text,
                    )
                    Text(
                        text = stringResource(R.string.source_checked_at, checkedLabel),
                        style = TacticalType.telemetry,
                        color = ZonePulseColors.dim,
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                if (activeMap.sourceUrl.isNotBlank()) {
                    OutlinedButton(
                        onClick = { openMapExternalUrl(context, activeMap.sourceUrl) },
                        modifier = Modifier.weight(1f),
                        shape = TacticalShapes.innerTile,
                        border = BorderStroke(1.dp, ZonePulseColors.borderStrong),
                        colors = ButtonDefaults.outlinedButtonColors(
                            contentColor = ZonePulseColors.text,
                        ),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(modifier = Modifier.size(6.dp))
                        Text(
                            text = stringResource(R.string.map_briefing_open_source),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                FilledTonalButton(
                    onClick = {
                        onDismiss()
                        onFocusInScanner()
                    },
                    modifier = Modifier.weight(1f),
                    shape = TacticalShapes.innerTile,
                    colors = ButtonDefaults.filledTonalButtonColors(
                        containerColor = BrandColors.primaryTint,
                        contentColor = BrandColors.primary,
                    ),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.CenterFocusStrong,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(modifier = Modifier.size(6.dp))
                    Text(
                        text = stringResource(R.string.map_btn_focus_scanner),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

internal fun openMapExternalUrl(context: Context, url: String) {
    if (url.isBlank()) return
    runCatching {
        val intent = Intent(Intent.ACTION_VIEW, url.toUri()).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    }
}
