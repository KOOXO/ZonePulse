package com.zonepulse.app.ui.map

import android.content.ClipData
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.NoteAdd
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AddLocationAlt
import androidx.compose.material.icons.rounded.CenterFocusStrong
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Place
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Straighten
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.ClipEntry
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zonepulse.app.R
import com.zonepulse.app.data.knowledge.GeometryShapeType
import com.zonepulse.app.data.knowledge.GeometryValidator
import com.zonepulse.app.data.knowledge.KnowledgeDataOrigin
import com.zonepulse.app.data.knowledge.MapZoneRecord
import com.zonepulse.app.data.knowledge.PoiCategory
import com.zonepulse.app.data.knowledge.PoiRecord
import com.zonepulse.app.data.map.MapGeometryPackage
import com.zonepulse.app.data.map.MapLayerKey
import com.zonepulse.app.data.map.MapVectorFeature
import com.zonepulse.app.ui.components.DataOriginBadge
import com.zonepulse.app.ui.theme.BrandColors
import com.zonepulse.app.ui.theme.TacticalShapes
import com.zonepulse.app.ui.theme.TacticalType
import com.zonepulse.app.ui.theme.TrustSemanticColors
import com.zonepulse.app.ui.theme.ZonePulseColors
import kotlin.math.roundToInt
import kotlinx.coroutines.launch

