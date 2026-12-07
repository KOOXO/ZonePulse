package com.zonepulse.app.ui.scanner

import android.content.ClipData
import android.content.ClipboardManager
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.BookmarkAdd
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.CenterFocusStrong
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.CropFree
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.Map
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.SportsEsports
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.TextFields
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material.icons.rounded.VideocamOff
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zonepulse.app.R
import com.zonepulse.app.data.GameMap
import com.zonepulse.app.data.GameMode
import com.zonepulse.app.data.knowledge.PoiRecord
import com.zonepulse.app.data.prefs.HistoricalScanSnapshot
import com.zonepulse.app.data.prefs.SavedWeaponBlueprint
import com.zonepulse.app.scanner.ScannerDemoScenario
import com.zonepulse.app.ui.arsenal.ScannerBlueprintCheckSheet
import com.zonepulse.app.ui.components.SourceStampRow
import com.zonepulse.app.ui.components.StatusPill
import com.zonepulse.app.ui.components.TacticalCard
import com.zonepulse.app.ui.components.TacticalCardHeader
import com.zonepulse.app.ui.components.TacticalGridBackdrop
import com.zonepulse.app.ui.components.performTacticalHaptic
import com.zonepulse.app.ui.map.localizedMapDescription
import com.zonepulse.app.ui.state.CompanionUiState
import com.zonepulse.app.ui.state.GamingPlatform
import com.zonepulse.app.ui.state.OcrContextMatcher
import com.zonepulse.app.ui.state.OcrReadoutLatch
import com.zonepulse.app.ui.state.OcrScanFilter
import com.zonepulse.app.ui.state.ScannerCameraStatus
import com.zonepulse.app.ui.state.ScannerReticleColor
import com.zonepulse.app.ui.state.ScannerReticleStyle
import com.zonepulse.app.ui.theme.BrandColors
import com.zonepulse.app.ui.theme.TacticalPalette
import com.zonepulse.app.ui.theme.TacticalShapes
import com.zonepulse.app.ui.theme.TacticalSpacing
import com.zonepulse.app.ui.theme.TacticalType
import com.zonepulse.app.ui.theme.TrustSemanticColors
import com.zonepulse.app.ui.theme.ZonePulseColors
import com.zonepulse.app.ui.theme.ZonePulseTheme
import kotlinx.coroutines.delay

