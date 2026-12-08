package com.zonepulse.app.ui.map

import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.zonepulse.app.R
import com.zonepulse.app.data.GameMode
import com.zonepulse.app.data.knowledge.BunkerIntelRecord
import com.zonepulse.app.data.knowledge.GeometryValidator
import com.zonepulse.app.data.knowledge.KnowledgeDataOrigin
import com.zonepulse.app.data.knowledge.KnowledgeRepository
import com.zonepulse.app.data.knowledge.MapZoneRecord
import com.zonepulse.app.data.knowledge.PoiCategory
import com.zonepulse.app.data.knowledge.PoiRecord
import com.zonepulse.app.data.map.MapCalibrationMetadata
import com.zonepulse.app.data.map.MapGeometryOriginType
import com.zonepulse.app.data.map.MapGeometryPackage
import com.zonepulse.app.data.map.MapGeometryProvenance
import com.zonepulse.app.data.map.MapGeometryReleaseGateStatus
import com.zonepulse.app.data.map.MapGeometryRepository
import com.zonepulse.app.data.map.MapLayerDefinition
import com.zonepulse.app.data.map.MapLayerKey
import com.zonepulse.app.data.map.NormalizedContentBounds
import com.zonepulse.app.data.prefs.UserStateRepository
import com.zonepulse.app.scanner.toStorageModeId
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.flow.combine
import kotlin.math.floor

internal enum class MapFilterCategory(@StringRes val labelRes: Int) {
    ALL(R.string.intel_cat_all),
    BUNKERS(R.string.intel_cat_bunkers),
    LANDMARKS(R.string.intel_cat_landmarks),
    ZONES(R.string.intel_cat_zones),
}

internal enum class MapFilterOrigin(
    @StringRes val labelRes: Int,
    val origin: KnowledgeDataOrigin?,
) {
    ALL(R.string.intel_origin_all, null),
    OFFICIAL(R.string.trust_origin_official, KnowledgeDataOrigin.OFFICIAL),
    COMMUNITY(R.string.trust_origin_community, KnowledgeDataOrigin.COMMUNITY_CURATED),
    USER_PIN(R.string.trust_origin_user_observation, KnowledgeDataOrigin.USER_OBSERVATION),
    AI_CANDIDATE(R.string.trust_origin_ai_unverified, KnowledgeDataOrigin.AI_UNVERIFIED),
}

internal data class MapInteractiveLiveData(
    val geometryPackage: MapGeometryPackage,
    val positionedPois: List<PoiRecord> = emptyList(),
    val unplacedPois: List<PoiRecord> = emptyList(),
    val zones: List<MapZoneRecord> = emptyList(),
    val bunkerIntelByPoi: Map<String, List<BunkerIntelRecord>> = emptyMap(),
)

@EntryPoint
@InstallIn(SingletonComponent::class)
internal interface MapInteractiveEntryPoint {
    fun mapGeometryRepository(): MapGeometryRepository
    fun knowledgeRepository(): KnowledgeRepository
    fun userStateRepository(): UserStateRepository
}

@Composable
internal fun rememberMapInteractiveEntryPoint(): MapInteractiveEntryPoint? {
    if (LocalInspectionMode.current) return null
    val context = LocalContext.current.applicationContext
    return remember(context) {
        runCatching {
            EntryPointAccessors.fromApplication(
                context,
                MapInteractiveEntryPoint::class.java,
            )
        }.getOrNull()
    }
}

@Composable
internal fun rememberMapGeometryPackage(
    mapId: String,
    mode: GameMode,
    entryPoint: MapInteractiveEntryPoint?,
): MapGeometryPackage {
    val modeId = mode.toStorageModeId()
    val fallback = remember(mapId, modeId) { fallbackGridPackage(mapId, modeId) }
    var loaded by remember(mapId, modeId) { mutableStateOf(fallback) }

    LaunchedEffect(mapId, modeId, entryPoint) {
        if (entryPoint == null) {
            loaded = fallback
            return@LaunchedEffect
        }
        val pkg = runCatching {
            entryPoint.mapGeometryRepository().getRenderableGeometry(mapId, modeId)
        }.getOrNull()
        loaded = pkg?.toRenderableOrGridFallback() ?: fallback
    }

    return loaded
}

