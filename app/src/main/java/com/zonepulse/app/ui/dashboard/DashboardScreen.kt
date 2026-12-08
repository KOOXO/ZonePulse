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
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.TrendingDown
import androidx.compose.material.icons.automirrored.rounded.TrendingUp
import androidx.compose.material.icons.rounded.CenterFocusStrong
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Map
import androidx.compose.material.icons.rounded.Schedule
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLocale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zonepulse.app.R
import com.zonepulse.app.arsenal.WeaponPatchAlert
import com.zonepulse.app.arsenal.WeaponPatchAlertType
import com.zonepulse.app.data.GameCatalog
import com.zonepulse.app.data.GameMap
import com.zonepulse.app.data.knowledge.PoiRecord
import com.zonepulse.app.data.prefs.HistoricalScanSnapshot
import com.zonepulse.app.data.prefs.SavedWeaponBlueprint
import com.zonepulse.app.events.EventCountdownCalculator
import com.zonepulse.app.events.EventCountdownStatus
import com.zonepulse.app.events.EventDataSource
import com.zonepulse.app.events.TrackedSeasonEvent
import com.zonepulse.app.scanner.HistoricalScanReevaluator
import com.zonepulse.app.ui.components.DataOriginBadge
import com.zonepulse.app.ui.components.StatusPill
import com.zonepulse.app.ui.components.TacticalCard
import com.zonepulse.app.ui.components.TacticalCardHeader
import com.zonepulse.app.ui.components.TacticalRetryBanner
import com.zonepulse.app.ui.components.TacticalShimmerBox
import com.zonepulse.app.ui.components.performTacticalHaptic
import com.zonepulse.app.ui.intel.EventTrackerSheet
import com.zonepulse.app.ui.intel.countdownStatusAccent
import com.zonepulse.app.ui.intel.countdownStatusBorder
import com.zonepulse.app.ui.intel.countdownStatusTint
import com.zonepulse.app.ui.intel.rememberTickerEpochMs
import com.zonepulse.app.ui.state.CompanionUiState
import com.zonepulse.app.ui.state.GameContextState
import com.zonepulse.app.ui.state.PatchOption
import com.zonepulse.app.ui.state.ScannerCameraStatus
import com.zonepulse.app.ui.theme.BrandColors
import com.zonepulse.app.ui.theme.TacticalPalette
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
    onOpenWeaponInArsenal: (String) -> Unit = { onOpenMeta() },
    onOpenFavoriteBuild: (weaponId: String, modeId: String) -> Unit = { weaponId, _ ->
        onOpenWeaponInArsenal(weaponId)
    },
    onToggleEventRewardClaimed: (String) -> Unit = {},
    onSaveBlueprint: (SavedWeaponBlueprint) -> Unit = {},
    onRetryCatalogSeed: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val activeMap = state.activeMap
    val gameContext = state.gameContext
    val liveData = rememberDashboardLiveData(state)
    val defaultRetryCatalogSeed = rememberDashboardRetryCatalogSeed()
    val effectiveRetryCatalogSeed = onRetryCatalogSeed ?: defaultRetryCatalogSeed
    val locale = LocalLocale.current.platformLocale
    val scanDateFormat = remember(locale) { SimpleDateFormat("MM-dd HH:mm", locale) }
    val nowEpochMs = rememberTickerEpochMs()
    var showEventTrackerSheet by rememberSaveable { mutableStateOf(false) }

    val urgentEvent = remember(liveData.trackedEvents, nowEpochMs) {
        EventCountdownCalculator.selectMostUrgentEvent(liveData.trackedEvents, nowEpochMs)
    }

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

        // 0. Watched Weapon Patch-Day Alerts (NERF / BUFF)
        if (liveData.watchedWeaponAlerts.isNotEmpty()) {
            items(
                items = liveData.watchedWeaponAlerts,
                key = { alert -> "watch_alert_${alert.weaponId}" },
            ) { alert ->
                WatchedWeaponPatchAlertCard(
                    alert = alert,
                    onOpenWeaponInArsenal = onOpenWeaponInArsenal,
                )
            }
        }

        // 0b. Urgent Battle Pass / Limited-Time Event Tracker Widget
        if (urgentEvent != null) {
            item {
                DashboardEventTrackerCard(
                    event = urgentEvent,
                    nowEpochMs = nowEpochMs,
                    claimedRewardIds = state.claimedEventRewardIds,
                    onClick = { showEventTrackerSheet = true },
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

        // 1b. Compact Global Meta Top-3 Card (immediately visible on first start without login/personal data)
        item(key = "dashboard_global_meta_card") {
            DashboardGlobalMetaCard(
                preview = liveData.globalMetaPreview,
                onOpenWeaponInArsenal = onOpenWeaponInArsenal,
                onOpenMeta = onOpenMeta,
                onRetryCatalogSeed = effectiveRetryCatalogSeed,
            )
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
                        onClick = {
                            if (state.favorites.favoriteBuildIds.isNotEmpty() &&
                                state.favorites.favoritePoiIds.isEmpty()
                            ) {
                                onOpenMeta()
                            } else {
                                onOpenIntel()
                            }
                        },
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
                            val weaponName = liveData.weaponsById[build.weaponId]?.name ?: build.weaponId
                            Surface(
                                onClick = { onOpenFavoriteBuild(build.weaponId, build.modeId) },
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
                                            text = "$weaponName · ${build.roleId} · ${build.modeId}",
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
                                    onClick = { onOpenWeaponInArsenal(weapon.id) },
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

    if (showEventTrackerSheet) {
        EventTrackerSheet(
            events = liveData.trackedEvents,
            claimedRewardIds = state.claimedEventRewardIds,
            savedBlueprints = state.savedBlueprints,
            onToggleRewardClaimed = onToggleEventRewardClaimed,
            onTransferBlueprintToVault = onSaveBlueprint,
            onDismiss = { showEventTrackerSheet = false },
        )
    }
}

@Composable
private fun DashboardEventTrackerCard(
    event: TrackedSeasonEvent,
    nowEpochMs: Long,
    claimedRewardIds: Set<String>,
    onClick: () -> Unit,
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

    val accentColor = countdownStatusAccent(countdown.status)
    val borderColor = countdownStatusBorder(countdown.status)
    val tintColor = countdownStatusTint(countdown.status)

    TacticalCard(
        borderColor = borderColor,
        bracketColor = accentColor,
        backgroundColor = if (countdown.status == EventCountdownStatus.ENDING_SOON) {
            tintColor.copy(alpha = 0.25f)
        } else {
            ZonePulseColors.surface
        },
        onClick = {
            performTacticalHaptic(haptic)
            onClick()
        },
    ) {
        TacticalCardHeader(
            title = stringResource(
                R.string.dashboard_event_tracker_kicker,
                countdown.compactLabel(isGerman),
            ),
            titleColor = accentColor,
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (event.dataSource == EventDataSource.OFFLINE_SEED) {
                    StatusPill(
                        text = stringResource(R.string.dashboard_event_seed_badge),
                        containerColor = ZonePulseColors.raised,
                        borderColor = ZonePulseColors.borderStrong,
                        contentColor = ZonePulseColors.muted,
                    )
                }
                StatusPill(
                    text = stringResource(
                        if (countdown.status == EventCountdownStatus.ENDING_SOON) {
                            R.string.dashboard_event_ending_soon_pill
                        } else {
                            R.string.dashboard_event_active_pill
                        },
                    ),
                    containerColor = tintColor,
                    borderColor = borderColor,
                    contentColor = accentColor,
                    icon = Icons.Rounded.Schedule,
                )
            }
        }

        Spacer(modifier = Modifier.height(6.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = event.title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = ZonePulseColors.text,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = stringResource(
                        R.string.dashboard_event_progress,
                        progress.completedCount,
                        progress.totalCount,
                    ),
                    style = TacticalType.telemetry.copy(fontSize = 11.sp),
                    color = ZonePulseColors.muted,
                )
            }
            Icon(
                imageVector = Icons.Rounded.ChevronRight,
                contentDescription = stringResource(R.string.dashboard_event_open_cta),
                tint = accentColor,
                modifier = Modifier.size(20.dp),
            )
        }

        Spacer(modifier = Modifier.height(8.dp))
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
                    .height(6.dp)
                    .background(accentColor),
            )
        }
    }
}