@Composable
fun ScannerScreen(
    state: CompanionUiState,
    onStartScanner: () -> Unit,
    onStopScanner: () -> Unit,
    onRetryPermission: () -> Unit,
    onOpenAppSettings: () -> Unit,
    onRetryCamera: () -> Unit,
    onOpenMapPicker: () -> Unit,
    onOpenMapTab: () -> Unit,
    onOpenArsenalTab: () -> Unit,
    modifier: Modifier = Modifier,
    onOpenProfileSettings: () -> Unit = {},
    onToggleOcrFilter: () -> Unit = {},
    onApplyMatchedContext: (GameMode?, GameMap?) -> Unit = { _, _ -> },
    onSaveScanSnapshot: (HistoricalScanSnapshot) -> Unit = {},
    onOpenIntelSavedScans: () -> Unit = {},
    onOpenPoiOnMap: (PoiRecord) -> Unit = {},
    onOpenPoiInIntel: (PoiRecord) -> Unit = {},
    onSaveBlueprint: (SavedWeaponBlueprint) -> Unit = {},
    cameraPreviewSlot: (@Composable (Modifier) -> Unit)? = null,
) {
    val view = LocalView.current
    val haptic = LocalHapticFeedback.current

    var isMatchModeActive by rememberSaveable { mutableStateOf(false) }
    var isDemoRunning by remember { mutableStateOf(false) }
    var demoStepIndex by remember { mutableIntStateOf(0) }
    var isDemoCompleted by remember { mutableStateOf(false) }

    val activeMap = state.activeMap
    val platformShort = stringResource(state.platform.shortLabelRes)
    val cameraStatus = state.scannerCameraStatus
    val isRunning = cameraStatus == ScannerCameraStatus.Running
    val hasConfirmedOcr = !state.ocrCandidate.literalText.isNullOrBlank() && !state.ocrCandidate.hadError

    DisposableEffect(isMatchModeActive) {
        if (isMatchModeActive) {
            view.keepScreenOn = true
        }
        onDispose {
            view.keepScreenOn = false
        }
    }

    LaunchedEffect(isDemoRunning) {
        if (isDemoRunning) {
            isDemoCompleted = false
            demoStepIndex = 1
            delay(2200)
            demoStepIndex = 2
            delay(3200)
            demoStepIndex = 3
            isDemoCompleted = true
            isDemoRunning = false
        }
    }

    if (isMatchModeActive) {
        MatchModeOledHud(
            activeMap = activeMap,
            modeLabel = state.selectedMode.label,
            demoResult = if (isDemoCompleted) ScannerDemoScenario.getFinalResult() else null,
            onExitMatchMode = {
                performTacticalHaptic(haptic)
                isMatchModeActive = false
            },
        )
        return
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = TacticalSpacing.screenHorizontal,
            top = 8.dp,
            end = TacticalSpacing.screenHorizontal,
            bottom = 16.dp,
        ),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item {
            Surface(
                shape = TacticalShapes.innerTile,
                color = ZonePulseColors.surface,
                border = BorderStroke(1.dp, ZonePulseColors.border),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(IntrinsicSize.Min),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        modifier = Modifier
                            .width(3.dp)
                            .fillMaxHeight()
                            .background(ZonePulseColors.amber),
                    )
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(R.string.scanner_context_kicker, platformShort),
                                style = TacticalType.kicker,
                                color = ZonePulseColors.amber,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = "${activeMap.name} · ${state.selectedMode.label}",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = ZonePulseColors.text,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = state.gameContext.effectivePatchLabel?.let {
                                    stringResource(R.string.context_patch_label, it)
                                } ?: stringResource(R.string.context_patch_unknown),
                                style = TacticalType.telemetry.copy(fontSize = 10.5.sp),
                                color = if (state.gameContext.isPatchKnown) ZonePulseColors.brandPrimary else ZonePulseColors.muted,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        FilledTonalButton(
                            onClick = onOpenMapPicker,
                            shape = TacticalShapes.innerTile,
                            border = BorderStroke(1.dp, TacticalPalette.amberBorder),
                            contentPadding = PaddingValues(horizontal = 11.dp, vertical = 7.dp),
                            colors = ButtonDefaults.filledTonalButtonColors(
                                containerColor = ZonePulseColors.raised,
                                contentColor = ZonePulseColors.amber,
                            ),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.SwapHoriz,
                                contentDescription = null,
                                modifier = Modifier.size(15.dp),
                            )
                            Spacer(modifier = Modifier.width(5.dp))
                            Text(
                                text = stringResource(R.string.scanner_switch_btn),
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                softWrap = false,
                            )
                        }
                    }
                }
            }
        }

        item {
            val cardBorder = when (cameraStatus) {
                ScannerCameraStatus.Running -> TacticalPalette.signalBorder
                ScannerCameraStatus.PermissionDenied -> TacticalPalette.amberBorder
                ScannerCameraStatus.CameraUnavailable -> TacticalPalette.dangerBorder
                ScannerCameraStatus.Idle,
                ScannerCameraStatus.PausedOffTab,
                -> ZonePulseColors.border
            }
            val cardBracket = when (cameraStatus) {
                ScannerCameraStatus.Running -> ZonePulseColors.signal.copy(alpha = 0.7f)
                ScannerCameraStatus.CameraUnavailable -> ZonePulseColors.danger.copy(alpha = 0.7f)
                ScannerCameraStatus.PermissionDenied,
                ScannerCameraStatus.Idle,
                ScannerCameraStatus.PausedOffTab,
                -> ZonePulseColors.amber.copy(alpha = 0.65f)
            }

            TacticalCard(
                borderColor = cardBorder,
                bracketColor = cardBracket,
            ) {
                TacticalCardHeader(
                    title = stringResource(R.string.scanner_title_kicker),
                ) {
                    ScannerStatusPill(cameraStatus = cameraStatus)
                }

                Spacer(modifier = Modifier.height(8.dp))

                BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                    val viewfinderHeight = (maxWidth * 0.50f).coerceIn(148.dp, 176.dp)
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(viewfinderHeight)
                            .clip(TacticalShapes.viewfinder)
                            .background(Color(0xFF050608)),
                    ) {
                        if (isRunning && cameraPreviewSlot != null) {
                            cameraPreviewSlot(Modifier.fillMaxSize())
                        } else {
                            TacticalGridBackdrop(
                                modifier = Modifier.fillMaxSize(),
                            )
                        }

                        OpticalReticleOverlay(
                            cameraStatus = cameraStatus,
                            reticleStyle = state.reticleStyle,
                            reticleColor = state.reticleColor,
                            modifier = Modifier.fillMaxSize(),
                        )

                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(8.dp),
                            verticalArrangement = Arrangement.SpaceBetween,
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            // Top HUD telemetry bar: weighted left chip prevents horizontal overlap
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                HudMicroTag(
                                    text = when {
                                        isRunning -> stringResource(R.string.scanner_foreground_only)
                                        state.hasCameraPermission -> stringResource(R.string.scanner_perm_ready_pill)
                                        else -> stringResource(R.string.scanner_foreground_only)
                                    },
                                    textColor = when {
                                        isRunning || state.hasCameraPermission -> ZonePulseColors.signal
                                        else -> ZonePulseColors.muted
                                    },
                                    borderColor = when {
                                        isRunning || state.hasCameraPermission -> TacticalPalette.signalBorder
                                        else -> ZonePulseColors.border
                                    },
                                    modifier = Modifier.weight(1f, fill = false),
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                HudMicroTag(
                                    text = platformShort,
                                    textColor = ZonePulseColors.gold,
                                    borderColor = TacticalPalette.goldBorder,
                                )
                            }

                            // Compact single-focus center reticle indicator (never collides with top/bottom HUD tags)
                            if (!isRunning || cameraPreviewSlot == null) {
                                ViewfinderCompactEmblem(
                                    cameraStatus = cameraStatus,
                                    permanentlyDenied = state.cameraPermissionPermanentlyDenied,
                                )
                            } else {
                                Spacer(modifier = Modifier.height(1.dp))
                            }

                            // Bottom HUD telemetry bar
                            HudMicroTag(
                                text = when {
                                    isRunning -> stringResource(R.string.scanner_hud_live_hint, platformShort)
                                    state.hasCameraPermission -> stringResource(R.string.scanner_footer_ready)
                                    else -> stringResource(R.string.scanner_footer_idle)
                                },
                                textColor = when {
                                    isRunning || state.hasCameraPermission -> ZonePulseColors.signal
                                    else -> ZonePulseColors.muted
                                },
                                borderColor = when {
                                    isRunning || state.hasCameraPermission -> TacticalPalette.signalBorder
                                    else -> ZonePulseColors.border
                                },
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                ScannerControlsRow(
                    cameraStatus = cameraStatus,
                    permanentlyDenied = state.cameraPermissionPermanentlyDenied,
                    onStartScanner = onStartScanner,
                    onStopScanner = onStopScanner,
                    onRetryPermission = onRetryPermission,
                    onOpenAppSettings = onOpenAppSettings,
                    onRetryCamera = onRetryCamera,
                )

                Spacer(modifier = Modifier.height(8.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    OutlinedButton(
                        onClick = {
                            performTacticalHaptic(haptic)
                            isDemoCompleted = false
                            demoStepIndex = 0
                            isDemoRunning = true
                        },
                        enabled = !isDemoRunning,
                        modifier = Modifier
                            .weight(1f)
                            .height(40.dp),
                        shape = TacticalShapes.innerTile,
                        border = BorderStroke(1.dp, TacticalPalette.amberBorder),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                        colors = ButtonDefaults.outlinedButtonColors(
                            containerColor = TacticalPalette.amberTint,
                            contentColor = ZonePulseColors.amber,
                        ),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.PlayArrow,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = stringResource(R.string.scanner_demo_btn),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }

                    OutlinedButton(
                        onClick = {
                            performTacticalHaptic(haptic)
                            isMatchModeActive = true
                        },
                        modifier = Modifier
                            .weight(1f)
                            .height(40.dp),
                        shape = TacticalShapes.innerTile,
                        border = BorderStroke(1.dp, BrandColors.primaryBorder),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                        colors = ButtonDefaults.outlinedButtonColors(
                            containerColor = BrandColors.primaryTint,
                            contentColor = BrandColors.primary,
                        ),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.SportsEsports,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = stringResource(R.string.scanner_match_mode_btn),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }

                if (isDemoRunning || isDemoCompleted) {
                    Spacer(modifier = Modifier.height(8.dp))
                    ScannerDemoSimulationCard(
                        activeMapName = activeMap.name,
                        demoStepIndex = demoStepIndex,
                        isDemoRunning = isDemoRunning,
                        isDemoCompleted = isDemoCompleted,
                        onOpenMatchMode = {
                            performTacticalHaptic(haptic)
                            isMatchModeActive = true
                        },
                        onCloseDemo = {
                            isDemoRunning = false
                            isDemoCompleted = false
                            demoStepIndex = 0
                        },
                    )
                }

                if (cameraStatus == ScannerCameraStatus.PermissionDenied ||
                    cameraStatus == ScannerCameraStatus.CameraUnavailable
                ) {
                    Spacer(modifier = Modifier.height(8.dp))
                    ViewfinderStatusNotice(
                        cameraStatus = cameraStatus,
                        permanentlyDenied = state.cameraPermissionPermanentlyDenied,
                    )
                } else if (!isRunning) {
                    Spacer(modifier = Modifier.height(8.dp))
                    ScannerPositioningGuide(
                        cameraStatus = cameraStatus,
                        platform = state.platform,
                        platformShort = platformShort,
                        onOpenProfileSettings = onOpenProfileSettings,
                    )
                } else if (!hasConfirmedOcr) {
                    Spacer(modifier = Modifier.height(8.dp))
                    LiveAlignmentStrip()
                }
            }
        }

        item {
            OcrCandidateCard(
                state = state,
                cameraStatus = cameraStatus,
                onToggleOcrFilter = onToggleOcrFilter,
                onApplyMatchedContext = onApplyMatchedContext,
                onSaveScanSnapshot = onSaveScanSnapshot,
                onOpenIntelSavedScans = onOpenIntelSavedScans,
                onOpenPoiOnMap = onOpenPoiOnMap,
                onOpenPoiInIntel = onOpenPoiInIntel,
                onSaveBlueprint = onSaveBlueprint,
            )
        }

        item {
            TacticalCard(bracketColor = ZonePulseColors.borderStrong) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.Top,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.scanner_status_kicker),
                            style = TacticalType.kicker,
                            color = ZonePulseColors.muted,
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = activeMap.name,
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
                        text = state.selectedMode.label,
                        containerColor = TacticalPalette.goldTint,
                        borderColor = TacticalPalette.goldBorder,
                        contentColor = ZonePulseColors.gold,
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))

                SourceStampRow(
                    sourceUrl = activeMap.sourceUrl,
                    checkedAt = activeMap.checkedAt,
                )

                Spacer(modifier = Modifier.height(12.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    OutlinedButton(
                        onClick = onOpenMapTab,
                        modifier = Modifier
                            .weight(1f)
                            .height(44.dp),
                        shape = TacticalShapes.innerTile,
                        border = BorderStroke(1.dp, ZonePulseColors.borderStrong),
                        colors = ButtonDefaults.outlinedButtonColors(
                            contentColor = ZonePulseColors.text,
                        ),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Map,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                            tint = ZonePulseColors.amber,
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = stringResource(R.string.tab_map),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }

                    OutlinedButton(
                        onClick = onOpenArsenalTab,
                        modifier = Modifier
                            .weight(1f)
                            .height(44.dp),
                        shape = TacticalShapes.innerTile,
                        border = BorderStroke(1.dp, ZonePulseColors.borderStrong),
                        colors = ButtonDefaults.outlinedButtonColors(
                            contentColor = ZonePulseColors.text,
                        ),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Tune,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                            tint = ZonePulseColors.gold,
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = stringResource(R.string.tab_arsenal),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Spacer(modifier = Modifier.width(2.dp))
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                            contentDescription = null,
                            modifier = Modifier.size(14.dp),
                            tint = ZonePulseColors.muted,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun HudMicroTag(
    text: String,
    textColor: Color,
    borderColor: Color,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier,
        shape = TacticalShapes.pill,
        color = Color(0xD9090A0D),
        border = BorderStroke(1.dp, borderColor),
    ) {
        Text(
            text = text,
            style = TacticalType.telemetry.copy(fontSize = 10.sp),
            color = textColor,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
        )
    }
}

@Composable
private fun ScannerStatusPill(cameraStatus: ScannerCameraStatus) {
    when (cameraStatus) {
        ScannerCameraStatus.Running -> StatusPill(
            text = stringResource(R.string.scanner_pill_running),
            containerColor = TacticalPalette.signalTint,
            borderColor = TacticalPalette.signalBorder,
            contentColor = ZonePulseColors.signal,
            icon = Icons.Rounded.Videocam,
        )

        ScannerCameraStatus.PausedOffTab -> StatusPill(
            text = stringResource(R.string.scanner_pill_paused),
            containerColor = ZonePulseColors.raised,
            borderColor = ZonePulseColors.borderStrong,
            contentColor = ZonePulseColors.muted,
            icon = Icons.Rounded.VideocamOff,
        )

        ScannerCameraStatus.PermissionDenied -> StatusPill(
            text = stringResource(R.string.scanner_pill_denied),
            containerColor = TacticalPalette.amberTint,
            borderColor = TacticalPalette.amberBorder,
            contentColor = ZonePulseColors.amber,
            icon = Icons.Rounded.VideocamOff,
        )

        ScannerCameraStatus.CameraUnavailable -> StatusPill(
            text = stringResource(R.string.scanner_pill_unavailable),
            containerColor = TacticalPalette.dangerTint,
            borderColor = TacticalPalette.dangerBorder,
            contentColor = ZonePulseColors.danger,
            icon = Icons.Rounded.WarningAmber,
        )

        ScannerCameraStatus.Idle -> StatusPill(
            text = stringResource(R.string.scanner_pill_idle),
            containerColor = ZonePulseColors.raised,
            borderColor = ZonePulseColors.border,
            contentColor = ZonePulseColors.muted,
            icon = Icons.Rounded.VideocamOff,
        )
    }
}

@Composable
private fun ViewfinderCompactEmblem(
    cameraStatus: ScannerCameraStatus,
    permanentlyDenied: Boolean,
) {
    val icon = when (cameraStatus) {
        ScannerCameraStatus.CameraUnavailable -> Icons.Rounded.WarningAmber
        ScannerCameraStatus.PausedOffTab -> Icons.Rounded.VideocamOff
        ScannerCameraStatus.Idle,
        ScannerCameraStatus.PermissionDenied,
        ScannerCameraStatus.Running,
        -> Icons.Rounded.CameraAlt
    }
    val iconBg = when (cameraStatus) {
        ScannerCameraStatus.PermissionDenied -> TacticalPalette.amberTint
        ScannerCameraStatus.CameraUnavailable -> TacticalPalette.dangerTint
        ScannerCameraStatus.PausedOffTab,
        ScannerCameraStatus.Idle,
        -> ZonePulseColors.raised
        ScannerCameraStatus.Running -> TacticalPalette.signalTint
    }
    val iconTint = when (cameraStatus) {
        ScannerCameraStatus.PermissionDenied -> ZonePulseColors.amber
        ScannerCameraStatus.CameraUnavailable -> ZonePulseColors.danger
        ScannerCameraStatus.PausedOffTab -> ZonePulseColors.muted
        ScannerCameraStatus.Idle -> ZonePulseColors.amber
        ScannerCameraStatus.Running -> ZonePulseColors.signal
    }
    val titleRes = when (cameraStatus) {
        ScannerCameraStatus.PermissionDenied -> if (permanentlyDenied) {
            R.string.scanner_denied_permanent_title
        } else {
            R.string.scanner_denied_title
        }
        ScannerCameraStatus.CameraUnavailable -> R.string.scanner_unavailable_title
        ScannerCameraStatus.PausedOffTab -> R.string.scanner_paused_title
        ScannerCameraStatus.Idle,
        ScannerCameraStatus.Running,
        -> R.string.scanner_idle_title
    }

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp),
        modifier = Modifier.padding(horizontal = 16.dp),
    ) {
        Surface(
            modifier = Modifier.size(36.dp),
            shape = TacticalShapes.innerTile,
            color = iconBg,
            border = BorderStroke(1.dp, iconTint.copy(alpha = 0.55f)),
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = iconTint,
                    modifier = Modifier.size(19.dp),
                )
            }
        }
        Surface(
            shape = TacticalShapes.pill,
            color = Color(0xD9090A0D),
            border = BorderStroke(1.dp, ZonePulseColors.border),
        ) {
            Text(
                text = stringResource(titleRes),
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
                color = ZonePulseColors.text,
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            )
        }
    }
}

