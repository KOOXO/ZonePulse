package com.zonepulse.app.data.map

import com.zonepulse.app.data.knowledge.GeometryValidator
import com.zonepulse.app.data.knowledge.NormalizedPoint

enum class MapGeometryOriginType {
    GRID_ONLY_PLACEHOLDER,
    ORIGINAL_CLEAN_ROOM,
    OFFICIAL_WRITTEN_LICENSE,
    ;

    companion object {
        fun fromStorage(raw: String?): MapGeometryOriginType? =
            entries.firstOrNull { it.name.equals(raw?.trim(), ignoreCase = true) }
    }
}

enum class MapGeometryReleaseGateStatus {
    BLOCKED_UNAPPROVED,
    APPROVED_FOR_RELEASE,
    ;

    companion object {
        fun fromStorage(raw: String?): MapGeometryReleaseGateStatus? =
            entries.firstOrNull { it.name.equals(raw?.trim(), ignoreCase = true) }
    }
}

/**
 * Provenance and technical release-gate metadata for a map geometry asset.
 * Presence of these fields verifies documented metadata only; it never constitutes legal clearance by itself.
 */
data class MapGeometryProvenance(
    val originType: MapGeometryOriginType,
    val licenseType: String,
    val licenseReference: String,
    val createdBy: String,
    val reviewedBy: String,
    val approvedAtUtc: String,
    val releaseGateStatus: MapGeometryReleaseGateStatus,
) {
    val isFormallyApproved: Boolean
        get() = releaseGateStatus == MapGeometryReleaseGateStatus.APPROVED_FOR_RELEASE &&
            originType != MapGeometryOriginType.GRID_ONLY_PLACEHOLDER &&
            licenseType.isNotBlank() &&
            licenseReference.isNotBlank() &&
            createdBy.isNotBlank() &&
            reviewedBy.isNotBlank() &&
            approvedAtUtc.isNotBlank()
}

data class MapLayerDefinition(
    val id: String,
    val label: String,
    val order: Int,
)

data class MapCalibrationMetadata(
    val gridColumns: Int,
    val gridRows: Int,
    val aspectRatio: Double,
    val originNote: String,
)

sealed interface MapVectorFeature {
    val id: String

    data class PolygonFeature(
        override val id: String,
        val points: List<NormalizedPoint>,
    ) : MapVectorFeature

    data class PolylineFeature(
        override val id: String,
        val points: List<NormalizedPoint>,
    ) : MapVectorFeature

    data class CircleFeature(
        override val id: String,
        val centerX: Double,
        val centerY: Double,
        val radius: Double,
    ) : MapVectorFeature
}

data class MapVectorLayer(
    val id: String,
    val layerId: String,
    val category: String,
    val label: String,
    val features: List<MapVectorFeature>,
)

data class MapGeometryPackage(
    val mapId: String,
    val modeId: String,
    val schemaVersion: Int,
    val provenance: MapGeometryProvenance,
    val calibration: MapCalibrationMetadata,
    val layers: List<MapLayerDefinition>,
    val vectorLayers: List<MapVectorLayer>,
) {
    val isGridOnlyFallback: Boolean
        get() = !provenance.isFormallyApproved || vectorLayers.isEmpty()

    /**
     * Rendering entry-point gate (fail-closed):
     * Strips all vector layers if provenance is unapproved or if any vector feature fails [GeometryValidator].
     */
    fun toRenderableOrGridFallback(): MapGeometryPackage {
        if (!provenance.isFormallyApproved) {
            return copy(vectorLayers = emptyList())
        }
        val aspectRatio = calibration.aspectRatio
        if (!aspectRatio.isFinite() || aspectRatio <= 0.0) {
            return copy(vectorLayers = emptyList())
        }
        val validatedLayers = vectorLayers.mapNotNull { layer ->
            val validFeatures = layer.features.filter { feature ->
                when (feature) {
                    is MapVectorFeature.PolygonFeature ->
                        GeometryValidator.validatePolygon(feature.points).isValid
                    is MapVectorFeature.PolylineFeature ->
                        GeometryValidator.validatePolyline(feature.points).isValid
                    is MapVectorFeature.CircleFeature ->
                        GeometryValidator.validateCircle(
                            centerX = feature.centerX,
                            centerY = feature.centerY,
                            radius = feature.radius,
                            aspectRatio = aspectRatio,
                        ).isValid
                }
            }
            if (validFeatures.size != layer.features.size) {
                return copy(vectorLayers = emptyList())
            }
            layer
        }
        return copy(vectorLayers = validatedLayers)
    }
}