@Composable
internal fun rememberMapInteractiveData(
    layerKey: MapLayerKey,
    activePatchId: String?,
    geometryPackage: MapGeometryPackage,
    entryPoint: MapInteractiveEntryPoint?,
): MapInteractiveLiveData {
    if (LocalInspectionMode.current || entryPoint == null) {
        return remember(geometryPackage) {
            MapInteractiveLiveData(geometryPackage = geometryPackage)
        }
    }

    val normalizedKey = layerKey.normalized()
    val knowledgeRepository = entryPoint.knowledgeRepository()
    val flow = remember(knowledgeRepository, normalizedKey, activePatchId) {
        combine(
            knowledgeRepository.observePoisSeparated(
                normalizedKey.mapId,
                normalizedKey.modeId,
                normalizedKey.layerId,
            ),
            knowledgeRepository.observeMapZonesSeparated(
                normalizedKey.mapId,
                normalizedKey.modeId,
                normalizedKey.layerId,
            ),
            knowledgeRepository.observeBunkerIntelForMap(
                normalizedKey.mapId,
                normalizedKey.modeId,
                activePatchId,
            ),
        ) { pois, zones, bunkers ->
            val allPois = pois.officialVerified + pois.communityCurated + pois.unverifiedObservations
            val positioned = allPois.filter {
                it.hasCoordinates &&
                    GeometryValidator.validatePoiCoordinates(it.normalizedX, it.normalizedY).isValid
            }
            val unplaced = allPois.filter { !it.hasCoordinates }
            val allZones = zones.officialVerified + zones.communityCurated + zones.unverifiedObservations
            val intelByPoi = bunkers.associate { b ->
                b.poi.id to (b.intel.officialVerified + b.intel.communityCurated + b.intel.unverifiedObservations)
            }
            MapInteractiveLiveData(
                geometryPackage = geometryPackage,
                positionedPois = positioned,
                unplacedPois = unplaced,
                zones = allZones,
                bunkerIntelByPoi = intelByPoi,
            )
        }
    }

    val initial = remember(geometryPackage) {
        MapInteractiveLiveData(geometryPackage = geometryPackage)
    }
    return flow.collectAsStateWithLifecycle(initialValue = initial).value.copy(
        geometryPackage = geometryPackage,
    )
}

internal fun fallbackGridPackage(mapId: String, modeId: String): MapGeometryPackage =
    MapGeometryPackage(
        mapId = mapId,
        modeId = modeId,
        schemaVersion = 1,
        provenance = MapGeometryProvenance(
            originType = MapGeometryOriginType.GRID_ONLY_PLACEHOLDER,
            licenseType = "NONE_GRID_ONLY",
            licenseReference = "",
            createdBy = "ZonePulse Engineering",
            reviewedBy = "",
            approvedAtUtc = "",
            releaseGateStatus = MapGeometryReleaseGateStatus.BLOCKED_UNAPPROVED,
        ),
        calibration = MapCalibrationMetadata(
            gridColumns = 10,
            gridRows = 10,
            aspectRatio = 1.0,
            originNote = "Neutral coordinate grid fallback only.",
        ),
        layers = listOf(MapLayerDefinition(id = "surface", label = "Surface", order = 0)),
        vectorLayers = emptyList(),
    )

internal fun resolveDefaultLayerId(pkg: MapGeometryPackage?): String =
    pkg?.layers?.minByOrNull { it.order }?.id ?: "surface"

internal fun computeSectorFromNormalized(
    normalizedX: Double,
    normalizedY: Double,
    columns: Int,
    rows: Int,
): String {
    val safeCols = columns.coerceIn(1, 26)
    val safeRows = rows.coerceAtLeast(1)
    val clampedX = normalizedX.coerceIn(0.0, 0.999999)
    val clampedY = normalizedY.coerceIn(0.0, 0.999999)
    val colIdx = floor(clampedX * safeCols).toInt().coerceIn(0, safeCols - 1)
    val rowIdx = floor(clampedY * safeRows).toInt().coerceIn(0, safeRows - 1)
    val colChar = ('A'.code + colIdx).toChar()
    return "$colChar${rowIdx + 1}"
}

internal fun computePinSector(
    normalizedX: Double,
    normalizedY: Double,
    columns: Int,
    rows: Int,
    showSectorLabels: Boolean,
): String = if (showSectorLabels) {
    computeSectorFromNormalized(normalizedX, normalizedY, columns, rows)
} else {
    ""
}