@Composable
private fun ViewfinderStatusNotice(
    cameraStatus: ScannerCameraStatus,
    permanentlyDenied: Boolean,
) {
    val stripeColor = when (cameraStatus) {
        ScannerCameraStatus.PermissionDenied -> ZonePulseColors.amber
        ScannerCameraStatus.CameraUnavailable -> ZonePulseColors.danger
        ScannerCameraStatus.PausedOffTab,
        ScannerCameraStatus.Idle,
        ScannerCameraStatus.Running,
        -> ZonePulseColors.borderStrong
    }
    val bodyRes = when (cameraStatus) {
        ScannerCameraStatus.PermissionDenied -> if (permanentlyDenied) {
            R.string.scanner_denied_permanent_body
        } else {
            R.string.scanner_denied_body
        }
        ScannerCameraStatus.CameraUnavailable -> R.string.scanner_unavailable_body
        ScannerCameraStatus.PausedOffTab -> R.string.scanner_paused_body
        ScannerCameraStatus.Idle,
        ScannerCameraStatus.Running,
        -> R.string.scanner_idle_body
    }

    Surface(
        shape = TacticalShapes.innerTile,
        color = ZonePulseColors.raised,
        border = BorderStroke(1.dp, ZonePulseColors.border),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(IntrinsicSize.Min),
        ) {
            Box(
                modifier = Modifier
                    .width(3.dp)
                    .fillMaxHeight()
                    .background(stripeColor),
            )
            Text(
                text = stringResource(bodyRes),
                style = MaterialTheme.typography.bodySmall,
                color = ZonePulseColors.muted,
                lineHeight = 18.sp,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
            )
        }
    }
}