@Composable
internal fun InteractiveMapCanvas(
    geometryPackage: MapGeometryPackage,
    layerKey: MapLayerKey = geometryPackage.layerKey(),
    positionedPois: List<PoiRecord>,
    zones: List<MapZoneRecord>,
    showSectorGrid: Boolean = true,
    selectedPoiId: String?,
    isPinPlacementMode: Boolean,
    onTogglePinPlacementMode: () -> Unit,
    onSelectPoi: (PoiRecord) -> Unit,
    onCreatePinAtCoordinates: (normalizedX: Double, normalizedY: Double, sector: String) -> Unit,
    modifier: Modifier = Modifier,
    highlightedSector: String? = null,
    onClearSelection: (() -> Unit)? = null,
    onDeletePin: ((PoiRecord) -> Unit)? = null,
    onAddNote: ((PoiRecord) -> Unit)? = null,
    onOpenIntel: ((PoiRecord) -> Unit)? = null,
    onShowMessage: ((String) -> Unit)? = null,
) {
    val clipboard = LocalClipboard.current
    val resources = LocalResources.current
    val scope = rememberCoroutineScope()
    // Rendering entry-point provenance gate (fail-closed)
    val renderable = remember(geometryPackage) {
        geometryPackage.toRenderableOrGridFallback()
    }
    val columns = renderable.calibration.gridColumns.coerceIn(1, 26)
    val rows = renderable.calibration.gridRows.coerceAtLeast(1)
    val aspectRatio = renderable.calibration.aspectRatio.toFloat().coerceIn(0.65f, 1.6f)
    val showSectorLabels = shouldRenderGridSectorLabels(renderable)

    var zoomScale by remember(layerKey) { mutableFloatStateOf(MapViewportTransform.MIN_ZOOM) }
    var panOffset by remember(layerKey) { mutableStateOf(Offset.Zero) }
    var canvasSize by remember { mutableStateOf(IntSize.Zero) }

    var isMeasureMode by remember(layerKey) { mutableStateOf(false) }
    var measurePointA by remember(layerKey) { mutableStateOf<Pair<Double, Double>?>(null) }
    var measurePointB by remember(layerKey) { mutableStateOf<Pair<Double, Double>?>(null) }

    val selectedPoi = remember(positionedPois, selectedPoiId) {
        positionedPois.firstOrNull { it.id == selectedPoiId }
    }

    val viewportTransform = remember(
        canvasSize,
        zoomScale,
        panOffset,
        renderable.calibration.contentBounds,
    ) {
        MapViewportTransform(
            canvasWidth = canvasSize.width.toFloat(),
            canvasHeight = canvasSize.height.toFloat(),
            zoomScale = zoomScale,
            panOffsetX = panOffset.x,
            panOffsetY = panOffset.y,
            contentBounds = renderable.calibration.contentBounds,
        )
    }
    val currentViewportTransform by rememberUpdatedState(viewportTransform)
    val currentIsPinPlacementMode by rememberUpdatedState(isPinPlacementMode)
    val currentIsMeasureMode by rememberUpdatedState(isMeasureMode)
    val currentShowSectorLabels by rememberUpdatedState(showSectorLabels)
    val currentColumns by rememberUpdatedState(columns)
    val currentRows by rememberUpdatedState(rows)
    val currentOnCreatePinAtCoordinates by rememberUpdatedState(onCreatePinAtCoordinates)
    val currentZoomScale by rememberUpdatedState(zoomScale)
    val currentPanOffset by rememberUpdatedState(panOffset)
    val currentCanvasSize by rememberUpdatedState(canvasSize)

    fun clampPan(rawPan: Offset, scale: Float, size: IntSize): Offset {
        val clamped = MapViewportTransform(
            canvasWidth = size.width.toFloat(),
            canvasHeight = size.height.toFloat(),
            zoomScale = scale,
            contentBounds = renderable.calibration.contentBounds,
        ).clampPan(rawPan.x, rawPan.y)
        return Offset(clamped.x, clamped.y)
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        // Full-width provenance gate notice (never squeezed next to toolbar controls)
        Surface(
            shape = TacticalShapes.innerTile,
            color = if (renderable.isGridOnlyFallback) {
                TrustSemanticColors.unknownTint
            } else {
                TrustSemanticColors.verifiedTint
            },
            border = BorderStroke(
                1.dp,
                if (renderable.isGridOnlyFallback) {
                    TrustSemanticColors.unknownBorder
                } else {
                    TrustSemanticColors.verifiedBorder
                },
            ),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(
                text = stringResource(
                    if (renderable.isGridOnlyFallback) {
                        R.string.map_grid_provenance_badge
                    } else {
                        R.string.map_grid_provenance_approved
                    },
                ),
                style = TacticalType.kicker.copy(fontSize = 9.5.sp),
                color = if (renderable.isGridOnlyFallback) {
                    TrustSemanticColors.unknownGray
                } else {
                    TrustSemanticColors.verifiedGreen
                },
                maxLines = 2,
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            )
        }

        // Toolbar Controls
        @OptIn(ExperimentalLayoutApi::class)
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            // Distance Measure Toggle Chip
            Surface(
                modifier = Modifier.testTag("map_measure_toggle"),
                onClick = {
                    isMeasureMode = !isMeasureMode
                    if (!isMeasureMode) {
                        measurePointA = null
                        measurePointB = null
                    }
                },
                shape = TacticalShapes.pill,
                color = if (isMeasureMode) {
                    BrandColors.secondary.copy(alpha = 0.2f)
                } else {
                    ZonePulseColors.raised
                },
                border = BorderStroke(
                    1.dp,
                    if (isMeasureMode) {
                        BrandColors.secondary
                    } else {
                        ZonePulseColors.borderStrong
                    },
                ),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Straighten,
                        contentDescription = null,
                        tint = if (isMeasureMode) BrandColors.secondary else ZonePulseColors.muted,
                        modifier = Modifier.size(14.dp),
                    )
                    Text(
                        text = stringResource(
                            if (isMeasureMode) {
                                R.string.map_grid_measure_mode_on
                            } else {
                                R.string.map_grid_measure_mode_off
                            },
                        ),
                        style = TacticalType.kicker.copy(fontSize = 10.sp),
                        color = if (isMeasureMode) BrandColors.secondary else ZonePulseColors.text,
                        maxLines = 1,
                    )
                }
            }

            // Pin Placement Mode Chip
            Surface(
                onClick = onTogglePinPlacementMode,
                shape = TacticalShapes.pill,
                color = if (isPinPlacementMode) {
                    TrustSemanticColors.observationTint
                } else {
                    ZonePulseColors.raised
                },
                border = BorderStroke(
                    1.dp,
                    if (isPinPlacementMode) {
                        TrustSemanticColors.observationBorder
                    } else {
                        ZonePulseColors.borderStrong
                    },
                ),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AddLocationAlt,
                        contentDescription = null,
                        tint = if (isPinPlacementMode) {
                            TrustSemanticColors.observationGold
                        } else {
                            BrandColors.primary
                        },
                        modifier = Modifier.size(14.dp),
                    )
                    Text(
                        text = stringResource(
                            if (isPinPlacementMode) {
                                R.string.map_grid_pin_mode_on
                            } else {
                                R.string.map_grid_pin_mode_off
                            },
                        ),
                        style = TacticalType.kicker.copy(fontSize = 10.sp),
                        color = if (isPinPlacementMode) {
                            TrustSemanticColors.observationGold
                        } else {
                            ZonePulseColors.text
                        },
                        maxLines = 1,
                    )
                }
            }
        }

        // Interactive Calibrated Grid Viewport
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(aspectRatio),
            shape = TacticalShapes.viewfinder,
            color = Color(0xFF070A0F),
            border = BorderStroke(
                1.dp,
                if (isPinPlacementMode) TrustSemanticColors.observationBorder else BrandColors.primaryBorder,
            ),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clip(TacticalShapes.viewfinder)
                    .clipToBounds()
                    .testTag("map_canvas_viewport")
                    .onSizeChanged { size ->
                        canvasSize = size
                        panOffset = clampPan(panOffset, zoomScale, size)
                    }
                    .pointerInput(layerKey) {
                        detectTapGestures(
                            onTap = { tap ->
                                val point = currentViewportTransform.canvasToNormalized(tap.x, tap.y)
                                    ?: return@detectTapGestures
                                val coords = point.x to point.y

                                if (currentIsMeasureMode) {
                                    if (measurePointA == null || measurePointB != null) {
                                        measurePointA = coords
                                        measurePointB = null
                                    } else {
                                        measurePointB = coords
                                    }
                                } else if (currentIsPinPlacementMode) {
                                    val sector = computePinSector(
                                        normalizedX = point.x,
                                        normalizedY = point.y,
                                        columns = currentColumns,
                                        rows = currentRows,
                                        showSectorLabels = currentShowSectorLabels,
                                    )
                                    currentOnCreatePinAtCoordinates(point.x, point.y, sector)
                                }
                            },
                            onLongPress = { tap ->
                                val point = currentViewportTransform.canvasToNormalized(tap.x, tap.y)
                                    ?: return@detectTapGestures
                                val sector = computePinSector(
                                    normalizedX = point.x,
                                    normalizedY = point.y,
                                    columns = currentColumns,
                                    rows = currentRows,
                                    showSectorLabels = currentShowSectorLabels,
                                )
                                currentOnCreatePinAtCoordinates(point.x, point.y, sector)
                            },
                        )
                    },
            ) {
                // Main Interactive Canvas
                Canvas(
                    modifier = Modifier
                        .fillMaxSize()
                        .pointerInput(layerKey) {
                            detectTransformGestures { _, pan, zoom, _ ->
                                val nextScale = (currentZoomScale * zoom).coerceIn(
                                    MapViewportTransform.MIN_ZOOM,
                                    MapViewportTransform.MAX_ZOOM,
                                )
                                val nextPan = clampPan(currentPanOffset + pan, nextScale, currentCanvasSize)
                                zoomScale = nextScale
                                panOffset = nextPan
                            }
                        },
                ) {
                    val activeTransform = if (viewportTransform.isValid) {
                        viewportTransform
                    } else {
                        MapViewportTransform(
                            canvasWidth = size.width,
                            canvasHeight = size.height,
                            zoomScale = zoomScale,
                            panOffsetX = panOffset.x,
                            panOffsetY = panOffset.y,
                            contentBounds = renderable.calibration.contentBounds,
                        )
                    }
                    val contentWidthPx = size.width * renderable.calibration.contentBounds.width.toFloat()
                    fun toScreen(nx: Double, ny: Double): Offset {
                        val pt = activeTransform.normalizedToCanvas(nx, ny) ?: return Offset.Zero
                        return Offset(pt.x, pt.y)
                    }

                    if (showSectorGrid) {
                        val minorLine = Color.White.copy(alpha = 0.14f)
                        val majorLine = BrandColors.primary.copy(alpha = 0.28f)
                        for (c in 0..columns) {
                            val nx = c.toDouble() / columns.toDouble()
                            val start = toScreen(nx, 0.0)
                            val end = toScreen(nx, 1.0)
                            drawLine(
                                color = if (c == 0 || c == columns) majorLine else minorLine,
                                start = start,
                                end = end,
                                strokeWidth = if (c == 0 || c == columns) 1.5.dp.toPx() else 1.dp.toPx(),
                            )
                        }
                        for (r in 0..rows) {
                            val ny = r.toDouble() / rows.toDouble()
                            val start = toScreen(0.0, ny)
                            val end = toScreen(1.0, ny)
                            drawLine(
                                color = if (r == 0 || r == rows) majorLine else minorLine,
                                start = start,
                                end = end,
                                strokeWidth = if (r == 0 || r == rows) 1.5.dp.toPx() else 1.dp.toPx(),
                            )
                        }
                    }

                    // 2. Sector Highlight Frame (if sector selected/filtered)
                    highlightedSector?.let { sectorStr ->
                        val bounds = computeSectorBounds(sectorStr, columns, rows)
                        if (bounds != null) {
                            val (xRange, yRange) = bounds
                            val pStart = toScreen(xRange.first, yRange.first)
                            val pEnd = toScreen(xRange.second, yRange.second)
                            val left = minOf(pStart.x, pEnd.x)
                            val top = minOf(pStart.y, pEnd.y)
                            val widthPx = kotlin.math.abs(pEnd.x - pStart.x)
                            val heightPx = kotlin.math.abs(pEnd.y - pStart.y)

                            drawRect(
                                color = BrandColors.primary.copy(alpha = 0.16f),
                                topLeft = Offset(left, top),
                                size = Size(widthPx, heightPx),
                            )
                            drawRect(
                                color = BrandColors.primary,
                                topLeft = Offset(left, top),
                                size = Size(widthPx, heightPx),
                                style = Stroke(width = 2.dp.toPx()),
                            )
                        }
                    }

                    // 3. Approved vector layers
                    if (!renderable.isGridOnlyFallback) {
                        renderable.vectorLayers.forEach { vLayer ->
                            vLayer.features.forEach { feature ->
                                when (feature) {
                                    is MapVectorFeature.PolygonFeature -> {
                                        if (GeometryValidator.validatePolygon(feature.points).isValid) {
                                            val path = Path().apply {
                                                feature.points.forEachIndexed { idx, pt ->
                                                    val p = toScreen(pt.x, pt.y)
                                                    if (idx == 0) moveTo(p.x, p.y) else lineTo(p.x, p.y)
                                                }
                                                close()
                                            }
                                            drawPath(path, color = BrandColors.primary.copy(alpha = 0.10f))
                                            drawPath(path, color = BrandColors.primary.copy(alpha = 0.55f), style = Stroke(1.5.dp.toPx()))
                                        }
                                    }
                                    is MapVectorFeature.PolylineFeature -> {
                                        if (GeometryValidator.validatePolyline(feature.points).isValid) {
                                            val path = Path().apply {
                                                feature.points.forEachIndexed { idx, pt ->
                                                    val p = toScreen(pt.x, pt.y)
                                                    if (idx == 0) moveTo(p.x, p.y) else lineTo(p.x, p.y)
                                                }
                                            }
                                            drawPath(path, color = BrandColors.secondary.copy(alpha = 0.7f), style = Stroke(2.dp.toPx()))
                                        }
                                    }
                                    is MapVectorFeature.CircleFeature -> {
                                        if (GeometryValidator.validateCircle(
                                                feature.centerX,
                                                feature.centerY,
                                                feature.radius,
                                                renderable.calibration.aspectRatio,
                                            ).isValid
                                        ) {
                                            val c = toScreen(feature.centerX, feature.centerY)
                                            val rPx = (feature.radius.toFloat() * contentWidthPx) * zoomScale
                                            drawCircle(color = BrandColors.primary.copy(alpha = 0.12f), radius = rPx, center = c)
                                            drawCircle(color = BrandColors.primary.copy(alpha = 0.6f), radius = rPx, center = c, style = Stroke(1.5.dp.toPx()))
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // 4. Knowledge Engine MapZones
                    zones.forEach { zone ->
                        val zoneColor = TrustSemanticColors.forDataOrigin(zone.dataOrigin).contentColor
                        when (zone.shapeType) {
                            GeometryShapeType.POLYGON -> {
                                if (GeometryValidator.validatePolygon(zone.points).isValid) {
                                    val path = Path().apply {
                                        zone.points.forEachIndexed { idx, pt ->
                                            val p = toScreen(pt.x, pt.y)
                                            if (idx == 0) moveTo(p.x, p.y) else lineTo(p.x, p.y)
                                        }
                                        close()
                                    }
                                    drawPath(path, color = zoneColor.copy(alpha = 0.16f))
                                    drawPath(path, color = zoneColor.copy(alpha = 0.85f), style = Stroke(1.8.dp.toPx()))
                                }
                            }
                            GeometryShapeType.POLYLINE -> {
                                if (GeometryValidator.validatePolyline(zone.points).isValid) {
                                    val path = Path().apply {
                                        zone.points.forEachIndexed { idx, pt ->
                                            val p = toScreen(pt.x, pt.y)
                                            if (idx == 0) moveTo(p.x, p.y) else lineTo(p.x, p.y)
                                        }
                                    }
                                    drawPath(path, color = zoneColor.copy(alpha = 0.85f), style = Stroke(2.2.dp.toPx()))
                                }
                            }
                            GeometryShapeType.CIRCLE -> {
                                val cx = zone.centerX
                                val cy = zone.centerY
                                val r = zone.radius
                                if (cx != null && cy != null && r != null &&
                                    GeometryValidator.validateCircle(cx, cy, r, renderable.calibration.aspectRatio).isValid
                                ) {
                                    val center = toScreen(cx, cy)
                                    val rPx = (r.toFloat() * contentWidthPx) * zoomScale
                                    drawCircle(color = zoneColor.copy(alpha = 0.16f), radius = rPx, center = center)
                                    drawCircle(color = zoneColor.copy(alpha = 0.85f), radius = rPx, center = center, style = Stroke(1.8.dp.toPx()))
                                }
                            }
                        }
                    }

                    // 5. Distance Measurement Layer
                    if (measurePointA != null) {
                        val pA = toScreen(measurePointA!!.first, measurePointA!!.second)
                        drawCircle(color = BrandColors.secondary, radius = 6.dp.toPx(), center = pA)

                        if (measurePointB != null) {
                            val pB = toScreen(measurePointB!!.first, measurePointB!!.second)
                            drawCircle(color = BrandColors.secondary, radius = 6.dp.toPx(), center = pB)
                            drawLine(
                                color = BrandColors.secondary,
                                start = pA,
                                end = pB,
                                strokeWidth = 2.5.dp.toPx(),
                                pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 10f), 0f),
                            )
                        }
                    }
                }

                // Sector Header Labels (rendered only for verified/approved grid calibration)
                if (showSectorGrid && showSectorLabels && viewportTransform.isValid) {
                    val density = LocalDensity.current
                    for (c in 0 until columns) {
                        val nx = (c + 0.5) / columns.toDouble()
                        val pt = viewportTransform.normalizedToCanvas(nx, 0.0) ?: continue
                        val label = ('A'.code + c).toChar().toString()
                        Text(
                            text = label,
                            style = TacticalType.telemetry.copy(fontSize = 9.sp, fontWeight = FontWeight.Bold),
                            color = BrandColors.primary.copy(alpha = 0.72f),
                            modifier = Modifier
                                .testTag("map_sector_col_label_$label")
                                .offset {
                                    IntOffset(
                                        x = (pt.x - with(density) { 4.dp.toPx() }).roundToInt(),
                                        y = with(density) { 3.dp.toPx() }.roundToInt(),
                                    )
                                },
                        )
                    }
                    for (r in 0 until rows) {
                        val ny = (r + 0.5) / rows.toDouble()
                        val pt = viewportTransform.normalizedToCanvas(0.0, ny) ?: continue
                        val label = (r + 1).toString()
                        Text(
                            text = label,
                            style = TacticalType.telemetry.copy(fontSize = 9.sp, fontWeight = FontWeight.Bold),
                            color = BrandColors.primary.copy(alpha = 0.72f),
                            modifier = Modifier
                                .testTag("map_sector_row_label_$label")
                                .offset {
                                    IntOffset(
                                        x = with(density) { 4.dp.toPx() }.roundToInt(),
                                        y = (pt.y - with(density) { 6.dp.toPx() }).roundToInt(),
                                    )
                                },
                        )
                    }
                }

                // Positioned POI markers (strictly decoupled from showSectorGrid, single flat loop)
                if (viewportTransform.isValid) {
                    val density = LocalDensity.current
                    val markerSizePx = with(density) { 30.dp.toPx() }
                    positionedPois.forEach { poi ->
                        val nx = poi.normalizedX ?: return@forEach
                        val ny = poi.normalizedY ?: return@forEach
                        val pt = viewportTransform.normalizedToCanvas(nx, ny) ?: return@forEach
                        val isSelected = poi.id == selectedPoiId
                        val semanticStyle = TrustSemanticColors.forDataOrigin(poi.dataOrigin)
                        val markerIcon = when (poi.category) {
                            PoiCategory.BUNKER,
                            PoiCategory.ACCESS_SYSTEM,
                            PoiCategory.KEYCARD_DOOR,
                            PoiCategory.SECRET_ROOM,
                            -> Icons.Rounded.Lock
                            else -> Icons.Rounded.Place
                        }

                        Surface(
                            onClick = { onSelectPoi(poi) },
                            shape = CircleShape,
                            color = if (isSelected) semanticStyle.contentColor else ZonePulseColors.surface,
                            border = BorderStroke(
                                width = if (isSelected) 2.5.dp else 1.5.dp,
                                color = if (isSelected) ZonePulseColors.text else semanticStyle.contentColor,
                            ),
                            modifier = Modifier
                                .size(30.dp)
                                .testTag("map_poi_marker_${poi.id}")
                                .offset {
                                    IntOffset(
                                        x = (pt.x - markerSizePx / 2f).roundToInt(),
                                        y = (pt.y - markerSizePx / 2f).roundToInt(),
                                    )
                                },
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = markerIcon,
                                    contentDescription = poi.name,
                                    tint = if (isSelected) ZonePulseColors.background else semanticStyle.contentColor,
                                    modifier = Modifier.size(16.dp),
                                )
                            }
                        }
                    }
                }

                // Measurement HUD Overlay Badge (Top-Center)
                if (measurePointA != null && measurePointB != null) {
                    val widthMeters = renderable.calibration.worldWidthMeters ?: DEFAULT_GRID_SCALE_METERS
                    val heightMeters = renderable.calibration.worldHeightMeters ?: widthMeters
                    val (distM, bearingDeg) = computeTacticalDistanceAndBearing(
                        fromX = measurePointA!!.first,
                        fromY = measurePointA!!.second,
                        toX = measurePointB!!.first,
                        toY = measurePointB!!.second,
                        gridScaleMeters = widthMeters,
                        worldHeightMeters = heightMeters,
                    )
                    Surface(
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .padding(top = 8.dp),
                        shape = TacticalShapes.pill,
                        color = ZonePulseColors.surface.copy(alpha = 0.92f),
                        border = BorderStroke(1.dp, BrandColors.secondary),
                    ) {
                        Text(
                            text = stringResource(R.string.map_grid_measure_hud, distM.toInt(), bearingDeg),
                            style = TacticalType.telemetry.copy(fontSize = 10.5.sp, fontWeight = FontWeight.Bold),
                            color = BrandColors.secondary,
                            modifier = Modifier
                                .padding(horizontal = 10.dp, vertical = 4.dp)
                                .testTag("map_measure_hud"),
                        )
                    }
                }

                // Bottom-right Zoom & Reset Controls
                Surface(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(8.dp),
                    shape = TacticalShapes.innerTile,
                    color = ZonePulseColors.surface.copy(alpha = 0.92f),
                    border = BorderStroke(1.dp, ZonePulseColors.borderStrong),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        IconButton(
                            onClick = {
                                val next = (zoomScale - 0.5f).coerceIn(
                                    MapViewportTransform.MIN_ZOOM,
                                    MapViewportTransform.MAX_ZOOM,
                                )
                                zoomScale = next
                                panOffset = clampPan(panOffset, next, canvasSize)
                            },
                            modifier = Modifier.size(32.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Remove,
                                contentDescription = stringResource(R.string.map_grid_zoom_out),
                                tint = ZonePulseColors.text,
                                modifier = Modifier.size(16.dp),
                            )
                        }
                        Text(
                            text = String.format(java.util.Locale.US, "%.1fx", zoomScale),
                            style = TacticalType.telemetry.copy(fontSize = 10.5.sp),
                            color = BrandColors.primary,
                            modifier = Modifier
                                .padding(horizontal = 4.dp)
                                .testTag("map_zoom_level"),
                        )
                        IconButton(
                            onClick = {
                                val next = (zoomScale + 0.5f).coerceIn(
                                    MapViewportTransform.MIN_ZOOM,
                                    MapViewportTransform.MAX_ZOOM,
                                )
                                zoomScale = next
                                panOffset = clampPan(panOffset, next, canvasSize)
                            },
                            modifier = Modifier.size(32.dp).testTag("map_zoom_in"),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Add,
                                contentDescription = stringResource(R.string.map_grid_zoom_in),
                                tint = ZonePulseColors.text,
                                modifier = Modifier.size(16.dp),
                            )
                        }
                        IconButton(
                            onClick = {
                                zoomScale = 1f
                                panOffset = Offset.Zero
                            },
                            modifier = Modifier.size(32.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.CenterFocusStrong,
                                contentDescription = stringResource(R.string.map_grid_zoom_reset),
                                tint = BrandColors.secondary,
                                modifier = Modifier.size(15.dp),
                            )
                        }
                    }
                }
            }
        }

        // Tactical Selected POI Quick Bar Overlay
        if (selectedPoi != null) {
            Surface(
                shape = TacticalShapes.innerTile,
                color = ZonePulseColors.surface,
                border = BorderStroke(1.dp, BrandColors.primaryBorder),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f),
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = TrustSemanticColors.forDataOrigin(selectedPoi.dataOrigin).contentColor.copy(alpha = 0.2f),
                                modifier = Modifier.size(28.dp),
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = when (selectedPoi.category) {
                                            PoiCategory.BUNKER,
                                            PoiCategory.ACCESS_SYSTEM,
                                            PoiCategory.KEYCARD_DOOR,
                                            PoiCategory.SECRET_ROOM,
                                            -> Icons.Rounded.Lock
                                            else -> Icons.Rounded.Place
                                        },
                                        contentDescription = null,
                                        tint = TrustSemanticColors.forDataOrigin(selectedPoi.dataOrigin).contentColor,
                                        modifier = Modifier.size(16.dp),
                                    )
                                }
                            }
                            Column {
                                val xPct = String.format(java.util.Locale.US, "%.1f", (selectedPoi.normalizedX ?: 0.0) * 100)
                                val yPct = String.format(java.util.Locale.US, "%.1f", (selectedPoi.normalizedY ?: 0.0) * 100)
                                Text(
                                    text = selectedPoi.name,
                                    style = TacticalType.hudTitle.copy(fontSize = 13.sp),
                                    color = ZonePulseColors.text,
                                )
                                Text(
                                    text = stringResource(
                                        R.string.map_poi_sector_coords_line,
                                        selectedPoi.sector,
                                        xPct,
                                        yPct,
                                    ),
                                    style = TacticalType.telemetry.copy(fontSize = 10.sp),
                                    color = ZonePulseColors.muted,
                                )
                            }
                        }

                        Row(
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            DataOriginBadge(origin = selectedPoi.dataOrigin)
                            IconButton(
                                onClick = { onClearSelection?.invoke() },
                                modifier = Modifier.size(28.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = null,
                                    tint = ZonePulseColors.muted,
                                    modifier = Modifier.size(16.dp),
                                )
                            }
                        }
                    }

                    // POI Action Buttons
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        OutlinedButton(
                            onClick = {
                                val xPct = String.format(java.util.Locale.US, "%.1f", (selectedPoi.normalizedX ?: 0.0) * 100)
                                val yPct = String.format(java.util.Locale.US, "%.1f", (selectedPoi.normalizedY ?: 0.0) * 100)
                                val coordsStr = resources.getString(
                                    R.string.map_poi_coords_format,
                                    selectedPoi.sector,
                                    xPct,
                                    yPct,
                                )
                                scope.launch {
                                    clipboard.setClipEntry(
                                        ClipEntry(ClipData.newPlainText("ZonePulse Coordinates", coordsStr)),
                                    )
                                }
                                onShowMessage?.invoke(coordsStr)
                            },
                            shape = TacticalShapes.pill,
                            border = BorderStroke(1.dp, ZonePulseColors.borderStrong),
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                            modifier = Modifier.height(30.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.ContentCopy,
                                contentDescription = null,
                                tint = ZonePulseColors.text,
                                modifier = Modifier.size(13.dp),
                            )
                            Spacer(modifier = Modifier.size(4.dp))
                            Text(
                                text = stringResource(R.string.map_poi_action_copy),
                                style = TacticalType.kicker.copy(fontSize = 10.sp),
                                color = ZonePulseColors.text,
                            )
                        }

                        if (onOpenIntel != null) {
                            OutlinedButton(
                                onClick = { onOpenIntel.invoke(selectedPoi) },
                                shape = TacticalShapes.pill,
                                border = BorderStroke(1.dp, BrandColors.primaryBorder),
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                                modifier = Modifier.height(30.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                                    contentDescription = null,
                                    tint = BrandColors.primary,
                                    modifier = Modifier.size(13.dp),
                                )
                                Spacer(modifier = Modifier.size(4.dp))
                                Text(
                                    text = stringResource(R.string.map_poi_action_intel),
                                    style = TacticalType.kicker.copy(fontSize = 10.sp),
                                    color = BrandColors.primary,
                                )
                            }
                        }

                        if (onAddNote != null) {
                            OutlinedButton(
                                onClick = { onAddNote.invoke(selectedPoi) },
                                shape = TacticalShapes.pill,
                                border = BorderStroke(1.dp, ZonePulseColors.borderStrong),
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                                modifier = Modifier.height(30.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.NoteAdd,
                                    contentDescription = null,
                                    tint = ZonePulseColors.text,
                                    modifier = Modifier.size(13.dp),
                                )
                                Spacer(modifier = Modifier.size(4.dp))
                                Text(
                                    text = stringResource(R.string.map_poi_action_note),
                                    style = TacticalType.kicker.copy(fontSize = 10.sp),
                                    color = ZonePulseColors.text,
                                )
                            }
                        }

                        if (selectedPoi.dataOrigin == KnowledgeDataOrigin.USER_OBSERVATION && onDeletePin != null) {
                            OutlinedButton(
                                onClick = { onDeletePin.invoke(selectedPoi) },
                                shape = TacticalShapes.pill,
                                border = BorderStroke(1.dp, TrustSemanticColors.revokedBorder),
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                                modifier = Modifier.height(30.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Delete,
                                    contentDescription = null,
                                    tint = TrustSemanticColors.revokedRed,
                                    modifier = Modifier.size(13.dp),
                                )
                                Spacer(modifier = Modifier.size(4.dp))
                                Text(
                                    text = stringResource(R.string.map_poi_delete_pin),
                                    style = TacticalType.kicker.copy(fontSize = 10.sp),
                                    color = TrustSemanticColors.revokedRed,
                                )
                            }
                        }
                    }
                }
            }
        }

        // Interaction hint + active POI/Zone count
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = stringResource(R.string.map_grid_pin_hint),
                style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp),
                color = if (isPinPlacementMode) TrustSemanticColors.observationGold else ZonePulseColors.muted,
                modifier = Modifier.weight(1f),
            )
            Spacer(modifier = Modifier.size(8.dp))
            Text(
                text = stringResource(R.string.map_grid_counts, positionedPois.size, zones.size),
                style = TacticalType.telemetry.copy(fontSize = 11.sp),
                color = BrandColors.primary,
            )
        }
    }
}
