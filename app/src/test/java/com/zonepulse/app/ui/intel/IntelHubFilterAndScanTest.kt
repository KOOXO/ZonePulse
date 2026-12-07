package com.zonepulse.app.ui.intel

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
import com.zonepulse.app.data.knowledge.PoiCategory
import com.zonepulse.app.data.knowledge.PoiRecord
import com.zonepulse.app.scanner.HistoricalScanReevaluator
import com.zonepulse.app.scanner.ScannerTrustStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class IntelHubFilterAndScanTest {

    @Test
    fun filterIntelEntriesFiltersByMapCategoryOriginAndQuery() {
        val officialBunker = samplePoi("poi-off-bunker", "rebirth-res", "RESURGENCE", "Bunker Alpha", PoiCategory.BUNKER, "B2", KnowledgeDataOrigin.OFFICIAL, KnowledgeVerificationStatus.VERIFIED)
        val userPin = samplePoi("poi-user-pin", "rebirth-res", "RESURGENCE", "Stash Tunnel", PoiCategory.LANDMARK, "D4", KnowledgeDataOrigin.USER_OBSERVATION, KnowledgeVerificationStatus.USER_OBSERVED)
        val otherMapBunker = samplePoi("poi-other", "hajin-dmz", "DMZ", "DMZ Bunker", PoiCategory.BUNKER, "E5", KnowledgeDataOrigin.COMMUNITY_CURATED, KnowledgeVerificationStatus.UNVERIFIED)
        val userCode = sampleIntel("intel-user", "poi-user-pin", "8421", KnowledgeDataOrigin.USER_OBSERVATION, KnowledgeVerificationStatus.USER_OBSERVED)
        val zone = MapZoneRecord(
            id = "zone-1",
            mapId = "rebirth-res",
            modeId = "RESURGENCE",
            layerId = "surface",
            name = "Gas Hazard East",
            zoneType = MapZoneType.GAS_RADIATION,
            shapeType = GeometryShapeType.CIRCLE,
            geometryJson = "{}",
            points = emptyList(),
            centerX = 0.5,
            centerY = 0.5,
            radius = 0.1,
            colorToken = "amber",
            notes = "",
            sourceId = null,
            sourcePublisher = null,
            sourceUrl = null,
            checkedAt = null,
            verificationStatus = KnowledgeVerificationStatus.VERIFIED,
            dataOrigin = KnowledgeDataOrigin.OFFICIAL,
            patchId = "season-1-reloaded",
            updatedAt = "2026-12-05",
        )

        val liveData = IntelHubLiveData(
            poiEntries = listOf(
                IntelPoiEntry(officialBunker, emptyList()),
                IntelPoiEntry(userPin, listOf(userCode)),
                IntelPoiEntry(otherMapBunker, emptyList()),
            ),
            mapZones = listOf(zone),
        )

        // Active map only excludes hajin-dmz POI
        val activeMapAll = filterIntelEntries(
            data = liveData,
            query = "",
            activeMapOnly = true,
            activeMapId = "rebirth-res",
            activeModeId = "RESURGENCE",
            categoryFilter = IntelCategoryFilter.ALL,
            originFilter = IntelOriginFilter.ALL,
        )
        assertEquals(listOf("poi-off-bunker", "poi-user-pin"), activeMapAll.pois.map { it.poi.id })
        assertEquals(listOf("zone-1"), activeMapAll.zones.map { it.id })

        // Origin USER_PIN + query matching bunker code "8421" finds userPin
        val byCode = filterIntelEntries(
            data = liveData,
            query = "8421",
            activeMapOnly = true,
            activeMapId = "rebirth-res",
            activeModeId = "RESURGENCE",
            categoryFilter = IntelCategoryFilter.ALL,
            originFilter = IntelOriginFilter.USER_PIN,
        )
        assertEquals(listOf("poi-user-pin"), byCode.pois.map { it.poi.id })
        assertTrue(byCode.zones.isEmpty())

        // All maps + BUNKERS category + COMMUNITY origin finds otherMapBunker
        val communityBunkers = filterIntelEntries(
            data = liveData,
            query = "",
            activeMapOnly = false,
            activeMapId = "rebirth-res",
            activeModeId = "RESURGENCE",
            categoryFilter = IntelCategoryFilter.BUNKERS,
            originFilter = IntelOriginFilter.COMMUNITY,
        )
        assertEquals(listOf("poi-other"), communityBunkers.pois.map { it.poi.id })
    }

    @Test
    fun scanPatchMismatchDetectsDeviationsAndNeverAutoPromotes() {
        assertFalse(HistoricalScanReevaluator.computeScanPatchMismatch("season-1-reloaded", "season-1-reloaded"))
        assertFalse(HistoricalScanReevaluator.computeScanPatchMismatch(null, null))
        assertTrue(HistoricalScanReevaluator.computeScanPatchMismatch("season-1", "season-1-reloaded"))
        assertTrue(HistoricalScanReevaluator.computeScanPatchMismatch(null, "season-1-reloaded"))
        assertTrue(HistoricalScanReevaluator.computeScanPatchMismatch("season-1", null))

        // No live match -> UNKNOWN (even if historical scan was VERIFIED)
        assertEquals(
            ScannerTrustStatus.UNKNOWN,
            HistoricalScanReevaluator.resolveLiveTrustStatus(null, null, null, null),
        )

        // Revoked live intel -> UNKNOWN
        val revokedIntel = sampleIntel("i-rev", "p1", "1111", KnowledgeDataOrigin.OFFICIAL, KnowledgeVerificationStatus.REVOKED)
        val revokedAssessment = KnowledgeStatusAssessment("i-rev", true, false, false, false, KnowledgeTrustLevel.NONE, CodeValidityScope.STATIC, KnowledgeFreshnessStatus.REVOKED, "Revoked")
        assertEquals(
            ScannerTrustStatus.UNKNOWN,
            HistoricalScanReevaluator.resolveLiveTrustStatus(null, null, revokedIntel, revokedAssessment),
        )

        // Stale patch live intel -> UNVERIFIED
        val staleIntel = sampleIntel("i-stale", "p1", "1111", KnowledgeDataOrigin.OFFICIAL, KnowledgeVerificationStatus.STALE)
        val staleAssessment = KnowledgeStatusAssessment("i-stale", true, false, false, false, KnowledgeTrustLevel.NONE, CodeValidityScope.STATIC, KnowledgeFreshnessStatus.STALE_PATCH, "Stale")
        assertEquals(
            ScannerTrustStatus.UNVERIFIED,
            HistoricalScanReevaluator.resolveLiveTrustStatus(null, null, staleIntel, staleAssessment),
        )

        // User observation -> OBSERVATION (never VERIFIED)
        val userIntel = sampleIntel("i-user", "p1", "2222", KnowledgeDataOrigin.USER_OBSERVATION, KnowledgeVerificationStatus.USER_OBSERVED)
        val userAssessment = KnowledgeStatusAssessment("i-user", false, false, false, false, KnowledgeTrustLevel.NONE, CodeValidityScope.SEASONAL, KnowledgeFreshnessStatus.UNVERIFIED, "Unverified")
        assertEquals(
            ScannerTrustStatus.OBSERVATION,
            HistoricalScanReevaluator.resolveLiveTrustStatus(null, null, userIntel, userAssessment),
        )
    }

    private fun samplePoi(
        id: String,
        mapId: String,
        modeId: String,
        name: String,
        category: PoiCategory,
        sector: String,
        origin: KnowledgeDataOrigin,
        status: KnowledgeVerificationStatus,
    ) = PoiRecord(
        id = id,
        mapId = mapId,
        modeId = modeId,
        name = name,
        category = category,
        sector = sector,
        normalizedX = null,
        normalizedY = null,
        sourceId = null,
        sourcePublisher = null,
        sourceUrl = null,
        checkedAt = null,
        verificationStatus = status,
        dataOrigin = origin,
        patchId = "season-1-reloaded",
    )

    private fun sampleIntel(
        id: String,
        poiId: String,
        code: String,
        origin: KnowledgeDataOrigin,
        status: KnowledgeVerificationStatus,
    ) = BunkerIntelRecord(
        id = id,
        poiId = poiId,
        accessType = BunkerAccessType.STATIC_CODE,
        accessCode = code,
        instructions = "Test",
        patchId = "season-1-reloaded",
        validityType = CodeValidityScope.STATIC,
        sourceId = null,
        sourcePublisher = null,
        sourceUrl = null,
        confidence = KnowledgeTrustLevel.NONE,
        verificationStatus = status,
        dataOrigin = origin,
        verifiedAt = "2026-12-05",
        freshness = KnowledgeFreshnessStatus.UNVERIFIED,
        isCurrentForPatch = false,
    )
}