@Composable
private fun ScannerPositioningGuide(
    cameraStatus: ScannerCameraStatus,
    platform: GamingPlatform,
    platformShort: String,
    onOpenProfileSettings: () -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }

    Surface(
        onClick = { expanded = !expanded },
        shape = TacticalShapes.innerTile,
        color = ZonePulseColors.raised,
        border = BorderStroke(1.dp, ZonePulseColors.border),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(IntrinsicSize.Min),
        ) {
            Box(
                modifier = Modifier
                    .width(3.dp)
                    .fillMaxHeight()
                    .background(ZonePulseColors.gold),
            )
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.CenterFocusStrong,
                        contentDescription = null,
                        tint = ZonePulseColors.gold,
                        modifier = Modifier.size(14.dp),
                    )
                    Text(
                        text = stringResource(R.string.scanner_guide_title),
                        style = TacticalType.kicker.copy(fontSize = 10.sp),
                        color = ZonePulseColors.gold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    Text(
                        text = platformShort,
                        style = TacticalType.telemetry.copy(fontSize = 10.sp),
                        color = ZonePulseColors.muted,
                        maxLines = 1,
                    )
                    Icon(
                        imageVector = if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                        contentDescription = null,
                        tint = ZonePulseColors.muted,
                        modifier = Modifier.size(18.dp),
                    )
                }

                if (expanded) {
                    Text(
                        text = stringResource(R.string.scanner_guide_body),
                        style = MaterialTheme.typography.bodySmall,
                        color = ZonePulseColors.text,
                        lineHeight = 17.sp,
                    )
                    Text(
                        text = stringResource(
                            if (cameraStatus == ScannerCameraStatus.PausedOffTab) {
                                R.string.scanner_paused_body
                            } else {
                                R.string.scanner_idle_body
                            },
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = ZonePulseColors.muted,
                        lineHeight = 17.sp,
                    )
                    when (platform) {
                        GamingPlatform.PS5,
                        GamingPlatform.Xbox,
                        -> Text(
                            text = stringResource(R.string.scanner_guide_platform_console, platformShort),
                            style = TacticalType.telemetry.copy(fontSize = 10.5.sp),
                            color = ZonePulseColors.muted,
                        )

                        GamingPlatform.PC -> Text(
                            text = stringResource(R.string.scanner_guide_platform_pc, platformShort),
                            style = TacticalType.telemetry.copy(fontSize = 10.5.sp),
                            color = ZonePulseColors.muted,
                        )

                        GamingPlatform.UNSET -> Surface(
                            onClick = onOpenProfileSettings,
                            shape = TacticalShapes.pill,
                            color = ZonePulseColors.surface,
                            border = BorderStroke(1.dp, TacticalPalette.amberBorder),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Settings,
                                    contentDescription = null,
                                    tint = ZonePulseColors.amber,
                                    modifier = Modifier.size(12.dp),
                                )
                                Text(
                                    text = stringResource(R.string.scanner_guide_platform_unset),
                                    style = TacticalType.telemetry.copy(fontSize = 10.5.sp),
                                    color = ZonePulseColors.amber,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LiveAlignmentStrip() {
    Surface(
        shape = TacticalShapes.innerTile,
        color = ZonePulseColors.raised,
        border = BorderStroke(1.dp, ZonePulseColors.border),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(7.dp),
        ) {
            Icon(
                imageVector = Icons.Rounded.CenterFocusStrong,
                contentDescription = null,
                tint = ZonePulseColors.signal,
                modifier = Modifier.size(14.dp),
            )
            Text(
                text = stringResource(R.string.scanner_live_align_hint),
                style = TacticalType.telemetry.copy(fontSize = 10.5.sp),
                color = ZonePulseColors.muted,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun ScannerControlsRow(
    cameraStatus: ScannerCameraStatus,
    permanentlyDenied: Boolean,
    onStartScanner: () -> Unit,
    onStopScanner: () -> Unit,
    onRetryPermission: () -> Unit,
    onOpenAppSettings: () -> Unit,
    onRetryCamera: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        when (cameraStatus) {
            ScannerCameraStatus.Running -> {
                OutlinedButton(
                    onClick = onStopScanner,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp),
                    shape = TacticalShapes.innerTile,
                    border = BorderStroke(1.dp, TacticalPalette.amberBorder),
                    colors = ButtonDefaults.outlinedButtonColors(
                        containerColor = TacticalPalette.amberTint,
                        contentColor = ZonePulseColors.amber,
                    ),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.VideocamOff,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = stringResource(R.string.scanner_btn_stop).uppercase(),
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.8.sp,
                    )
                }
            }

            ScannerCameraStatus.PermissionDenied -> {
                if (permanentlyDenied) {
                    Button(
                        onClick = onOpenAppSettings,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp),
                        shape = TacticalShapes.innerTile,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = ZonePulseColors.amber,
                            contentColor = ZonePulseColors.background,
                        ),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Settings,
                            contentDescription = null,
                            modifier = Modifier.size(17.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = stringResource(R.string.scanner_btn_open_settings),
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                } else {
                    Button(
                        onClick = onRetryPermission,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp),
                        shape = TacticalShapes.innerTile,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = ZonePulseColors.amber,
                            contentColor = ZonePulseColors.background,
                        ),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = null,
                            modifier = Modifier.size(17.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = stringResource(R.string.scanner_btn_retry_perm),
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    OutlinedButton(
                        onClick = onOpenAppSettings,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp),
                        shape = TacticalShapes.innerTile,
                        border = BorderStroke(1.dp, ZonePulseColors.borderStrong),
                        colors = ButtonDefaults.outlinedButtonColors(
                            contentColor = ZonePulseColors.text,
                        ),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Settings,
                            contentDescription = null,
                            modifier = Modifier.size(17.dp),
                            tint = ZonePulseColors.gold,
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = stringResource(R.string.scanner_btn_open_settings),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }

            ScannerCameraStatus.CameraUnavailable -> {
                Button(
                    onClick = onRetryCamera,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp),
                    shape = TacticalShapes.innerTile,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = ZonePulseColors.amber,
                        contentColor = ZonePulseColors.background,
                    ),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Refresh,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = stringResource(R.string.scanner_btn_retry_camera),
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                OutlinedButton(
                    onClick = onStopScanner,
                    modifier = Modifier.height(48.dp),
                    shape = TacticalShapes.innerTile,
                    border = BorderStroke(1.dp, ZonePulseColors.borderStrong),
                    colors = ButtonDefaults.outlinedButtonColors(
                        contentColor = ZonePulseColors.muted,
                    ),
                ) {
                    Text(
                        text = stringResource(R.string.scanner_btn_stop),
                        maxLines = 1,
                    )
                }
            }

            ScannerCameraStatus.Idle,
            ScannerCameraStatus.PausedOffTab,
            -> {
                Button(
                    onClick = onStartScanner,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp),
                    shape = TacticalShapes.innerTile,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = ZonePulseColors.amber,
                        contentColor = ZonePulseColors.background,
                    ),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Videocam,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = stringResource(R.string.scanner_btn_start).uppercase(),
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.8.sp,
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun OcrCandidateCard(
    state: CompanionUiState,
    cameraStatus: ScannerCameraStatus,
    onToggleOcrFilter: () -> Unit,
    onApplyMatchedContext: (GameMode?, GameMap?) -> Unit,
    onSaveScanSnapshot: (HistoricalScanSnapshot) -> Unit,
    onOpenIntelSavedScans: () -> Unit,
    onOpenPoiOnMap: (PoiRecord) -> Unit,
    onOpenPoiInIntel: (PoiRecord) -> Unit,
    onSaveBlueprint: (SavedWeaponBlueprint) -> Unit,
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    var readoutLatch by remember { mutableStateOf(OcrReadoutLatch()) }
    var editedText by remember { mutableStateOf<String?>(null) }
    var isEditing by remember { mutableStateOf(false) }
    var draftText by remember { mutableStateOf("") }
    var copiedRecently by remember { mutableStateOf(false) }
    var savedSignature by remember { mutableStateOf<String?>(null) }
    var blueprintCheckRawText by remember { mutableStateOf<String?>(null) }

    BackHandler(enabled = isEditing) {
        isEditing = false
    }

    LaunchedEffect(state.scannerRequested) {
        if (!state.scannerRequested) {
            readoutLatch = OcrReadoutLatch()
            editedText = null
            isEditing = false
            draftText = ""
            savedSignature = null
        }
    }

    LaunchedEffect(copiedRecently) {
        if (copiedRecently) {
            delay(1500L)
            copiedRecently = false
        }
    }

    val ocr = readoutLatch.displayed(state.ocrCandidate)
    val isFrozen = readoutLatch.isFrozen
    val displayedText = editedText ?: ocr.literalText
    val isEdited = editedText != null
    val hasText = !displayedText.isNullOrBlank() && (!ocr.hadError || isEdited)
    val hasLiveText = !state.ocrCandidate.literalText.isNullOrBlank() && !state.ocrCandidate.hadError
    val isScanningFirstFrame =
        cameraStatus == ScannerCameraStatus.Running && !ocr.hasCompletedSample && !ocr.hadError && !isEdited
    val isFocusFilter = state.ocrFilter == OcrScanFilter.FOCUS_FRAME

    val matchedContext = remember(displayedText, hasText, isEditing) {
        if (hasText && !isEditing) {
            OcrContextMatcher.match(displayedText)
        } else {
            null
        }
    }

    val (intelResult, isAnalyzingIntel) = rememberScannerIntelligenceResult(
        rawText = if (isEditing) null else displayedText,
        hadError = !isEditing && ocr.hadError,
        isEdited = isEdited,
        activeMapId = state.selectedMapId,
        activeMode = state.selectedMode,
    )

    val badgeText: String
    val badgeBg: Color
    val badgeBorder: Color
    val badgeContent: Color
    when {
        isEdited -> {
            badgeText = stringResource(R.string.scanner_ocr_badge_edited)
            badgeBg = TacticalPalette.amberTint
            badgeBorder = TacticalPalette.amberBorder
            badgeContent = ZonePulseColors.amber
        }

        isFrozen -> {
            badgeText = stringResource(R.string.scanner_ocr_badge_frozen)
            badgeBg = TacticalPalette.goldTint
            badgeBorder = TacticalPalette.goldBorder
            badgeContent = ZonePulseColors.gold
        }

        ocr.hadError -> {
            badgeText = stringResource(R.string.scanner_ocr_badge_error)
            badgeBg = TacticalPalette.dangerTint
            badgeBorder = TacticalPalette.dangerBorder
            badgeContent = ZonePulseColors.danger
        }

        ocr.isStabilizing -> {
            badgeText = stringResource(R.string.scanner_ocr_badge_confirming)
            badgeBg = TacticalPalette.amberTint
            badgeBorder = TacticalPalette.amberBorder
            badgeContent = ZonePulseColors.amber
        }

        hasText -> {
            badgeText = stringResource(R.string.scanner_ocr_badge_candidate)
            badgeBg = TacticalPalette.goldTint
            badgeBorder = TacticalPalette.goldBorder
            badgeContent = ZonePulseColors.gold
        }

        isScanningFirstFrame -> {
            badgeText = stringResource(R.string.scanner_ocr_badge_scanning)
            badgeBg = TacticalPalette.signalTint
            badgeBorder = TacticalPalette.signalBorder
            badgeContent = ZonePulseColors.signal
        }

        cameraStatus == ScannerCameraStatus.Running || ocr.hasCompletedSample -> {
            badgeText = stringResource(R.string.scanner_ocr_badge_empty)
            badgeBg = ZonePulseColors.raised
            badgeBorder = ZonePulseColors.borderStrong
            badgeContent = ZonePulseColors.muted
        }

        else -> {
            badgeText = stringResource(R.string.scanner_ocr_badge_idle)
            badgeBg = ZonePulseColors.raised
            badgeBorder = ZonePulseColors.border
            badgeContent = ZonePulseColors.muted
        }
    }

    TacticalCard(
        borderColor = when {
            ocr.hadError && !isEdited -> TacticalPalette.dangerBorder
            hasText -> TacticalPalette.goldBorder
            ocr.isStabilizing -> TacticalPalette.amberBorder
            isScanningFirstFrame -> TacticalPalette.signalBorder
            else -> ZonePulseColors.border
        },
        bracketColor = when {
            ocr.hadError && !isEdited -> ZonePulseColors.danger.copy(alpha = 0.65f)
            hasText -> ZonePulseColors.gold.copy(alpha = 0.7f)
            ocr.isStabilizing -> ZonePulseColors.amber.copy(alpha = 0.65f)
            isScanningFirstFrame -> ZonePulseColors.signal.copy(alpha = 0.65f)
            else -> ZonePulseColors.borderStrong
        },
    ) {
        TacticalCardHeader(
            title = stringResource(R.string.scanner_ocr_kicker),
            titleColor = ZonePulseColors.amber,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                StatusPill(
                    text = badgeText,
                    containerColor = badgeBg,
                    borderColor = badgeBorder,
                    contentColor = badgeContent,
                    icon = if (ocr.hadError && !isEdited) Icons.Rounded.WarningAmber else Icons.Rounded.TextFields,
                )
                if (isFrozen || hasLiveText) {
                    Surface(
                        onClick = {
                            if (isFrozen) {
                                readoutLatch = OcrReadoutLatch()
                                editedText = null
                                isEditing = false
                            } else {
                                readoutLatch = readoutLatch.toggle(state.ocrCandidate)
                            }
                        },
                        shape = TacticalShapes.pill,
                        color = if (isFrozen) TacticalPalette.amberTint else ZonePulseColors.raised,
                        border = BorderStroke(
                            1.dp,
                            if (isFrozen) TacticalPalette.amberBorder else TacticalPalette.goldBorder,
                        ),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Icon(
                                imageVector = if (isFrozen) Icons.Rounded.LockOpen else Icons.Rounded.Lock,
                                contentDescription = stringResource(
                                    if (isFrozen) R.string.scanner_ocr_resume_action
                                    else R.string.scanner_ocr_hold_action,
                                ),
                                tint = if (isFrozen) ZonePulseColors.amber else ZonePulseColors.gold,
                                modifier = Modifier.size(13.dp),
                            )
                            Text(
                                text = stringResource(
                                    if (isFrozen) R.string.scanner_ocr_resume_short
                                    else R.string.scanner_ocr_hold_short,
                                ),
                                style = TacticalType.kicker.copy(fontSize = 10.sp),
                                color = if (isFrozen) ZonePulseColors.amber else ZonePulseColors.gold,
                            )
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Surface(
                onClick = onToggleOcrFilter,
                shape = TacticalShapes.pill,
                color = if (isFocusFilter) TacticalPalette.signalTint else ZonePulseColors.raised,
                border = BorderStroke(
                    1.dp,
                    if (isFocusFilter) TacticalPalette.signalBorder else ZonePulseColors.borderStrong,
                ),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    Icon(
                        imageVector = if (isFocusFilter) Icons.Rounded.CenterFocusStrong else Icons.Rounded.CropFree,
                        contentDescription = null,
                        tint = if (isFocusFilter) ZonePulseColors.signal else ZonePulseColors.muted,
                        modifier = Modifier.size(13.dp),
                    )
                    Text(
                        text = stringResource(
                            if (isFocusFilter) R.string.scanner_ocr_filter_focus
                            else R.string.scanner_ocr_filter_full,
                        ),
                        style = TacticalType.kicker.copy(fontSize = 10.sp),
                        color = if (isFocusFilter) ZonePulseColors.signal else ZonePulseColors.text,
                    )
                }
            }

            if ((hasText || isFrozen) && !isEditing) {
                Surface(
                    onClick = {
                        if (!isFrozen && hasLiveText) {
                            readoutLatch = readoutLatch.toggle(state.ocrCandidate)
                        }
                        draftText = displayedText.orEmpty()
                        isEditing = true
                    },
                    shape = TacticalShapes.pill,
                    color = ZonePulseColors.raised,
                    border = BorderStroke(1.dp, ZonePulseColors.borderStrong),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Edit,
                            contentDescription = null,
                            tint = ZonePulseColors.amber,
                            modifier = Modifier.size(13.dp),
                        )
                        Text(
                            text = stringResource(R.string.scanner_ocr_edit_action),
                            style = TacticalType.kicker.copy(fontSize = 10.sp),
                            color = ZonePulseColors.text,
                        )
                    }
                }
            }

            if (hasText && !isEditing) {
                Surface(
                    onClick = {
                        val clipboard = context.getSystemService(ClipboardManager::class.java)
                        clipboard?.setPrimaryClip(
                            ClipData.newPlainText("ZonePulse OCR", displayedText.orEmpty()),
                        )
                        copiedRecently = true
                    },
                    shape = TacticalShapes.pill,
                    color = if (copiedRecently) TacticalPalette.signalTint else ZonePulseColors.raised,
                    border = BorderStroke(
                        1.dp,
                        if (copiedRecently) TacticalPalette.signalBorder else ZonePulseColors.borderStrong,
                    ),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        Icon(
                            imageVector = if (copiedRecently) Icons.Rounded.Check else Icons.Rounded.ContentCopy,
                            contentDescription = null,
                            tint = if (copiedRecently) ZonePulseColors.signal else ZonePulseColors.muted,
                            modifier = Modifier.size(13.dp),
                        )
                        Text(
                            text = stringResource(
                                if (copiedRecently) R.string.scanner_ocr_copied_feedback
                                else R.string.scanner_ocr_copy_action,
                            ),
                            style = TacticalType.kicker.copy(fontSize = 10.sp),
                            color = if (copiedRecently) ZonePulseColors.signal else ZonePulseColors.text,
                        )
                    }
                }

                val currentSaveSignature = "${state.selectedMapId}|${state.selectedMode.name}|${displayedText.orEmpty().trim()}|${intelResult?.trustStatus?.name}"
                val isSavedCurrent = savedSignature == currentSaveSignature
                Surface(
                    onClick = {
                        if (!isSavedCurrent && !isAnalyzingIntel) {
                            val snapshot = buildHistoricalScanSnapshot(
                                rawText = displayedText.orEmpty(),
                                activeMapId = state.selectedMapId,
                                activeMode = state.selectedMode,
                                patchIdAtScan = state.gameContext.catalogPatchId,
                                intelResult = intelResult,
                            )
                            onSaveScanSnapshot(snapshot)
                            savedSignature = currentSaveSignature
                        } else if (isSavedCurrent) {
                            onOpenIntelSavedScans()
                        }
                    },
                    shape = TacticalShapes.pill,
                    color = if (isSavedCurrent) TrustSemanticColors.verifiedTint else BrandColors.primaryTint,
                    border = BorderStroke(
                        1.dp,
                        if (isSavedCurrent) TrustSemanticColors.verifiedBorder else BrandColors.primaryBorder,
                    ),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        Icon(
                            imageVector = if (isSavedCurrent) Icons.Rounded.Check else Icons.Rounded.BookmarkAdd,
                            contentDescription = null,
                            tint = if (isSavedCurrent) TrustSemanticColors.verifiedGreen else BrandColors.primary,
                            modifier = Modifier.size(13.dp),
                        )
                        Text(
                            text = stringResource(
                                if (isSavedCurrent) R.string.scanner_save_scan_saved
                                else R.string.scanner_save_scan_action,
                            ),
                            style = TacticalType.kicker.copy(fontSize = 10.sp),
                            color = if (isSavedCurrent) TrustSemanticColors.verifiedGreen else BrandColors.primary,
                        )
                    }
                }

                Surface(
                    onClick = {
                        performTacticalHaptic(haptic)
                        blueprintCheckRawText = displayedText.orEmpty()
                    },
                    shape = TacticalShapes.pill,
                    color = TacticalPalette.goldTint,
                    border = BorderStroke(1.dp, TacticalPalette.goldBorder),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Verified,
                            contentDescription = null,
                            tint = ZonePulseColors.gold,
                            modifier = Modifier.size(13.dp),
                        )
                        Text(
                            text = stringResource(R.string.scanner_blueprint_check_btn),
                            style = TacticalType.kicker.copy(fontSize = 10.sp),
                            color = ZonePulseColors.gold,
                        )
                    }
                }
            }

            if (!isEditing) {
                Surface(
                    onClick = {
                        performTacticalHaptic(haptic)
                        blueprintCheckRawText =
                            "Patriot XMR\nShadow Ops\nSO 898F 19\nBruen R12 Gen. 4\n50 Round Drum Mag\nVLK Trimmer"
                    },
                    shape = TacticalShapes.pill,
                    color = ZonePulseColors.raised,
                    border = BorderStroke(1.dp, TacticalPalette.amberBorder),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Inventory2,
                            contentDescription = null,
                            tint = ZonePulseColors.amber,
                            modifier = Modifier.size(13.dp),
                        )
                        Text(
                            text = stringResource(R.string.scanner_blueprint_demo_btn),
                            style = TacticalType.kicker.copy(fontSize = 10.sp),
                            color = ZonePulseColors.amber,
                        )
                    }
                }
            }

            if (state.scanHistory.isNotEmpty() && !isEditing) {
                Surface(
                    onClick = onOpenIntelSavedScans,
                    shape = TacticalShapes.pill,
                    color = ZonePulseColors.raised,
                    border = BorderStroke(1.dp, ZonePulseColors.borderStrong),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.History,
                            contentDescription = null,
                            tint = BrandColors.secondary,
                            modifier = Modifier.size(13.dp),
                        )
                        Text(
                            text = "${stringResource(R.string.scanner_open_saved_scans)} (${state.scanHistory.size})",
                            style = TacticalType.kicker.copy(fontSize = 10.sp),
                            color = ZonePulseColors.text,
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        Surface(
            shape = TacticalShapes.innerTile,
            color = ZonePulseColors.raised,
            border = BorderStroke(
                1.dp,
                when {
                    isEditing -> TacticalPalette.amberBorder
                    hasText -> TacticalPalette.goldBorder
                    ocr.isStabilizing -> TacticalPalette.amberBorder
                    else -> ZonePulseColors.border
                },
            ),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(TacticalSpacing.tilePadding),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                when {
                    isEditing -> {
                        OutlinedTextField(
                            value = draftText,
                            onValueChange = { draftText = it },
                            modifier = Modifier.fillMaxWidth(),
                            placeholder = {
                                Text(
                                    text = stringResource(R.string.scanner_ocr_edit_placeholder),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = ZonePulseColors.muted,
                                )
                            },
                            textStyle = TacticalType.telemetry.copy(
                                fontSize = 13.sp,
                                lineHeight = 19.sp,
                                color = ZonePulseColors.text,
                            ),
                            minLines = 2,
                            maxLines = 5,
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = ZonePulseColors.amber,
                                unfocusedBorderColor = ZonePulseColors.borderStrong,
                                cursorColor = ZonePulseColors.amber,
                            ),
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            OutlinedButton(
                                onClick = { isEditing = false },
                                modifier = Modifier
                                    .weight(1f)
                                    .height(40.dp),
                                shape = TacticalShapes.innerTile,
                                border = BorderStroke(1.dp, ZonePulseColors.borderStrong),
                                colors = ButtonDefaults.outlinedButtonColors(
                                    contentColor = ZonePulseColors.text,
                                ),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = null,
                                    modifier = Modifier.size(15.dp),
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = stringResource(R.string.scanner_ocr_cancel_edit),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            Button(
                                onClick = {
                                    val trimmed = draftText.trim()
                                    if (trimmed.isNotEmpty()) {
                                        editedText = trimmed
                                        isEditing = false
                                    }
                                },
                                enabled = draftText.isNotBlank(),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(40.dp),
                                shape = TacticalShapes.innerTile,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = ZonePulseColors.amber,
                                    contentColor = ZonePulseColors.background,
                                ),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Check,
                                    contentDescription = null,
                                    modifier = Modifier.size(15.dp),
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = stringResource(R.string.scanner_ocr_save_edit),
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }

                    ocr.hadError && !isEdited -> {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.WarningAmber,
                                contentDescription = null,
                                tint = ZonePulseColors.danger,
                                modifier = Modifier.size(17.dp),
                            )
                            Text(
                                text = stringResource(R.string.scanner_ocr_error_title),
                                style = MaterialTheme.typography.labelLarge,
                                color = ZonePulseColors.text,
                            )
                        }
                        Text(
                            text = stringResource(R.string.scanner_ocr_error_body),
                            style = MaterialTheme.typography.bodySmall,
                            color = ZonePulseColors.muted,
                            lineHeight = 18.sp,
                        )
                    }

                    ocr.isStabilizing && !isEdited -> {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.TextFields,
                                contentDescription = null,
                                tint = ZonePulseColors.amber,
                                modifier = Modifier.size(17.dp),
                            )
                            Text(
                                text = stringResource(R.string.scanner_ocr_confirming_title),
                                style = MaterialTheme.typography.labelLarge,
                                color = ZonePulseColors.text,
                            )
                        }
                        Text(
                            text = stringResource(R.string.scanner_ocr_confirming_body),
                            style = MaterialTheme.typography.bodySmall,
                            color = ZonePulseColors.muted,
                            lineHeight = 18.sp,
                        )
                        Text(
                            text = stringResource(R.string.scanner_ocr_confirming_hint),
                            style = TacticalType.telemetry.copy(fontSize = 11.sp),
                            color = ZonePulseColors.amber,
                        )
                    }

                    hasText -> {
                        Text(
                            text = displayedText.orEmpty(),
                            style = TacticalType.telemetry.copy(
                                fontSize = 13.sp,
                                lineHeight = 19.sp,
                            ),
                            color = ZonePulseColors.text,
                        )
                        Text(
                            text = stringResource(
                                if (isEdited) R.string.scanner_ocr_edited_note
                                else R.string.scanner_ocr_disclaimer,
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = if (isEdited) ZonePulseColors.amber else ZonePulseColors.gold,
                            lineHeight = 17.sp,
                        )

                        if (matchedContext != null) {
                            val modeMatches = matchedContext.suggestedMode == null ||
                                matchedContext.suggestedMode == state.selectedMode
                            val mapMatches = matchedContext.suggestedMap == null ||
                                matchedContext.suggestedMap.id == state.selectedMapId
                            val alreadyMatches = modeMatches && mapMatches

                            if (alreadyMatches) {
                                Surface(
                                    shape = TacticalShapes.pill,
                                    color = TacticalPalette.signalTint,
                                    border = BorderStroke(1.dp, TacticalPalette.signalBorder),
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Check,
                                            contentDescription = null,
                                            tint = ZonePulseColors.signal,
                                            modifier = Modifier.size(13.dp),
                                        )
                                        Text(
                                            text = stringResource(
                                                R.string.scanner_ocr_context_active,
                                                matchedContext.matchedLabel,
                                            ),
                                            style = TacticalType.telemetry.copy(fontSize = 11.sp),
                                            color = ZonePulseColors.signal,
                                        )
                                    }
                                }
                            } else {
                                Surface(
                                    shape = TacticalShapes.innerTile,
                                    color = ZonePulseColors.surface,
                                    border = BorderStroke(1.dp, TacticalPalette.amberBorder),
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 10.dp, vertical = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    ) {
                                        Column(
                                            modifier = Modifier.weight(1f),
                                            verticalArrangement = Arrangement.spacedBy(2.dp),
                                        ) {
                                            Text(
                                                text = stringResource(R.string.scanner_ocr_context_kicker),
                                                style = TacticalType.kicker.copy(fontSize = 10.sp),
                                                color = ZonePulseColors.amber,
                                            )
                                            Text(
                                                text = matchedContext.matchedLabel,
                                                style = MaterialTheme.typography.labelMedium,
                                                fontWeight = FontWeight.SemiBold,
                                                color = ZonePulseColors.text,
                                            )
                                        }
                                        Surface(
                                            onClick = {
                                                onApplyMatchedContext(
                                                    matchedContext.suggestedMode,
                                                    matchedContext.suggestedMap,
                                                )
                                            },
                                            shape = TacticalShapes.pill,
                                            color = TacticalPalette.amberTint,
                                            border = BorderStroke(1.dp, TacticalPalette.amberBorder),
                                        ) {
                                            Text(
                                                text = stringResource(R.string.scanner_ocr_context_apply),
                                                style = TacticalType.kicker.copy(fontSize = 10.sp),
                                                color = ZonePulseColors.amber,
                                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    isScanningFirstFrame -> {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.CenterFocusStrong,
                                contentDescription = null,
                                tint = ZonePulseColors.signal,
                                modifier = Modifier.size(17.dp),
                            )
                            Text(
                                text = stringResource(R.string.scanner_ocr_scanning_title),
                                style = MaterialTheme.typography.labelLarge,
                                color = ZonePulseColors.text,
                            )
                        }
                        Text(
                            text = stringResource(R.string.scanner_ocr_scanning_body),
                            style = MaterialTheme.typography.bodySmall,
                            color = ZonePulseColors.muted,
                            lineHeight = 18.sp,
                        )
                    }

                    cameraStatus == ScannerCameraStatus.Running || ocr.hasCompletedSample -> {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Info,
                                contentDescription = null,
                                tint = ZonePulseColors.amber,
                                modifier = Modifier.size(17.dp),
                            )
                            Text(
                                text = stringResource(R.string.scanner_ocr_empty_title),
                                style = MaterialTheme.typography.labelLarge,
                                color = ZonePulseColors.text,
                            )
                        }
                        Text(
                            text = stringResource(R.string.scanner_ocr_empty_body),
                            style = MaterialTheme.typography.bodySmall,
                            color = ZonePulseColors.muted,
                            lineHeight = 18.sp,
                        )
                        Text(
                            text = stringResource(R.string.scanner_ocr_empty_tips),
                            style = TacticalType.telemetry.copy(fontSize = 11.sp),
                            color = ZonePulseColors.amber,
                            lineHeight = 16.sp,
                        )
                    }

                    else -> {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Info,
                                contentDescription = null,
                                tint = ZonePulseColors.muted,
                                modifier = Modifier.size(17.dp),
                            )
                            Text(
                                text = stringResource(R.string.scanner_ocr_idle_title),
                                style = MaterialTheme.typography.labelLarge,
                                color = ZonePulseColors.text,
                            )
                        }
                        Text(
                            text = stringResource(R.string.scanner_ocr_idle_body),
                            style = MaterialTheme.typography.bodySmall,
                            color = ZonePulseColors.muted,
                            lineHeight = 18.sp,
                        )
                    }
                }
            }
        }

        if (!isEditing && (intelResult != null || isAnalyzingIntel)) {
            Spacer(modifier = Modifier.height(10.dp))
            ScannerIntelligenceSection(
                result = intelResult,
                isAnalyzing = isAnalyzingIntel,
                onOpenPoiOnMap = onOpenPoiOnMap,
                onOpenPoiInIntel = onOpenPoiInIntel,
            )
        }

        if (ocr.updatedAtLabel != null) {
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = stringResource(R.string.scanner_ocr_timestamp, ocr.updatedAtLabel),
                style = TacticalType.telemetry.copy(fontSize = 11.sp),
                color = ZonePulseColors.dim,
            )
        }

        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = stringResource(R.string.scanner_status_tts_note),
            style = MaterialTheme.typography.bodySmall,
            color = ZonePulseColors.dim,
            lineHeight = 17.sp,
        )
    }

    if (blueprintCheckRawText != null) {
        ScannerBlueprintCheckSheet(
            selectedMode = state.selectedMode,
            rawOcrText = blueprintCheckRawText.orEmpty(),
            onSaveBlueprint = onSaveBlueprint,
            onDismiss = { blueprintCheckRawText = null },
        )
    }
}

