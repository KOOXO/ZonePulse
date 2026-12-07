package com.zonepulse.app.ui.dashboard

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CenterFocusStrong
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Map
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalLocale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zonepulse.app.R
import com.zonepulse.app.data.GameCatalog
import com.zonepulse.app.data.GameMap
import com.zonepulse.app.data.knowledge.PoiRecord
import com.zonepulse.app.data.prefs.HistoricalScanSnapshot
import com.zonepulse.app.scanner.HistoricalScanReevaluator
import com.zonepulse.app.ui.components.DataOriginBadge
import com.zonepulse.app.ui.components.StatusPill
import com.zonepulse.app.ui.components.TacticalCard
import com.zonepulse.app.ui.components.TacticalCardHeader
import com.zonepulse.app.ui.state.CompanionUiState
import com.zonepulse.app.ui.state.GameContextState
import com.zonepulse.app.ui.state.PatchOption
import com.zonepulse.app.ui.state.ScannerCameraStatus
import com.zonepulse.app.ui.theme.BrandColors
import com.zonepulse.app.ui.theme.TacticalShapes
import com.zonepulse.app.ui.theme.TacticalSpacing
import com.zonepulse.app.ui.theme.TacticalType
import com.zonepulse.app.ui.theme.TrustSemanticColors
import com.zonepulse.app.ui.theme.ZonePulseColors
import com.zonepulse.app.ui.theme.ZonePulseTheme
import java.text.SimpleDateFormat
import java.util.Date

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DashboardScreen(
    state: CompanionUiState,
    onOpenContextPicker: () -> Unit,
    onOpenScanner: () -> Unit,
    onOpenMap: () -> Unit,
    onOpenMeta: () -> Unit,
    onOpenIntel: () -> Unit,
    onOpenSavedScans: () -> Unit = onOpenIntel,
    onOpenScanDetail: (HistoricalScanSnapshot) -> Unit = { onOpenSavedScans() },
    onOpenPoiInIntel: (PoiRecord) -> Unit = { onOpenIntel() },
    onQuickSwitchMap: (GameMap) -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val activeMap = state.activeMap
    val gameContext = state.gameContext
    val liveData = rememberDashboardLiveData(state)
    val locale = LocalLocale.current.platformLocale
    val scanDateFormat = remember(locale) { SimpleDateFormat("MM-dd HH:mm", locale) }

    val platformShort = stringResource(state.platform.shortLabelRes)
    val cameraLabel = when (state.scannerCameraStatus) {
        ScannerCameraStatus.Idle -> stringResource(R.string.scanner_pill_idle)
        ScannerCameraStatus.Running -> stringResource(R.string.scanner_pill_running)
        ScannerCameraStatus.PausedOffTab -> stringResource(R.string.scanner_pill_paused)
        ScannerCameraStatus.PermissionDenied -> stringResource(R.string.scanner_pill_denied)
        ScannerCameraStatus.CameraUnavailable -> stringResource(R.string.scanner_pill_unavailable)
    }

    val scanMismatchCount = remember(state.scanHistory, gameContext.catalogPatchId) {
        state.scanHistory.count { snap ->
            HistoricalScanReevaluator.computeScanPatchMismatch(
                patchIdAtScan = snap.patchIdAtScan,
                currentPatchId = gameContext.catalogPatchId,
            )
        }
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
                    text = stringResource(R.string.dashboard_kicker),
                    style = TacticalType.kicker,
                    color = BrandColors.primary,
                )
                Text(
                    text = stringResource(R.string.dashboard_title),
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    color = ZonePulseColors.text,
                )
                Text(
                    text = stringResource(R.string.dashboard_subtitle),
                    style = MaterialTheme.typography.bodySmall,
                    color = ZonePulseColors.muted,
                )
            }
        }

        // 1. Primary 1-tap Scanner CTA (Signal Cyan Brand Accent)
        item {
            TacticalCard(
                borderColor = BrandColors.primaryBorder,
                bracketColor = BrandColors.primary.copy(alpha = 0.85f),
            ) {
                TacticalCardHeader(
                    title = stringResource(R.string.dashboard_scanner_cta_kicker),
                    titleColor = BrandColors.primary,
                ) {
                    StatusPill(
                        text = stringResource(R.string.dashboard_scanner_status_label, cameraLabel),
                        containerColor = ZonePulseColors.raised,
                        borderColor = BrandColors.primaryBorder,
                        contentColor = BrandColors.primary,
                        icon = Icons.Rounded.CenterFocusStrong,
                    )
                }

                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = stringResource(R.string.dashboard_scanner_cta_title),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = ZonePulseColors.text,
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = stringResource(R.string.dashboard_scanner_cta_desc),
                    style = MaterialTheme.typography.bodySmall,
                    color = ZonePulseColors.muted,
                    lineHeight = 18.sp,
                )
                Spacer(modifier = Modifier.height(12.dp))
                Button(
                    onClick = onOpenScanner,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(46.dp),
                    shape = TacticalShapes.innerTile,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = BrandColors.primary,
                        contentColor = ZonePulseColors.background,
                    ),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.CenterFocusStrong,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = stringResource(R.string.dashboard_scanner_cta_btn),
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
        }

        // 2. Shared Game Context Card (Mode + Map + Patch)
        item {
            TacticalCard(
                borderColor = ZonePulseColors.borderStrong,
            ) {
                TacticalCardHeader(
                    title = stringResource(R.string.dashboard_context_kicker),
                    titleColor = BrandColors.secondary,
                ) {
                    StatusPill(
                        text = platformShort,
                        containerColor = ZonePulseColors.raised,
                        borderColor = ZonePulseColors.borderStrong,
                        contentColor = ZonePulseColors.text,
                    )
                }

                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "${activeMap.name} · ${state.selectedMode.label}",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = ZonePulseColors.text,
                )
                Spacer(modifier = Modifier.height(6.dp))

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    val patchText = gameContext.effectivePatchLabel?.let {
                        stringResource(R.string.context_patch_label, it)
                    } ?: stringResource(R.string.context_patch_unknown)
                    StatusPill(
                        text = patchText,
                        containerColor = if (gameContext.isPatchKnown) BrandColors.primaryTint else TrustSemanticColors.staleTint,
                        borderColor = if (gameContext.isPatchKnown) BrandColors.primaryBorder else TrustSemanticColors.staleBorder,
                        contentColor = if (gameContext.isPatchKnown) BrandColors.primary else TrustSemanticColors.staleOrange,
                    )
                    if (gameContext.hasManualPatchOverride) {
                        StatusPill(
                            text = stringResource(R.string.trust_freshness_stale_patch),
                            containerColor = TrustSemanticColors.staleTint,
                            borderColor = TrustSemanticColors.staleBorder,
                            contentColor = TrustSemanticColors.staleOrange,
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))
                FilledTonalButton(
                    onClick = onOpenContextPicker,
                    modifier = Modifier.fillMaxWidth(),
                    shape = TacticalShapes.innerTile,
                    border = BorderStroke(1.dp, BrandColors.secondaryBorder),
                    colors = ButtonDefaults.filledTonalButtonColors(
                        containerColor = BrandColors.secondaryTint,
                        contentColor = BrandColors.secondary,
                    ),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.SwapHoriz,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = stringResource(R.string.dashboard_context_switch),
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
        }

        // 3. Live Knowledge & User Data Telemetry Strip (100% real Room + DataStore counts)
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = stringResource(R.string.dashboard_telemetry_kicker),
                    style = TacticalType.kicker,
                    color = ZonePulseColors.muted,
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    DashboardMetricTile(
                        title = stringResource(R.string.dashboard_metric_map_pois),
                        value = liveData.activeMapPois.size.toString(),
                        subtitle = if (liveData.userPinActivePoiCount > 0) {
                            stringResource(R.string.dashboard_metric_sub_local, liveData.userPinActivePoiCount)
                        } else {
                            stringResource(R.string.dashboard_metric_sub_verified, liveData.officialActivePoiCount)
                        },
                        accentColor = BrandColors.primary,
                        onClick = onOpenIntel,
                        modifier = Modifier.weight(1f),
                    )
                    DashboardMetricTile(
                        title = stringResource(R.string.dashboard_metric_bunkers),
                        value = liveData.activeMapBunkers.size.toString(),
                        subtitle = stringResource(R.string.dashboard_metric_sub_local, liveData.userPinBunkerCount),
                        accentColor = BrandColors.secondary,
                        onClick = onOpenIntel,
                        modifier = Modifier.weight(1f),
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    DashboardMetricTile(
                        title = stringResource(R.string.dashboard_metric_saved_scans),
                        value = state.scanHistory.size.toString(),
                        subtitle = if (scanMismatchCount > 0) {
                            stringResource(R.string.dashboard_metric_sub_scans_mismatch, scanMismatchCount)
                        } else {
                            stringResource(R.string.dashboard_metric_sub_scans_ok)
                        },
                        accentColor = if (scanMismatchCount > 0) {
                            TrustSemanticColors.staleOrange
                        } else {
                            TrustSemanticColors.verifiedGreen
                        },
                        onClick = onOpenSavedScans,
                        modifier = Modifier.weight(1f),
                    )
                    DashboardMetricTile(
                        title = stringResource(R.string.dashboard_metric_favorites),
                        value = (state.favorites.favoritePoiIds.size + state.favorites.favoriteBuildIds.size).toString(),
                        subtitle = stringResource(
                            R.string.dashboard_metric_sub_favs,
                            state.favorites.favoritePoiIds.size,
                            state.favorites.favoriteBuildIds.size,
                        ),
                        accentColor = TrustSemanticColors.observationGold,
                        onClick = onOpenIntel,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }

        // 4. Recent Saved Scanner Hits
        item {
            TacticalCard(
                borderColor = ZonePulseColors.borderStrong,
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = stringResource(R.string.dashboard_recent_scans_kicker),
                        style = TacticalType.kicker,
                        color = BrandColors.primary,
                    )
                    if (state.scanHistory.isNotEmpty()) {
                        TextButton(onClick = onOpenSavedScans) {
                            Text(stringResource(R.string.dashboard_view_all), color = BrandColors.primary)
                        }
                    }
                }

                if (state.scanHistory.isEmpty()) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = stringResource(R.string.dashboard_recent_scans_empty),
                        style = MaterialTheme.typography.bodySmall,
                        color = ZonePulseColors.muted,
                        lineHeight = 18.sp,
                    )
                } else {
                    Spacer(modifier = Modifier.height(6.dp))
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        state.scanHistory.take(3).forEach { scan ->
                            val mismatch = HistoricalScanReevaluator.computeScanPatchMismatch(
                                patchIdAtScan = scan.patchIdAtScan,
                                currentPatchId = gameContext.catalogPatchId,
                            )
                            Surface(
                                onClick = { onOpenScanDetail(scan) },
                                shape = TacticalShapes.innerTile,
                                color = ZonePulseColors.raised,
                                border = BorderStroke(
                                    1.dp,
                                    if (mismatch) TrustSemanticColors.staleBorder else ZonePulseColors.border,
                                ),
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(10.dp),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Icon(
                                        imageVector = if (mismatch) Icons.Rounded.WarningAmber else Icons.Rounded.History,
                                        contentDescription = null,
                                        tint = if (mismatch) TrustSemanticColors.staleOrange else BrandColors.primary,
                                        modifier = Modifier.size(18.dp),
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = scan.titleAtScan.ifBlank { scan.normalizedText.ifBlank { scan.rawText } },
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.SemiBold,
                                            color = ZonePulseColors.text,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        Text(
                                            text = "${scan.trustStatusAtScan} · ${scan.mapId} · ${scanDateFormat.format(Date(scan.scannedAtEpochMs))}",
                                            style = TacticalType.telemetry.copy(fontSize = 10.5.sp),
                                            color = if (mismatch) TrustSemanticColors.staleOrange else ZonePulseColors.muted,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                    Icon(
                                        imageVector = Icons.Rounded.ChevronRight,
                                        contentDescription = null,
                                        tint = ZonePulseColors.muted,
                                        modifier = Modifier.size(16.dp),
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // 5. Favorite POIs & Builds
        item {
            TacticalCard(
                borderColor = ZonePulseColors.border,
            ) {
                TacticalCardHeader(
                    title = stringResource(R.string.dashboard_favorites_kicker),
                    titleColor = TrustSemanticColors.observationGold,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Star,
                        contentDescription = null,
                        tint = TrustSemanticColors.observationGold,
                        modifier = Modifier.size(16.dp),
                    )
                }
                Spacer(modifier = Modifier.height(6.dp))

                if (liveData.favoritePois.isEmpty() && liveData.favoriteBuilds.isEmpty()) {
                    Text(
                        text = stringResource(R.string.dashboard_favorites_empty),
                        style = MaterialTheme.typography.bodySmall,
                        color = ZonePulseColors.muted,
                        lineHeight = 18.sp,
                    )
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        liveData.favoritePois.take(4).forEach { poi ->
                            val mapName = GameCatalog.maps.firstOrNull { it.id == poi.mapId }?.name ?: poi.mapId
                            Surface(
                                onClick = { onOpenPoiInIntel(poi) },
                                shape = TacticalShapes.innerTile,
                                color = ZonePulseColors.raised,
                                border = BorderStroke(1.dp, ZonePulseColors.border),
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 10.dp, vertical = 8.dp),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = poi.name,
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.SemiBold,
                                            color = ZonePulseColors.text,
                                        )
                                        Text(
                                            text = "$mapName · ${poi.sector.ifBlank { poi.category.name }}",
                                            style = TacticalType.telemetry.copy(fontSize = 10.5.sp),
                                            color = ZonePulseColors.muted,
                                        )
                                    }
                                    DataOriginBadge(origin = poi.dataOrigin)
                                }
                            }
                        }
                        liveData.favoriteBuilds.take(3).forEach { build ->
                            Surface(
                                onClick = onOpenMeta,
                                shape = TacticalShapes.innerTile,
                                color = ZonePulseColors.raised,
                                border = BorderStroke(1.dp, ZonePulseColors.border),
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 10.dp, vertical = 8.dp),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = build.label,
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.SemiBold,
                                            color = ZonePulseColors.text,
                                        )
                                        Text(
                                            text = "${build.weaponId} · ${build.roleId}",
                                            style = TacticalType.telemetry.copy(fontSize = 10.5.sp),
                                            color = ZonePulseColors.muted,
                                        )
                                    }
                                    StatusPill(
                                        text = build.evidenceType,
                                        containerColor = BrandColors.secondaryTint,
                                        borderColor = BrandColors.secondaryBorder,
                                        contentColor = BrandColors.secondary,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // 6. Recent Maps & Weapons (shown when persisted recents exist)
        if (liveData.recentMaps.isNotEmpty() || liveData.recentWeapons.isNotEmpty()) {
            item {
                TacticalCard(borderColor = ZonePulseColors.border) {
                    Text(
                        text = stringResource(R.string.dashboard_recent_activity_kicker),
                        style = TacticalType.kicker,
                        color = ZonePulseColors.muted,
                    )
                    if (liveData.recentMaps.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = stringResource(R.string.dashboard_recent_maps_label),
                            style = TacticalType.telemetry.copy(fontSize = 10.sp),
                            color = ZonePulseColors.dim,
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            liveData.recentMaps.take(4).forEach { map ->
                                Surface(
                                    onClick = { onQuickSwitchMap(map) },
                                    shape = TacticalShapes.pill,
                                    color = if (map.id == activeMap.id) BrandColors.primaryTint else ZonePulseColors.raised,
                                    border = BorderStroke(
                                        1.dp,
                                        if (map.id == activeMap.id) BrandColors.primaryBorder else ZonePulseColors.borderStrong,
                                    ),
                                ) {
                                    Text(
                                        text = "${map.name} · ${map.mode.label}",
                                        style = TacticalType.telemetry.copy(fontSize = 11.sp),
                                        color = if (map.id == activeMap.id) BrandColors.primary else ZonePulseColors.text,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                    )
                                }
                            }
                        }
                    }
                    if (liveData.recentWeapons.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = stringResource(R.string.dashboard_recent_weapons_label),
                            style = TacticalType.telemetry.copy(fontSize = 10.sp),
                            color = ZonePulseColors.dim,
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            liveData.recentWeapons.take(4).forEach { weapon ->
                                Surface(
                                    onClick = onOpenMeta,
                                    shape = TacticalShapes.pill,
                                    color = ZonePulseColors.raised,
                                    border = BorderStroke(1.dp, ZonePulseColors.borderStrong),
                                ) {
                                    Text(
                                        text = "${weapon.name} (${weapon.weaponClass})",
                                        style = TacticalType.telemetry.copy(fontSize = 11.sp),
                                        color = ZonePulseColors.text,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // 7. Quick shortcuts to the other 3 fixed main areas (Map, Meta, Intel)
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = stringResource(R.string.dashboard_areas_kicker),
                    style = TacticalType.kicker,
                    color = ZonePulseColors.muted,
                )

                DashboardAreaShortcutTile(
                    icon = Icons.Rounded.Map,
                    accentColor = BrandColors.primary,
                    title = stringResource(R.string.dashboard_tile_map_title),
                    subtitle = stringResource(R.string.dashboard_tile_map_desc, activeMap.name),
                    onClick = onOpenMap,
                )

                DashboardAreaShortcutTile(
                    icon = Icons.Rounded.Tune,
                    accentColor = BrandColors.secondary,
                    title = stringResource(R.string.dashboard_tile_meta_title),
                    subtitle = stringResource(R.string.dashboard_tile_meta_desc, state.selectedMode.label),
                    onClick = onOpenMeta,
                )

                DashboardAreaShortcutTile(
                    icon = Icons.Rounded.Security,
                    accentColor = TrustSemanticColors.communityPurple,
                    title = stringResource(R.string.dashboard_tile_intel_title),
                    subtitle = stringResource(R.string.dashboard_tile_intel_desc),
                    onClick = onOpenIntel,
                )
            }
        }
    }
}

@Composable
private fun DashboardMetricTile(
    title: String,
    value: String,
    subtitle: String,
    accentColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        onClick = onClick,
        modifier = modifier,
        shape = TacticalShapes.innerTile,
        color = ZonePulseColors.surface,
        border = BorderStroke(1.dp, accentColor.copy(alpha = 0.4f)),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = title.uppercase(),
                style = TacticalType.kicker.copy(fontSize = 9.5.sp),
                color = ZonePulseColors.muted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = value,
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                color = accentColor,
            )
            Text(
                text = subtitle,
                style = TacticalType.telemetry.copy(fontSize = 10.5.sp),
                color = ZonePulseColors.muted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun DashboardAreaShortcutTile(
    icon: ImageVector,
    accentColor: Color,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
) {
    Surface(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        shape = TacticalShapes.innerTile,
        color = ZonePulseColors.surface,
        border = BorderStroke(1.dp, ZonePulseColors.border),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .background(accentColor.copy(alpha = 0.14f), TacticalShapes.innerTile),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = accentColor,
                    modifier = Modifier.size(19.dp),
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = ZonePulseColors.text,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = ZonePulseColors.muted,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Icon(
                imageVector = Icons.Rounded.ChevronRight,
                contentDescription = null,
                tint = accentColor,
                modifier = Modifier.size(18.dp),
            )
        }
    }
}

@Preview(showBackground = true, backgroundColor = 0xFF090A0D)
@Composable
private fun DashboardScreenPreview() {
    ZonePulseTheme {
        DashboardScreen(
            state = CompanionUiState(
                gameContext = GameContextState(
                    catalogPatchId = "season-1-reloaded",
                    catalogPatchLabel = "Season 1 Reloaded",
                    availablePatches = listOf(
                        PatchOption("season-1-reloaded", "Season 1 Reloaded", isCatalogCurrent = true),
                    ),
                ),
            ),
            onOpenContextPicker = {},
            onOpenScanner = {},
            onOpenMap = {},
            onOpenMeta = {},
            onOpenIntel = {},
        )
    }
}
