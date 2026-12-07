package com.zonepulse.app.data.knowledge

import com.zonepulse.app.data.map.MapCalibrationMetadata
import com.zonepulse.app.data.map.MapGeometryOriginType
import com.zonepulse.app.data.map.MapGeometryPackage
import com.zonepulse.app.data.map.MapGeometryProvenance
import com.zonepulse.app.data.map.MapGeometryReleaseGateStatus
import com.zonepulse.app.data.map.MapLayerDefinition
import com.zonepulse.app.data.map.MapVectorFeature
import com.zonepulse.app.data.map.MapVectorLayer
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class GeometryValidatorTest {

    @Test
    fun poiCoordinatesValidateNullPairsBoundsAndFiniteValues() {
        assertTrue(GeometryValidator.validatePoiCoordinates(null, null).isValid)
        assertTrue(GeometryValidator.validatePoiCoordinates(0.0, 1.0).isValid)
        assertTrue(GeometryValidator.validatePoiCoordinates(0.45, 0.72).isValid)

        assertFalse(GeometryValidator.validatePoiCoordinates(0.5, null).isValid)
        assertFalse(GeometryValidator.validatePoiCoordinates(null, 0.5).isValid)
        assertFalse(GeometryValidator.validatePoiCoordinates(-0.01, 0.5).isValid)
        assertFalse(GeometryValidator.validatePoiCoordinates(0.5, 1.01).isValid)
        assertFalse(GeometryValidator.validatePoiCoordinates(Double.NaN, 0.5).isValid)
        assertFalse(GeometryValidator.validatePoiCoordinates(0.5, Double.POSITIVE_INFINITY).isValid)
    }

    @Test
    fun polygonValidationRejectsDegenerateDuplicateOutOfBoundsAndSelfIntersectingShapes() {
        // Valid convex square
        assertTrue(
            GeometryValidator.validatePolygon(
                listOf(
                    NormalizedPoint(0.1, 0.1),
                    NormalizedPoint(0.4, 0.1),
                    NormalizedPoint(0.4, 0.4),
                    NormalizedPoint(0.1, 0.4),
                ),
            ).isValid,
        )

        // Valid concave L-shape
        assertTrue(
            GeometryValidator.validatePolygon(
                listOf(
                    NormalizedPoint(0.1, 0.1),
                    NormalizedPoint(0.5, 0.1),
                    NormalizedPoint(0.5, 0.3),
                    NormalizedPoint(0.3, 0.3),
                    NormalizedPoint(0.3, 0.5),
                    NormalizedPoint(0.1, 0.5),
                ),
            ).isValid,
        )

        // < 3 points
        assertFalse(
            GeometryValidator.validatePolygon(
                listOf(NormalizedPoint(0.1, 0.1), NormalizedPoint(0.5, 0.5)),
            ).isValid,
        )

        // Out of [0,1] bounds
        assertFalse(
            GeometryValidator.validatePolygon(
                listOf(
                    NormalizedPoint(0.1, 0.1),
                    NormalizedPoint(1.1, 0.1),
                    NormalizedPoint(0.5, 0.5),
                ),
            ).isValid,
        )

        // Duplicate closing point / adjacent identical points
        assertFalse(
            GeometryValidator.validatePolygon(
                listOf(
                    NormalizedPoint(0.1, 0.1),
                    NormalizedPoint(0.4, 0.1),
                    NormalizedPoint(0.4, 0.4),
                    NormalizedPoint(0.1, 0.1),
                ),
            ).isValid,
        )

        // Zero-area collinear triangle
        assertFalse(
            GeometryValidator.validatePolygon(
                listOf(
                    NormalizedPoint(0.1, 0.1),
                    NormalizedPoint(0.3, 0.3),
                    NormalizedPoint(0.6, 0.6),
                ),
            ).isValid,
        )

        // Self-intersecting bowtie
        assertFalse(
            GeometryValidator.validatePolygon(
                listOf(
                    NormalizedPoint(0.1, 0.1),
                    NormalizedPoint(0.5, 0.5),
                    NormalizedPoint(0.5, 0.1),
                    NormalizedPoint(0.1, 0.5),
                ),
            ).isValid,
        )

        // Adjacent edges folding back collinearly on each other
        assertFalse(
            GeometryValidator.validatePolygon(
                listOf(
                    NormalizedPoint(0.2, 0.2),
                    NormalizedPoint(0.6, 0.2),
                    NormalizedPoint(0.4, 0.2),
                    NormalizedPoint(0.4, 0.6),
                ),
            ).isValid,
        )
    }

    @Test
    fun circleValidationEnforcesAspectRatioAndFullContainment() {
        assertTrue(GeometryValidator.validateCircle(0.5, 0.5, 0.25, aspectRatio = 1.0).isValid)
        assertTrue(GeometryValidator.validateCircle(0.5, 0.5, 0.2, aspectRatio = 2.0).isValid)

        // Exceeds vertical bounds when aspectRatio = 2.0 (verticalRadius = 0.6 > 0.5)
        assertFalse(GeometryValidator.validateCircle(0.5, 0.5, 0.3, aspectRatio = 2.0).isValid)
        // Exceeds left edge
        assertFalse(GeometryValidator.validateCircle(0.1, 0.5, 0.2, aspectRatio = 1.0).isValid)
        // Zero / negative / non-finite
        assertFalse(GeometryValidator.validateCircle(0.5, 0.5, 0.0, aspectRatio = 1.0).isValid)
        assertFalse(GeometryValidator.validateCircle(0.5, 0.5, -0.1, aspectRatio = 1.0).isValid)
        assertFalse(GeometryValidator.validateCircle(0.5, 0.5, 0.1, aspectRatio = 0.0).isValid)
        assertFalse(GeometryValidator.validateCircle(Double.NaN, 0.5, 0.1, aspectRatio = 1.0).isValid)
    }

    @Test
    fun polylineAndJsonParsingValidateCorrectly() {
        assertTrue(
            GeometryValidator.validatePolyline(
                listOf(NormalizedPoint(0.1, 0.2), NormalizedPoint(0.8, 0.7)),
            ).isValid,
        )
        assertFalse(
            GeometryValidator.validatePolyline(listOf(NormalizedPoint(0.1, 0.2))).isValid,
        )
        assertFalse(
            GeometryValidator.validatePolyline(
                listOf(NormalizedPoint(0.1, 0.2), NormalizedPoint(0.1, 0.2)),
            ).isValid,
        )

        assertTrue(
            GeometryValidator.validateZoneGeometry(
                shapeTypeRaw = "POLYGON",
                geometryJson = """{"points":[{"x":0.1,"y":0.1},{"x":0.4,"y":0.1},{"x":0.4,"y":0.4}]}""",
            ).isValid,
        )
        assertTrue(
            GeometryValidator.validateZoneGeometry(
                shapeTypeRaw = "POLYLINE",
                geometryJson = "[[0.1,0.1],[0.2,0.5],[0.6,0.7]]",
            ).isValid,
        )
        assertFalse(
            GeometryValidator.validateZoneGeometry(
                shapeTypeRaw = "CIRCLE",
                geometryJson = """{"cx":0.5,"cy":0.5,"radius":0.15}""",
                centerX = 0.6,
                centerY = 0.5,
                radius = 0.15,
            ).isValid,
        )
    }

    @Test
    fun renderGateStripsUnapprovedOrInvalidVectorGeometryFailClosed() {
        val validPolygon = MapVectorFeature.PolygonFeature(
            id = "poly-ok",
            points = listOf(
                NormalizedPoint(0.2, 0.2),
                NormalizedPoint(0.4, 0.2),
                NormalizedPoint(0.4, 0.4),
            ),
        )
        val unapprovedPkg = MapGeometryPackage(
            mapId = "hajin-dmz",
            modeId = "DMZ",
            schemaVersion = 1,
            provenance = MapGeometryProvenance(
                originType = MapGeometryOriginType.GRID_ONLY_PLACEHOLDER,
                licenseType = "NONE_GRID_ONLY",
                licenseReference = "",
                createdBy = "ZonePulse",
                reviewedBy = "",
                approvedAtUtc = "",
                releaseGateStatus = MapGeometryReleaseGateStatus.BLOCKED_UNAPPROVED,
            ),
            calibration = MapCalibrationMetadata(10, 10, 1.0, "Grid"),
            layers = listOf(MapLayerDefinition("surface", "Surface", 0)),
            vectorLayers = listOf(MapVectorLayer("vl-1", "surface", "BUILDING", "Buildings", listOf(validPolygon))),
        )
        val unapprovedRenderable = unapprovedPkg.toRenderableOrGridFallback()
        assertTrue(unapprovedRenderable.isGridOnlyFallback)
        assertTrue(unapprovedRenderable.vectorLayers.isEmpty())

        val approvedWithBadGeometry = unapprovedPkg.copy(
            provenance = MapGeometryProvenance(
                originType = MapGeometryOriginType.ORIGINAL_CLEAN_ROOM,
                licenseType = "CC0-1.0",
                licenseReference = "INTERNAL-CLEANROOM-001",
                createdBy = "ZonePulse Author",
                reviewedBy = "ZonePulse Reviewer",
                approvedAtUtc = "2026-12-05T12:00:00Z",
                releaseGateStatus = MapGeometryReleaseGateStatus.APPROVED_FOR_RELEASE,
            ),
            vectorLayers = listOf(
                MapVectorLayer(
                    id = "vl-bad",
                    layerId = "surface",
                    category = "BUILDING",
                    label = "Bad",
                    features = listOf(
                        MapVectorFeature.PolygonFeature(
                            id = "bowtie",
                            points = listOf(
                                NormalizedPoint(0.1, 0.1),
                                NormalizedPoint(0.5, 0.5),
                                NormalizedPoint(0.5, 0.1),
                                NormalizedPoint(0.1, 0.5),
                            ),
                        ),
                    ),
                ),
            ),
        )
        val invalidRenderable = approvedWithBadGeometry.toRenderableOrGridFallback()
        assertTrue(invalidRenderable.isGridOnlyFallback)
        assertTrue(invalidRenderable.vectorLayers.isEmpty())

        val fullyApproved = approvedWithBadGeometry.copy(
            vectorLayers = listOf(MapVectorLayer("vl-ok", "surface", "BUILDING", "OK", listOf(validPolygon))),
        ).toRenderableOrGridFallback()
        assertFalse(fullyApproved.isGridOnlyFallback)
        assertTrue(fullyApproved.vectorLayers.size == 1)
    }
}