@Composable
private fun OpticalReticleOverlay(
    cameraStatus: ScannerCameraStatus,
    reticleStyle: ScannerReticleStyle,
    reticleColor: ScannerReticleColor,
    modifier: Modifier = Modifier,
) {
    val isRunning = cameraStatus == ScannerCameraStatus.Running
    val scanProgress: Float = if (isRunning) {
        val transition = rememberInfiniteTransition(label = "HudScanBeam")
        val value by transition.animateFloat(
            initialValue = 0.14f,
            targetValue = 0.86f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 2600, easing = LinearEasing),
                repeatMode = RepeatMode.Reverse,
            ),
            label = "HudScanBeamPos",
        )
        value
    } else {
        0f
    }

    val frameAccent = when (cameraStatus) {
        ScannerCameraStatus.Running -> ZonePulseColors.signal
        ScannerCameraStatus.CameraUnavailable -> ZonePulseColors.danger
        ScannerCameraStatus.PermissionDenied,
        ScannerCameraStatus.Idle,
        -> ZonePulseColors.amber
        ScannerCameraStatus.PausedOffTab -> ZonePulseColors.borderStrong
    }
    val resolvedReticleColor = if (cameraStatus == ScannerCameraStatus.PausedOffTab) {
        ZonePulseColors.borderStrong
    } else {
        reticleColor.resolveColor()
    }

    Canvas(modifier = modifier) {
        val framePadX = size.width * 0.14f
        val rectW = size.width - framePadX * 2f

        drawScannerReticleOverlay(
            reticleStyle = reticleStyle,
            frameColor = frameAccent,
            reticleColor = resolvedReticleColor,
            frameAlpha = if (isRunning) 0.50f else 0.28f,
        )

        if (isRunning) {
            val beamY = size.height * scanProgress
            drawLine(
                brush = Brush.horizontalGradient(
                    colors = listOf(
                        Color.Transparent,
                        ZonePulseColors.signal.copy(alpha = 0.65f),
                        ZonePulseColors.amber.copy(alpha = 0.75f),
                        ZonePulseColors.signal.copy(alpha = 0.65f),
                        Color.Transparent,
                    ),
                ),
                start = Offset(framePadX, beamY),
                end = Offset(framePadX + rectW, beamY),
                strokeWidth = 1.6.dp.toPx(),
            )
        }
    }
}