@Composable
private fun WatchedWeaponPatchAlertCard(
    alert: WeaponPatchAlert,
    onOpenWeaponInArsenal: (String) -> Unit,
) {
    val haptic = LocalHapticFeedback.current
    val isNerf = alert.alertType == WeaponPatchAlertType.NERF
    val accentColor = if (isNerf) TacticalPalette.signalRed else TacticalPalette.tacticalGreen
    val borderColor = if (isNerf) TacticalPalette.dangerBorder else TacticalPalette.signalBorder
    val tintColor = if (isNerf) TacticalPalette.dangerTint else TacticalPalette.signalTint
    val kickerRes = if (isNerf) {
        R.string.dashboard_patch_alert_nerf_kicker
    } else {
        R.string.dashboard_patch_alert_buff_kicker
    }

    TacticalCard(
        borderColor = borderColor,
        bracketColor = accentColor,
        backgroundColor = tintColor.copy(alpha = 0.28f),
    ) {
        TacticalCardHeader(
            title = stringResource(kickerRes),
            titleColor = accentColor,
        ) {
            StatusPill(
                text = alert.patchLabel.ifBlank { stringResource(R.string.dashboard_patch_alert_watched_badge) },
                containerColor = ZonePulseColors.raised,
                borderColor = borderColor,
                contentColor = accentColor,
                icon = if (isNerf) {
                    Icons.AutoMirrored.Rounded.TrendingDown
                } else {
                    Icons.AutoMirrored.Rounded.TrendingUp
                },
            )
        }

        Spacer(modifier = Modifier.height(6.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "${alert.weaponName} · ${alert.weaponClass}",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = ZonePulseColors.text,
                modifier = Modifier.weight(1f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (alert.currentScore != null) {
                StatusPill(
                    text = "SCORE ${alert.currentScore}",
                    containerColor = ZonePulseColors.surface,
                    borderColor = borderColor,
                    contentColor = accentColor,
                )
            }
        }

        if (alert.summary.isNotBlank()) {
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = alert.summary,
                style = MaterialTheme.typography.bodySmall,
                color = ZonePulseColors.text.copy(alpha = 0.9f),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                lineHeight = 17.sp,
            )
        }

        val replacement = alert.replacement
        if (isNerf && replacement != null) {
            Spacer(modifier = Modifier.height(8.dp))
            Surface(
                shape = TacticalShapes.innerTile,
                color = ZonePulseColors.surface,
                border = BorderStroke(1.dp, TacticalPalette.signalBorder),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = if (replacement.metaScore != null) {
                            stringResource(
                                R.string.dashboard_patch_alert_replacement_meta,
                                replacement.weaponClass,
                                replacement.weaponName,
                                replacement.metaScore,
                            )
                        } else {
                            stringResource(
                                R.string.dashboard_patch_alert_replacement,
                                replacement.weaponClass,
                                replacement.weaponName,
                            )
                        },
                        style = TacticalType.telemetry.copy(fontSize = 11.sp),
                        color = TacticalPalette.tacticalGreen,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.weight(1f),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))
        val targetWeaponId = if (isNerf && replacement != null) replacement.weaponId else alert.weaponId
        Button(
            onClick = {
                performTacticalHaptic(haptic)
                onOpenWeaponInArsenal(targetWeaponId)
            },
            modifier = Modifier.fillMaxWidth(),
            shape = TacticalShapes.innerTile,
            colors = ButtonDefaults.buttonColors(
                containerColor = accentColor,
                contentColor = ZonePulseColors.background,
            ),
        ) {
            Text(
                text = stringResource(
                    if (isNerf && replacement != null) {
                        R.string.dashboard_patch_alert_view_replacement
                    } else {
                        R.string.dashboard_patch_alert_view_weapon
                    },
                ),
                fontWeight = FontWeight.Bold,
            )
            Spacer(modifier = Modifier.width(6.dp))
            Icon(
                imageVector = Icons.Rounded.ChevronRight,
                contentDescription = null,
                modifier = Modifier.size(17.dp),
            )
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

@Composable
internal fun DashboardGlobalMetaCard(
    preview: DashboardGlobalMetaPreview,
    onOpenWeaponInArsenal: (String) -> Unit,
    onOpenMeta: () -> Unit,
    onRetryCatalogSeed: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val haptic = LocalHapticFeedback.current
    TacticalCard(
        modifier = modifier,
        borderColor = when (preview.status) {
            DashboardMetaStatus.ERROR -> TrustSemanticColors.revokedBorder
            else -> TacticalPalette.amberBorder
        },
        bracketColor = when (preview.status) {
            DashboardMetaStatus.ERROR -> TrustSemanticColors.revokedRed
            else -> ZonePulseColors.amber.copy(alpha = 0.85f)
        },
    ) {
        TacticalCardHeader(
            title = stringResource(
                R.string.dashboard_meta_kicker,
                preview.mode.label.uppercase(),
            ),
            titleColor = if (preview.status == DashboardMetaStatus.ERROR) {
                TrustSemanticColors.revokedRed
            } else {
                ZonePulseColors.amber
            },
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (preview.status == DashboardMetaStatus.READY && preview.isOfflineCache) {
                    StatusPill(
                        text = stringResource(R.string.dashboard_meta_offline_pill),
                        containerColor = ZonePulseColors.raised,
                        borderColor = ZonePulseColors.borderStrong,
                        contentColor = ZonePulseColors.muted,
                    )
                }
                if (preview.patchLabel.isNotBlank()) {
                    StatusPill(
                        text = preview.patchLabel,
                        containerColor = TacticalPalette.amberTint,
                        borderColor = TacticalPalette.amberBorder,
                        contentColor = ZonePulseColors.amber,
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        when (preview.status) {
            DashboardMetaStatus.LOADING -> {
                Text(
                    text = stringResource(R.string.dashboard_meta_loading_title),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = ZonePulseColors.text,
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = stringResource(R.string.dashboard_meta_loading_desc),
                    style = MaterialTheme.typography.bodySmall,
                    color = ZonePulseColors.muted,
                )
                Spacer(modifier = Modifier.height(10.dp))
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    repeat(3) {
                        TacticalShimmerBox(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(42.dp),
                        )
                    }
                }
            }

            DashboardMetaStatus.ERROR -> {
                Text(
                    text = stringResource(R.string.dashboard_meta_error_title),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = TrustSemanticColors.revokedRed,
                )
                Spacer(modifier = Modifier.height(4.dp))
                TacticalRetryBanner(
                    message = stringResource(
                        R.string.dashboard_meta_error_desc,
                        preview.errorMessage ?: "unknown",
                    ),
                    onRetry = {
                        performTacticalHaptic(haptic)
                        onRetryCatalogSeed()
                    },
                )
            }

            DashboardMetaStatus.EMPTY_FOR_MODE -> {
                Text(
                    text = stringResource(
                        R.string.dashboard_meta_dmz_empty_title,
                        preview.mode.label,
                    ),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = ZonePulseColors.text,
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = stringResource(R.string.dashboard_meta_dmz_empty_desc),
                    style = MaterialTheme.typography.bodySmall,
                    color = ZonePulseColors.muted,
                    lineHeight = 18.sp,
                )
                Spacer(modifier = Modifier.height(10.dp))
                FilledTonalButton(
                    onClick = {
                        performTacticalHaptic(haptic)
                        onOpenMeta()
                    },
                    modifier = Modifier.fillMaxWidth(),
                    shape = TacticalShapes.innerTile,
                    border = BorderStroke(1.dp, TacticalPalette.amberBorder),
                    colors = ButtonDefaults.filledTonalButtonColors(
                        containerColor = TacticalPalette.amberTint,
                        contentColor = ZonePulseColors.amber,
                    ),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Tune,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = stringResource(R.string.dashboard_meta_open_btn),
                        fontWeight = FontWeight.Bold,
                    )
                }
            }

            DashboardMetaStatus.READY -> {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    preview.topWeapons.forEach { weapon ->
                        Surface(
                            onClick = {
                                performTacticalHaptic(haptic)
                                onOpenWeaponInArsenal(weapon.weaponId)
                            },
                            shape = TacticalShapes.innerTile,
                            color = ZonePulseColors.raised,
                            border = BorderStroke(1.dp, ZonePulseColors.border),
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 10.dp, vertical = 9.dp),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Surface(
                                    shape = TacticalShapes.innerTile,
                                    color = TacticalPalette.amberTint,
                                    border = BorderStroke(1.dp, TacticalPalette.amberBorder),
                                ) {
                                    Text(
                                        text = stringResource(R.string.dashboard_meta_rank_badge, weapon.rank),
                                        style = TacticalType.kicker.copy(fontSize = 11.sp),
                                        fontWeight = FontWeight.Bold,
                                        color = ZonePulseColors.amber,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                    )
                                }

                                Column(modifier = Modifier.weight(1f)) {
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Text(
                                            text = weapon.weaponName,
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = ZonePulseColors.text,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        Text(
                                            text = weapon.weaponClass,
                                            style = TacticalType.telemetry.copy(fontSize = 10.5.sp),
                                            color = ZonePulseColors.muted,
                                        )
                                    }
                                    if (!weapon.hintText.isNullOrBlank()) {
                                        Text(
                                            text = weapon.hintText,
                                            style = TacticalType.telemetry.copy(fontSize = 10.5.sp),
                                            color = ZonePulseColors.muted,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                }

                                if (weapon.patchChangeType == "BUFF" || weapon.patchChangeType == "NERF") {
                                    val isBuff = weapon.patchChangeType == "BUFF"
                                    StatusPill(
                                        text = weapon.patchChangeType,
                                        containerColor = if (isBuff) TacticalPalette.signalTint else TacticalPalette.dangerTint,
                                        borderColor = if (isBuff) TacticalPalette.signalBorder else TacticalPalette.dangerBorder,
                                        contentColor = if (isBuff) TacticalPalette.tacticalGreen else TacticalPalette.signalRed,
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

                Spacer(modifier = Modifier.height(10.dp))
                FilledTonalButton(
                    onClick = {
                        performTacticalHaptic(haptic)
                        onOpenMeta()
                    },
                    modifier = Modifier.fillMaxWidth(),
                    shape = TacticalShapes.innerTile,
                    border = BorderStroke(1.dp, TacticalPalette.amberBorder),
                    colors = ButtonDefaults.filledTonalButtonColors(
                        containerColor = TacticalPalette.amberTint,
                        contentColor = ZonePulseColors.amber,
                    ),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Tune,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = stringResource(R.string.dashboard_meta_open_btn),
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
        }
    }
}
