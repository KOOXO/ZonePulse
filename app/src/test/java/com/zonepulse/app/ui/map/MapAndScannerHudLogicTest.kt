package com.zonepulse.app.ui.map

import com.zonepulse.app.data.GameMode
import com.zonepulse.app.data.knowledge.BunkerAccessType
import com.zonepulse.app.data.knowledge.BunkerIntelRecord
import com.zonepulse.app.data.knowledge.CodeValidityScope
import com.zonepulse.app.data.knowledge.GeometryShapeType
import com.zonepulse.app.data.knowledge.KnowledgeDataOrigin
import com.zonepulse.app.data.knowledge.KnowledgeFreshnessStatus
import com.zonepulse.app.data.knowledge.KnowledgeStatusAssessment
import com.zonepulse.app.data.knowledge.KnowledgeTrustLevel
import com.zonepulse.app.data.knowledge.KnowledgeVerificationStatus
import com.zonepulse.app.data.knowledge.MapZoneRecord
import com.zonepulse.app.data.knowledge.MapZoneType
import com.zonepulse.app.data.knowledge.NormalizedPoint
import com.zonepulse.app.data.knowledge.PoiCategory
import com.zonepulse.app.data.knowledge.PoiRecord
import com.zonepulse.app.data.map.MapCalibrationMetadata
import com.zonepulse.app.data.map.MapGeometryOriginType
import com.zonepulse.app.data.map.MapGeometryPackage
import com.zonepulse.app.data.map.MapGeometryProvenance
import com.zonepulse.app.data.map.MapGeometryReleaseGateStatus
import com.zonepulse.app.data.map.MapLayerDefinition
import com.zonepulse.app.data.map.MapVectorFeature
import com.zonepulse.app.data.map.MapVectorLayer
import com.zonepulse.app.scanner.ScannerIntelCodeMatch
import com.zonepulse.app.scanner.ScannerIntelligenceResult
import com.zonepulse.app.scanner.ScannerKnowledgeHit
import com.zonepulse.app.scanner.ScannerObjectCategory
import com.zonepulse.app.scanner.ScannerReadQuality
import com.zonepulse.app.scanner.ScannerTrustStatus
import com.zonepulse.app.ui.scanner.buildHistoricalScanSnapshot
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MapAndScannerHudLogicTest {

    @Test
    fun buildHistoricalScanSnapshotCapturesMatchedMetadataAndImmutableTrust() {
        val poi = samplePoi("poi-b1", PoiCategory.BUNKER, KnowledgeDataOrigin.COMMUNITY_CURATED)
        val intel = sampleIntel("intel-b1", poi.id, KnowledgeDataOrigin.COMMUNITY_CURATED)
        val result = ScannerIntelligenceResult(
            rawText = "BUNKER 04 7182",
            normalizedText = "BUNKER 04 7182",
            normalizedLines = listOf("BUNKER 04 7182"),
            readQuality = ScannerReadQuality.GOOD,
            trustStatus = ScannerTrustStatus.COMMUNITY,
            detectedCategories = listOf(ScannerObjectCategory.BUNKER),
            extractedCodes = emptyList(),
            matches = listOf(
                ScannerKnowledgeHit(
                    id = poi.id,
                    title = "Bunker 04",
                    subtitle = "Sector D4",
                    category = ScannerObjectCategory.BUNKER,
                    trustStatus = ScannerTrustStatus.COMMUNITY,
                    matchedBy = "alias",
                    poi = poi,
                    intelEntries = listOf(
                        ScannerIntelCodeMatch(
                            intel = intel,
                            assessment = KnowledgeStatusAssessment(
                                intelId = intel.id,
                                isOfficial = false,
                                isVerified = false,
                                isPermanent = false,
                                isCurrentForPatch = true,
                                trustLevel = KnowledgeTrustLevel.B,
                                validityScope = CodeValidityScope.SEASONAL,
                                freshness = KnowledgeFreshnessStatus.COMMUNITY_CURATED,
                                statusNote = "",
                            ),
                            trustStatus = ScannerTrustStatus.COMMUNITY,
                            matchesScannedCode = true,
                            conflictsWithScannedCode = false,
                        ),
                    ),
                ),
            ),
            issues = emptySet(),
            isEditedInput = false,
            activeMapId = "hajin-dmz",
            activeModeId = "DMZ",
            activePatchId = "s1-patch",
        )

        val snapshot = buildHistoricalScanSnapshot(
            rawText = "BUNKER 04 7182",
            activeMapId = "hajin-dmz",
            activeMode = GameMode.Dmz,
            patchIdAtScan = "s1-patch",
            intelResult = result,
            scanId = "scan-1",
            scannedAtEpochMs = 123456L,
        )

        assertEquals("scan-1", snapshot.scanId)
        assertEquals("DMZ", snapshot.modeId)
        assertEquals("s1-patch", snapshot.patchIdAtScan)
        assertEquals("COMMUNITY", snapshot.trustStatusAtScan)
        assertEquals("COMMUNITY_CURATED", snapshot.dataOriginAtScan)
        assertEquals("poi-b1", snapshot.matchedPoiId)
        assertEquals("intel-b1", snapshot.matchedIntelId)
        assertEquals("Bunker 04", snapshot.titleAtScan)
    }

    @Test
    fun buildHistoricalScanSnapshotFallsBackToUnknownWhenUnmatched() {
        val snapshot = buildHistoricalScanSnapshot(
            rawText = "MYSTERY WALL TEXT\nSECOND LINE",
            activeMapId = "rebirth-res",
            activeMode = GameMode.Resurgence,
            patchIdAtScan = null,
            intelResult = null,
            scanId = "scan-2",
            scannedAtEpochMs = 999L,
        )

        assertEquals("UNKNOWN", snapshot.trustStatusAtScan)
        assertNull(snapshot.dataOriginAtScan)
        assertNull(snapshot.matchedPoiId)
        assertNull(snapshot.matchedIntelId)
        assertEquals("MYSTERY WALL TEXT", snapshot.titleAtScan)
    }

    @Test
    fun computeSectorAndCoordinateTransformRoundTripAccurately() {
        assertEquals("A1", computeSectorFromNormalized(0.05, 0.05, 10, 10))
        assertEquals("D5", computeSectorFromNormalized(0.35, 0.45, 10, 10))
        assertEquals("J10", computeSectorFromNormalized(0.95, 0.95, 10, 10))

        val (sx, sy) = mapNormalizedToScreen(
            normalizedX = 0.72,
            normalizedY = 0.31,
            canvasWidth = 800f,
            canvasHeight = 800f,
            zoomScale = 2.5f,
            panOffsetX = -120f,
            panOffsetY = 90f,
        )!!
        val roundTrip = mapScreenTapToNormalized(
            tapX = sx,
            tapY = sy,
            canvasWidth = 800f,
            canvasHeight = 800f,
            zoomScale = 2.5f,
            panOffsetX = -120f,
            panOffsetY = 90f,
        )
        assertNotNull(roundTrip)
        assertEquals(0.72, roundTrip!!.first, 1e-4)
        assertEquals(0.31, roundTrip.second, 1e-4)

        val outOfBounds = mapScreenTapToNormalized(
            tapX = -50f,
            tapY = 200f,
            canvasWidth = 800f,
            canvasHeight = 800f,
            zoomScale = 1f,
            panOffsetX = 0f,
            panOffsetY = 0f,
        )
        assertNull(outOfBounds)
    }

    @Test
    fun computeSectorBoundsAndTacticalDistanceCalculations() {
        val boundsD4 = computeSectorBounds("D4", 10, 10)
        assertNotNull(boundsD4)
        assertEquals(0.3, boundsD4!!.first.first, 1e-4)
        assertEquals(0.4, boundsD4.first.second, 1e-4)
        assertEquals(0.3, boundsD4.second.first, 1e-4)
        assertEquals(0.4, boundsD4.second.second, 1e-4)

        assertNull(computeSectorBounds("Z99", 10, 10))
        assertNull(computeSectorBounds("", 10, 10))

        val (dist, bearing) = computeTacticalDistanceAndBearing(0.0, 0.0, 0.3, 0.4, 1000.0)
        assertEquals(500.0, dist, 1e-4)
        assertEquals(143, bearing)
    }

    @Test
    fun filterMapPoisAndZonesEnforceCategoryAndOriginSeparation() {
        val officialBunker = samplePoi("p1", PoiCategory.BUNKER, KnowledgeDataOrigin.OFFICIAL)
        val userLandmark = samplePoi("p2", PoiCategory.LANDMARK, KnowledgeDataOrigin.USER_OBSERVATION)
        val communityPoi = samplePoi("p3", PoiCategory.EXFIL, KnowledgeDataOrigin.COMMUNITY_CURATED)
        val intelMap = mapOf("p3" to listOf(sampleIntel("i3", "p3", KnowledgeDataOrigin.COMMUNITY_CURATED)))

        val pois = listOf(officialBunker, userLandmark, communityPoi)
        assertEquals(listOf(officialBunker, communityPoi), filterMapPois(pois, intelMap, MapFilterCategory.BUNKERS, MapFilterOrigin.ALL))
        assertEquals(listOf(userLandmark), filterMapPois(pois, intelMap, MapFilterCategory.LANDMARKS, MapFilterOrigin.ALL))
        assertEquals(emptyList<PoiRecord>(), filterMapPois(pois, intelMap, MapFilterCategory.ZONES, MapFilterOrigin.ALL))
        assertEquals(listOf(userLandmark), filterMapPois(pois, intelMap, MapFilterCategory.ALL, MapFilterOrigin.USER_PIN))

        val zoneOfficial = sampleZone("z1", KnowledgeDataOrigin.OFFICIAL)
        val zoneUser = sampleZone("z2", KnowledgeDataOrigin.USER_OBSERVATION)
        assertEquals(listOf(zoneUser), filterMapZones(listOf(zoneOfficial, zoneUser), MapFilterCategory.ZONES, MapFilterOrigin.USER_PIN))
        assertEquals(emptyList<MapZoneRecord>(), filterMapZones(listOf(zoneOfficial, zoneUser), MapFilterCategory.BUNKERS, MapFilterOrigin.ALL))
    }

    @Test
    fun resolveDefaultLayerAndProvenanceGateFailClosed() {
        val pkg = MapGeometryPackage(
            mapId = "hajin-dmz",
            modeId = "DMZ",
            schemaVersion = 1,
            provenance = MapGeometryProvenance(
                originType = MapGeometryOriginType.GRID_ONLY_PLACEHOLDER,
                licenseType = "NONE_GRID_ONLY",
                licenseReference = "",
                createdBy = "Engineering",
                reviewedBy = "",
                approvedAtUtc = "",
                releaseGateStatus = MapGeometryReleaseGateStatus.BLOCKED_UNAPPROVED,
            ),
            calibration = MapCalibrationMetadata(10, 10, 1.0, "Grid only"),
            layers = listOf(
                MapLayerDefinition("underground", "Underground", 1),
                MapLayerDefinition("surface", "Surface", 0),
            ),
            vectorLayers = listOf(
                MapVectorLayer(
                    id = "v1",
                    layerId = "surface",
                    category = "terrain",
                    label = "Blocked",
                    features = listOf(MapVectorFeature.CircleFeature("c1", 0.5, 0.5, 0.1)),
                ),
            ),
        )
        assertEquals("surface", resolveDefaultLayerId(pkg))
        val gated = pkg.toRenderableOrGridFallback()
        assertTrue(gated.isGridOnlyFallback)
        assertTrue(gated.vectorLayers.isEmpty())
        assertFalse(shouldRenderGridSectorLabels(gated))
        assertEquals(
            "",
            computePinSector(0.35, 0.45, 10, 10, shouldRenderGridSectorLabels(gated)),
        )

        val approvedPkg = pkg.copy(
            provenance = MapGeometryProvenance(
                originType = MapGeometryOriginType.ORIGINAL_CLEAN_ROOM,
                licenseType = "CC0-1.0",
                licenseReference = "CLEANROOM-001",
                createdBy = "ZonePulse",
                reviewedBy = "Reviewer",
                approvedAtUtc = "2026-12-08T12:00:00Z",
                releaseGateStatus = MapGeometryReleaseGateStatus.APPROVED_FOR_RELEASE,
            ),
        )
        assertTrue(shouldRenderGridSectorLabels(approvedPkg))
        assertEquals(
            "D5",
            computePinSector(0.35, 0.45, 10, 10, shouldRenderGridSectorLabels(approvedPkg)),
        )
    }

    private fun samplePoi(id: String, category: PoiCategory, origin: KnowledgeDataOrigin) = PoiRecord(
        id = id,
        mapId = "hajin-dmz",
        modeId = "DMZ",
        name = id,
        category = category,
        sector = "D4",
        normalizedX = 0.35,
        normalizedY = 0.45,
        sourceId = null,
        sourcePublisher = null,
        sourceUrl = null,
        checkedAt = null,
        verificationStatus = if (origin == KnowledgeDataOrigin.OFFICIAL) {
            KnowledgeVerificationStatus.VERIFIED
        } else {
            KnowledgeVerificationStatus.USER_OBSERVED
        },
        dataOrigin = origin,
        patchId = "s1",
    )

    private fun sampleIntel(id: String, poiId: String, origin: KnowledgeDataOrigin) = BunkerIntelRecord(
        id = id,
        poiId = poiId,
        accessType = BunkerAccessType.SEASONAL_CODE,
        accessCode = "7182",
        instructions = "Keypad",
        patchId = "s1",
        validityType = CodeValidityScope.SEASONAL,
        sourceId = null,
        sourcePublisher = null,
        sourceUrl = null,
        confidence = KnowledgeTrustLevel.B,
        verificationStatus = KnowledgeVerificationStatus.UNVERIFIED,
        dataOrigin = origin,
        verifiedAt = "2026-12-01",
        freshness = KnowledgeFreshnessStatus.COMMUNITY_CURATED,
        isCurrentForPatch = true,
    )

    private fun sampleZone(id: String, origin: KnowledgeDataOrigin) = MapZoneRecord(
        id = id,
        mapId = "hajin-dmz",
        modeId = "DMZ",
        layerId = "surface",
        name = id,
        zoneType = MapZoneType.HAZARD,
        shapeType = GeometryShapeType.CIRCLE,
        geometryJson = """{"cx":0.5,"cy":0.5,"radius":0.1}""",
        points = listOf(NormalizedPoint(0.5, 0.5)),
        centerX = 0.5,
        centerY = 0.5,
        radius = 0.1,
        colorToken = "amber",
        notes = "",
        sourceId = null,
        sourcePublisher = null,
        sourceUrl = null,
        checkedAt = null,
        verificationStatus = KnowledgeVerificationStatus.USER_OBSERVED,
        dataOrigin = origin,
        patchId = "s1",
        updatedAt = "2026-12-01",
    )
}