internal fun DrawScope.drawScannerReticleOverlay(
    reticleStyle: ScannerReticleStyle,
    frameColor: Color,
    reticleColor: Color = frameColor,
    frameAlpha: Float = 0.35f,
    reticleAlpha: Float = 1f,
) {
    val framePadX = size.width * 0.14f
    val framePadY = size.height * 0.22f
    val rectW = size.width - framePadX * 2f
    val rectH = size.height - framePadY * 2f

    drawRect(
        color = frameColor.copy(alpha = frameAlpha),
        topLeft = Offset(framePadX, framePadY),
        size = Size(rectW, rectH),
        style = Stroke(
            width = 1.2.dp.toPx(),
            pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 8f), 0f),
        ),
    )

    val right = framePadX + rectW
    val bottom = framePadY + rectH

    when (reticleStyle) {
        ScannerReticleStyle.CORNERS -> {
            val cornerLen = 14.dp.toPx()
            val stroke = 2.dp.toPx()
            val color = reticleColor.copy(alpha = reticleAlpha)
            drawLine(color, Offset(framePadX, framePadY), Offset(framePadX + cornerLen, framePadY), stroke, StrokeCap.Square)
            drawLine(color, Offset(framePadX, framePadY), Offset(framePadX, framePadY + cornerLen), stroke, StrokeCap.Square)
            drawLine(color, Offset(right - cornerLen, framePadY), Offset(right, framePadY), stroke, StrokeCap.Square)
            drawLine(color, Offset(right, framePadY), Offset(right, framePadY + cornerLen), stroke, StrokeCap.Square)
            drawLine(color, Offset(framePadX, bottom - cornerLen), Offset(framePadX, bottom), stroke, StrokeCap.Square)
            drawLine(color, Offset(framePadX, bottom), Offset(framePadX + cornerLen, bottom), stroke, StrokeCap.Square)
            drawLine(color, Offset(right - cornerLen, bottom), Offset(right, bottom), stroke, StrokeCap.Square)
            drawLine(color, Offset(right, bottom - cornerLen), Offset(right, bottom), stroke, StrokeCap.Square)
        }
        ScannerReticleStyle.CROSS -> {
            val cornerLen = 9.dp.toPx()
            val cornerStroke = 1.4.dp.toPx()
            val cornerColor = reticleColor.copy(alpha = reticleAlpha * 0.65f)
            drawLine(cornerColor, Offset(framePadX, framePadY), Offset(framePadX + cornerLen, framePadY), cornerStroke, StrokeCap.Square)
            drawLine(cornerColor, Offset(framePadX, framePadY), Offset(framePadX, framePadY + cornerLen), cornerStroke, StrokeCap.Square)
            drawLine(cornerColor, Offset(right - cornerLen, framePadY), Offset(right, framePadY), cornerStroke, StrokeCap.Square)
            drawLine(cornerColor, Offset(right, framePadY), Offset(right, framePadY + cornerLen), cornerStroke, StrokeCap.Square)
            drawLine(cornerColor, Offset(framePadX, bottom - cornerLen), Offset(framePadX, bottom), cornerStroke, StrokeCap.Square)
            drawLine(cornerColor, Offset(framePadX, bottom), Offset(framePadX + cornerLen, bottom), cornerStroke, StrokeCap.Square)
            drawLine(cornerColor, Offset(right - cornerLen, bottom), Offset(right, bottom), cornerStroke, StrokeCap.Square)
            drawLine(cornerColor, Offset(right, bottom - cornerLen), Offset(right, bottom), cornerStroke, StrokeCap.Square)

            val cx = size.width * 0.5f
            val cy = size.height * 0.5f
            val gap = 7.dp.toPx()
            val arm = 13.dp.toPx()
            val crossStroke = 1.8.dp.toPx()
            val crossColor = reticleColor.copy(alpha = reticleAlpha)
            drawLine(crossColor, Offset(cx - gap - arm, cy), Offset(cx - gap, cy), crossStroke, StrokeCap.Round)
            drawLine(crossColor, Offset(cx + gap, cy), Offset(cx + gap + arm, cy), crossStroke, StrokeCap.Round)
            drawLine(crossColor, Offset(cx, cy - gap - arm), Offset(cx, cy - gap), crossStroke, StrokeCap.Round)
            drawLine(crossColor, Offset(cx, cy + gap), Offset(cx, cy + gap + arm), crossStroke, StrokeCap.Round)
        }
        ScannerReticleStyle.DOT -> {
            val cornerLen = 9.dp.toPx()
            val cornerStroke = 1.4.dp.toPx()
            val cornerColor = reticleColor.copy(alpha = reticleAlpha * 0.65f)
            drawLine(cornerColor, Offset(framePadX, framePadY), Offset(framePadX + cornerLen, framePadY), cornerStroke, StrokeCap.Square)
            drawLine(cornerColor, Offset(framePadX, framePadY), Offset(framePadX, framePadY + cornerLen), cornerStroke, StrokeCap.Square)
            drawLine(cornerColor, Offset(right - cornerLen, framePadY), Offset(right, framePadY), cornerStroke, StrokeCap.Square)
            drawLine(cornerColor, Offset(right, framePadY), Offset(right, framePadY + cornerLen), cornerStroke, StrokeCap.Square)
            drawLine(cornerColor, Offset(framePadX, bottom - cornerLen), Offset(framePadX, bottom), cornerStroke, StrokeCap.Square)
            drawLine(cornerColor, Offset(framePadX, bottom), Offset(framePadX + cornerLen, bottom), cornerStroke, StrokeCap.Square)
            drawLine(cornerColor, Offset(right - cornerLen, bottom), Offset(right, bottom), cornerStroke, StrokeCap.Square)
            drawLine(cornerColor, Offset(right, bottom - cornerLen), Offset(right, bottom), cornerStroke, StrokeCap.Square)

            val cx = size.width * 0.5f
            val cy = size.height * 0.5f
            drawCircle(
                color = reticleColor.copy(alpha = reticleAlpha * 0.55f),
                radius = 9.dp.toPx(),
                center = Offset(cx, cy),
                style = Stroke(width = 1.2.dp.toPx()),
            )
            drawCircle(
                color = reticleColor.copy(alpha = reticleAlpha),
                radius = 2.8.dp.toPx(),
                center = Offset(cx, cy),
            )
        }
        ScannerReticleStyle.OFF -> Unit
    }
}