internal fun computeSectorBounds(
    sector: String,
    columns: Int,
    rows: Int,
): Pair<Pair<Double, Double>, Pair<Double, Double>>? {
    if (sector.isBlank()) return null
    val clean = sector.trim().uppercase(java.util.Locale.US)
    val colChar = clean.firstOrNull { it.isLetter() } ?: return null
    val rowDigits = clean.filter { it.isDigit() }
    if (rowDigits.isEmpty()) return null
    val colIdx = colChar.code - 'A'.code
    val rowIdx = rowDigits.toIntOrNull()?.minus(1) ?: return null

    val safeCols = columns.coerceIn(1, 26)
    val safeRows = rows.coerceAtLeast(1)
    if (colIdx !in 0 until safeCols || rowIdx !in 0 until safeRows) return null

    val startX = colIdx.toDouble() / safeCols.toDouble()
    val endX = (colIdx + 1).toDouble() / safeCols.toDouble()
    val startY = rowIdx.toDouble() / safeRows.toDouble()
    val endY = (rowIdx + 1).toDouble() / safeRows.toDouble()
    return (startX to endX) to (startY to endY)
}

internal const val DEFAULT_GRID_SCALE_METERS = 1000.0

internal fun shouldRenderGridSectorLabels(geometryPackage: MapGeometryPackage): Boolean =
    geometryPackage.provenance.isFormallyApproved

internal fun computeTacticalDistanceAndBearing(
    fromX: Double,
    fromY: Double,
    toX: Double,
    toY: Double,
    gridScaleMeters: Double = DEFAULT_GRID_SCALE_METERS,
    worldHeightMeters: Double = gridScaleMeters,
): Pair<Double, Int> {
    val dx = (toX - fromX) * gridScaleMeters
    val dy = (toY - fromY) * worldHeightMeters
    val distanceMeters = kotlin.math.hypot(dx, dy)
    var angleDeg = Math.toDegrees(kotlin.math.atan2(dx, -dy)).toInt()
    if (angleDeg < 0) angleDeg += 360
    return distanceMeters to angleDeg
}

private val MAP_BUNKER_CATEGORIES = setOf(
    PoiCategory.BUNKER,
    PoiCategory.ACCESS_SYSTEM,
    PoiCategory.KEYCARD_DOOR,
    PoiCategory.SECRET_ROOM,
)

internal fun filterMapPois(
    pois: List<PoiRecord>,
    bunkerIntelByPoi: Map<String, List<BunkerIntelRecord>>,
    categoryFilter: MapFilterCategory,
    originFilter: MapFilterOrigin,
): List<PoiRecord> {
    return pois.filter { poi ->
        val originOk = originFilter.origin == null || poi.dataOrigin == originFilter.origin
        if (!originOk) return@filter false

        val isBunker = poi.category in MAP_BUNKER_CATEGORIES ||
            !bunkerIntelByPoi[poi.id].isNullOrEmpty()
        when (categoryFilter) {
            MapFilterCategory.ALL -> true
            MapFilterCategory.BUNKERS -> isBunker
            MapFilterCategory.LANDMARKS -> !isBunker
            MapFilterCategory.ZONES -> false
        }
    }
}

internal fun filterMapZones(
    zones: List<MapZoneRecord>,
    categoryFilter: MapFilterCategory,
    originFilter: MapFilterOrigin,
): List<MapZoneRecord> {
    if (categoryFilter != MapFilterCategory.ALL && categoryFilter != MapFilterCategory.ZONES) {
        return emptyList()
    }
    return zones.filter { zone ->
        originFilter.origin == null || zone.dataOrigin == originFilter.origin
    }
}

internal fun mapScreenTapToNormalized(
    tapX: Float,
    tapY: Float,
    canvasWidth: Float,
    canvasHeight: Float,
    zoomScale: Float,
    panOffsetX: Float,
    panOffsetY: Float,
    contentBounds: NormalizedContentBounds = NormalizedContentBounds.FULL,
): Pair<Double, Double>? {
    val point = MapViewportTransform(
        canvasWidth = canvasWidth,
        canvasHeight = canvasHeight,
        zoomScale = zoomScale,
        panOffsetX = panOffsetX,
        panOffsetY = panOffsetY,
        contentBounds = contentBounds,
    ).canvasToNormalized(tapX, tapY) ?: return null
    return point.x to point.y
}

internal fun mapNormalizedToScreen(
    normalizedX: Double,
    normalizedY: Double,
    canvasWidth: Float,
    canvasHeight: Float,
    zoomScale: Float,
    panOffsetX: Float,
    panOffsetY: Float,
    contentBounds: NormalizedContentBounds = NormalizedContentBounds.FULL,
): Pair<Float, Float>? {
    val point = MapViewportTransform(
        canvasWidth = canvasWidth,
        canvasHeight = canvasHeight,
        zoomScale = zoomScale,
        panOffsetX = panOffsetX,
        panOffsetY = panOffsetY,
        contentBounds = contentBounds,
    ).normalizedToCanvas(normalizedX, normalizedY) ?: return null
    return point.x to point.y
}