@Composable
private fun MatchModeOledHud(
    activeMap: GameMap,
    modeLabel: String,
    demoResult: com.zonepulse.app.scanner.DemoScanResult?,
    onExitMatchMode: () -> Unit,
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .padding(24.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(vertical = 16.dp),
            verticalArrangement = Arrangement.SpaceBetween,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(R.string.scanner_match_mode_title),
                    style = TacticalType.kicker.copy(fontSize = 14.sp),
                    color = BrandColors.primary,
                )
                StatusPill(
                    text = "${activeMap.name} • $modeLabel",
                    containerColor = Color(0xFF141C26),
                    borderColor = Color(0xFF242A38),
                    contentColor = ZonePulseColors.amber,
                )
            }

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                StatusPill(
                    text = if (demoResult != null) {
                        stringResource(R.string.scanner_demo_badge)
                    } else {
                        stringResource(R.string.scanner_match_hud_live_badge)
                    },
                    containerColor = TacticalPalette.signalTint,
                    borderColor = TacticalPalette.signalBorder,
                    contentColor = ZonePulseColors.signal,
                )
                Text(
                    text = demoResult?.weaponName ?: stringResource(R.string.scanner_match_hud_standby_title),
                    style = androidx.compose.ui.text.TextStyle(
                        fontSize = if (demoResult != null) 44.sp else 28.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                    ),
                    textAlign = TextAlign.Center,
                )
                Text(
                    text = "${demoResult?.sectorName ?: stringResource(R.string.scanner_match_hud_standby_sector)} // ${activeMap.name.uppercase()}",
                    style = TacticalType.telemetry.copy(fontSize = 20.sp),
                    color = ZonePulseColors.amber,
                    textAlign = TextAlign.Center,
                )
                Text(
                    text = demoResult?.recommendation ?: stringResource(R.string.scanner_match_hud_standby_hint),
                    style = MaterialTheme.typography.bodyLarge,
                    color = ZonePulseColors.signal,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(horizontal = 16.dp),
                )
            }

            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Button(
                    onClick = onExitMatchMode,
                    shape = TacticalShapes.pill,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = TrustSemanticColors.revokedRed,
                        contentColor = Color.White,
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp),
                ) {
                    Text(
                        text = stringResource(R.string.scanner_match_mode_exit),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
        }
    }
}

@Composable
private fun ScannerDemoSimulationCard(
    activeMapName: String,
    demoStepIndex: Int,
    isDemoRunning: Boolean,
    isDemoCompleted: Boolean,
    onOpenMatchMode: () -> Unit,
    onCloseDemo: () -> Unit,
) {
    val steps = remember(activeMapName) { ScannerDemoScenario.stepsForMap(activeMapName) }
    val currentStep = steps.firstOrNull { it.stepIndex == demoStepIndex } ?: steps.first()
    val result = remember { ScannerDemoScenario.getFinalResult() }

    Surface(
        shape = TacticalShapes.innerTile,
        color = ZonePulseColors.raised,
        border = BorderStroke(
            1.dp,
            if (isDemoCompleted) TacticalPalette.signalBorder else TacticalPalette.amberBorder,
        ),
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
                StatusPill(
                    text = stringResource(
                        if (isDemoRunning) R.string.scanner_demo_running_badge
                        else R.string.scanner_demo_badge,
                    ),
                    containerColor = if (isDemoCompleted) TacticalPalette.signalTint else TacticalPalette.amberTint,
                    borderColor = if (isDemoCompleted) TacticalPalette.signalBorder else TacticalPalette.amberBorder,
                    contentColor = if (isDemoCompleted) ZonePulseColors.signal else ZonePulseColors.amber,
                )
                Text(
                    text = stringResource(
                        R.string.scanner_demo_step_label,
                        currentStep.stepIndex,
                        currentStep.title,
                    ),
                    style = TacticalType.kicker.copy(fontSize = 10.sp),
                    color = ZonePulseColors.muted,
                )
            }

            Text(
                text = currentStep.readoutText,
                style = TacticalType.telemetry.copy(fontSize = 11.5.sp),
                color = ZonePulseColors.text,
            )

            if (isDemoCompleted) {
                Text(
                    text = "${result.weaponName} · ${result.sectorName} // ${activeMapName.uppercase()} · META ${result.metaScore}",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = ZonePulseColors.signal,
                )
                Text(
                    text = result.recommendation,
                    style = MaterialTheme.typography.bodySmall,
                    color = ZonePulseColors.muted,
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    FilledTonalButton(
                        onClick = onOpenMatchMode,
                        modifier = Modifier.weight(1f),
                        shape = TacticalShapes.innerTile,
                        colors = ButtonDefaults.filledTonalButtonColors(
                            containerColor = BrandColors.primaryTint,
                            contentColor = BrandColors.primary,
                        ),
                    ) {
                        Text(
                            text = stringResource(R.string.scanner_demo_to_match_btn),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    OutlinedButton(
                        onClick = onCloseDemo,
                        shape = TacticalShapes.innerTile,
                        border = BorderStroke(1.dp, ZonePulseColors.borderStrong),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = ZonePulseColors.muted),
                    ) {
                        Text(
                            text = stringResource(R.string.scanner_demo_close_btn),
                            style = MaterialTheme.typography.labelMedium,
                            maxLines = 1,
                        )
                    }
                }
            }
        }
    }
}

@Preview(showBackground = true, backgroundColor = 0xFF090A0D)
@Composable
private fun ScannerScreenPreview() {
    ZonePulseTheme {
        ScannerScreen(
            state = CompanionUiState(),
            onStartScanner = {},
            onStopScanner = {},
            onRetryPermission = {},
            onOpenAppSettings = {},
            onRetryCamera = {},
            onOpenMapPicker = {},
            onOpenMapTab = {},
            onOpenArsenalTab = {},
        )
    }
}
