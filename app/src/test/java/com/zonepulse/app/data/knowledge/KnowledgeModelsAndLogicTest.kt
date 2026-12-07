package com.zonepulse.app.data.knowledge

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class KnowledgeModelsAndLogicTest {

    @Test
    fun dynamicAndUnverifiedCodesAreNeverMarkedPermanent() {
        val staticOfficial = sampleIntelRecord(
            accessType = BunkerAccessType.STATIC_CODE,
            validityType = CodeValidityScope.STATIC,
            dataOrigin = KnowledgeDataOrigin.OFFICIAL,
            verificationStatus = KnowledgeVerificationStatus.VERIFIED,
            freshness = KnowledgeFreshnessStatus.CURRENT,
        )
        assertTrue(staticOfficial.isPermanent)
        assertFalse(staticOfficial.isDynamicPerMatch)
        assertFalse(staticOfficial.requiresInMatchVerification)

        val seasonalOfficial = sampleIntelRecord(
            accessType = BunkerAccessType.SEASONAL_CODE,
            validityType = CodeValidityScope.SEASONAL,
            dataOrigin = KnowledgeDataOrigin.OFFICIAL,
            verificationStatus = KnowledgeVerificationStatus.VERIFIED,
            freshness = KnowledgeFreshnessStatus.CURRENT,
        )
        assertFalse(seasonalOfficial.isPermanent)
        assertFalse(seasonalOfficial.isDynamicPerMatch)
        assertFalse(seasonalOfficial.requiresInMatchVerification)

        val dynamicMatchCode = sampleIntelRecord(
            accessType = BunkerAccessType.DYNAMIC_MATCH_CODE,
            validityType = CodeValidityScope.DYNAMIC,
            dataOrigin = KnowledgeDataOrigin.OFFICIAL,
            verificationStatus = KnowledgeVerificationStatus.VERIFIED,
            freshness = KnowledgeFreshnessStatus.DYNAMIC_PER_MATCH,
        )
        assertFalse(dynamicMatchCode.isPermanent)
        assertTrue(dynamicMatchCode.isDynamicPerMatch)
        assertTrue(dynamicMatchCode.requiresInMatchVerification)

        // Even if someone mistakenly tagged a DYNAMIC_MATCH_CODE as STATIC scope, isPermanent stays false
        val mismatchedDynamic = sampleIntelRecord(
            accessType = BunkerAccessType.DYNAMIC_MATCH_CODE,
            validityType = CodeValidityScope.STATIC,
            dataOrigin = KnowledgeDataOrigin.OFFICIAL,
            verificationStatus = KnowledgeVerificationStatus.VERIFIED,
            freshness = KnowledgeFreshnessStatus.DYNAMIC_PER_MATCH,
        )
        assertFalse(mismatchedDynamic.isPermanent)
        assertTrue(mismatchedDynamic.isDynamicPerMatch)

        val userObservedStatic = sampleIntelRecord(
            accessType = BunkerAccessType.STATIC_CODE,
            validityType = CodeValidityScope.STATIC,
            dataOrigin = KnowledgeDataOrigin.USER_OBSERVATION,
            verificationStatus = KnowledgeVerificationStatus.USER_OBSERVED,
            freshness = KnowledgeFreshnessStatus.UNVERIFIED,
        )
        assertFalse(userObservedStatic.isPermanent)
        assertFalse(userObservedStatic.isOfficialVerified)
        assertTrue(userObservedStatic.requiresInMatchVerification)

        val aiSuggestedStatic = sampleIntelRecord(
            accessType = BunkerAccessType.STATIC_CODE,
            validityType = CodeValidityScope.STATIC,
            dataOrigin = KnowledgeDataOrigin.AI_UNVERIFIED,
            verificationStatus = KnowledgeVerificationStatus.AI_SUGGESTED,
            freshness = KnowledgeFreshnessStatus.UNVERIFIED,
        )
        assertFalse(aiSuggestedStatic.isPermanent)
        assertFalse(aiSuggestedStatic.isOfficialVerified)
        assertTrue(aiSuggestedStatic.requiresInMatchVerification)

        val communityStatic = sampleIntelRecord(
            accessType = BunkerAccessType.STATIC_CODE,
            validityType = CodeValidityScope.STATIC,
            dataOrigin = KnowledgeDataOrigin.COMMUNITY_CURATED,
            verificationStatus = KnowledgeVerificationStatus.UNVERIFIED,
            freshness = KnowledgeFreshnessStatus.COMMUNITY_CURATED,
        )
        assertFalse(communityStatic.isPermanent)
        assertFalse(communityStatic.isOfficialVerified)
        assertTrue(communityStatic.requiresInMatchVerification)

        val staleOfficialStatic = sampleIntelRecord(
            accessType = BunkerAccessType.STATIC_CODE,
            validityType = CodeValidityScope.STATIC,
            dataOrigin = KnowledgeDataOrigin.OFFICIAL,
            verificationStatus = KnowledgeVerificationStatus.STALE,
            freshness = KnowledgeFreshnessStatus.STALE_PATCH,
        )
        assertFalse(staleOfficialStatic.isPermanent)
        assertFalse(staleOfficialStatic.isOfficialVerified)
        assertTrue(staleOfficialStatic.requiresInMatchVerification)

        // All 6 conditions satisfied except isCurrentForPatch=false -> must NEVER be permanent
        val mismatchedPatchFlag = sampleIntelRecord(
            accessType = BunkerAccessType.STATIC_CODE,
            validityType = CodeValidityScope.STATIC,
            dataOrigin = KnowledgeDataOrigin.OFFICIAL,
            verificationStatus = KnowledgeVerificationStatus.VERIFIED,
            freshness = KnowledgeFreshnessStatus.CURRENT,
            isCurrentForPatchOverride = false,
        )
        assertFalse(mismatchedPatchFlag.isPermanent)
    }

    @Test
    fun computeFreshnessHandlesPatchChangesAndOriginsCorrectly() {
        // Strict 003D/003E rule: even STATIC requires matching activePatchId to be CURRENT
        assertEquals(
            KnowledgeFreshnessStatus.CURRENT,
            RoomKnowledgeRepository.computeFreshness(
                origin = KnowledgeDataOrigin.OFFICIAL,
                verificationStatus = KnowledgeVerificationStatus.VERIFIED,
                validityType = CodeValidityScope.STATIC,
                accessType = BunkerAccessType.STATIC_CODE,
                intelPatchId = "season-1",
                activePatchId = "season-1",
            ),
        )
        assertEquals(
            KnowledgeFreshnessStatus.STALE_PATCH,
            RoomKnowledgeRepository.computeFreshness(
                origin = KnowledgeDataOrigin.OFFICIAL,
                verificationStatus = KnowledgeVerificationStatus.VERIFIED,
                validityType = CodeValidityScope.STATIC,
                accessType = BunkerAccessType.STATIC_CODE,
                intelPatchId = "season-1",
                activePatchId = "season-2",
            ),
        )
        assertEquals(
            KnowledgeFreshnessStatus.STALE_PATCH,
            RoomKnowledgeRepository.computeFreshness(
                origin = KnowledgeDataOrigin.OFFICIAL,
                verificationStatus = KnowledgeVerificationStatus.VERIFIED,
                validityType = CodeValidityScope.STATIC,
                accessType = BunkerAccessType.STATIC_CODE,
                intelPatchId = "season-1",
                activePatchId = null,
            ),
        )
        assertEquals(
            KnowledgeFreshnessStatus.STALE_PATCH,
            RoomKnowledgeRepository.computeFreshness(
                origin = KnowledgeDataOrigin.OFFICIAL,
                verificationStatus = KnowledgeVerificationStatus.VERIFIED,
                validityType = CodeValidityScope.SEASONAL,
                accessType = BunkerAccessType.SEASONAL_CODE,
                intelPatchId = "season-1",
                activePatchId = "season-2",
            ),
        )
        assertEquals(
            KnowledgeFreshnessStatus.CURRENT,
            RoomKnowledgeRepository.computeFreshness(
                origin = KnowledgeDataOrigin.OFFICIAL,
                verificationStatus = KnowledgeVerificationStatus.VERIFIED,
                validityType = CodeValidityScope.SEASONAL,
                accessType = BunkerAccessType.SEASONAL_CODE,
                intelPatchId = "season-2",
                activePatchId = "season-2",
            ),
        )
        assertEquals(
            KnowledgeFreshnessStatus.DYNAMIC_PER_MATCH,
            RoomKnowledgeRepository.computeFreshness(
                origin = KnowledgeDataOrigin.OFFICIAL,
                verificationStatus = KnowledgeVerificationStatus.VERIFIED,
                validityType = CodeValidityScope.DYNAMIC,
                accessType = BunkerAccessType.DYNAMIC_MATCH_CODE,
                intelPatchId = "season-2",
                activePatchId = "season-2",
            ),
        )
        assertEquals(
            KnowledgeFreshnessStatus.COMMUNITY_CURATED,
            RoomKnowledgeRepository.computeFreshness(
                origin = KnowledgeDataOrigin.COMMUNITY_CURATED,
                verificationStatus = KnowledgeVerificationStatus.UNVERIFIED,
                validityType = CodeValidityScope.STATIC,
                accessType = BunkerAccessType.STATIC_CODE,
                intelPatchId = "season-2",
                activePatchId = "season-2",
            ),
        )
        assertEquals(
            KnowledgeFreshnessStatus.STALE_PATCH,
            RoomKnowledgeRepository.computeFreshness(
                origin = KnowledgeDataOrigin.COMMUNITY_CURATED,
                verificationStatus = KnowledgeVerificationStatus.UNVERIFIED,
                validityType = CodeValidityScope.STATIC,
                accessType = BunkerAccessType.STATIC_CODE,
                intelPatchId = "season-1",
                activePatchId = "season-2",
            ),
        )
        assertEquals(
            KnowledgeFreshnessStatus.STALE_PATCH,
            RoomKnowledgeRepository.computeFreshness(
                origin = KnowledgeDataOrigin.COMMUNITY_CURATED,
                verificationStatus = KnowledgeVerificationStatus.UNVERIFIED,
                validityType = CodeValidityScope.STATIC,
                accessType = BunkerAccessType.STATIC_CODE,
                intelPatchId = "season-2",
                activePatchId = null,
            ),
        )
        assertEquals(
            KnowledgeFreshnessStatus.STALE_PATCH,
            RoomKnowledgeRepository.computeFreshness(
                origin = KnowledgeDataOrigin.COMMUNITY_CURATED,
                verificationStatus = KnowledgeVerificationStatus.UNVERIFIED,
                validityType = CodeValidityScope.STATIC,
                accessType = BunkerAccessType.STATIC_CODE,
                intelPatchId = "season-2",
                activePatchId = "   ",
            ),
        )
        assertEquals(
            KnowledgeFreshnessStatus.STALE_PATCH,
            RoomKnowledgeRepository.computeFreshness(
                origin = KnowledgeDataOrigin.COMMUNITY_CURATED,
                verificationStatus = KnowledgeVerificationStatus.UNVERIFIED,
                validityType = CodeValidityScope.STATIC,
                accessType = BunkerAccessType.STATIC_CODE,
                intelPatchId = "",
                activePatchId = "season-2",
            ),
        )
        assertEquals(
            KnowledgeFreshnessStatus.STALE_PATCH,
            RoomKnowledgeRepository.computeFreshness(
                origin = KnowledgeDataOrigin.COMMUNITY_CURATED,
                verificationStatus = KnowledgeVerificationStatus.STALE,
                validityType = CodeValidityScope.STATIC,
                accessType = BunkerAccessType.STATIC_CODE,
                intelPatchId = "season-2",
                activePatchId = "season-2",
            ),
        )
        assertEquals(
            KnowledgeFreshnessStatus.REVOKED,
            RoomKnowledgeRepository.computeFreshness(
                origin = KnowledgeDataOrigin.COMMUNITY_CURATED,
                verificationStatus = KnowledgeVerificationStatus.REVOKED,
                validityType = CodeValidityScope.STATIC,
                accessType = BunkerAccessType.STATIC_CODE,
                intelPatchId = "season-1",
                activePatchId = "season-2",
            ),
        )
        assertEquals(
            KnowledgeFreshnessStatus.REVOKED,
            RoomKnowledgeRepository.computeFreshness(
                origin = KnowledgeDataOrigin.COMMUNITY_CURATED,
                verificationStatus = KnowledgeVerificationStatus.REVOKED,
                validityType = CodeValidityScope.STATIC,
                accessType = BunkerAccessType.STATIC_CODE,
                intelPatchId = "season-2",
                activePatchId = "season-2",
            ),
        )
        assertEquals(
            KnowledgeFreshnessStatus.UNVERIFIED,
            RoomKnowledgeRepository.computeFreshness(
                origin = KnowledgeDataOrigin.USER_OBSERVATION,
                verificationStatus = KnowledgeVerificationStatus.USER_OBSERVED,
                validityType = CodeValidityScope.STATIC,
                accessType = BunkerAccessType.STATIC_CODE,
                intelPatchId = "season-2",
                activePatchId = "season-2",
            ),
        )
        assertEquals(
            KnowledgeFreshnessStatus.REVOKED,
            RoomKnowledgeRepository.computeFreshness(
                origin = KnowledgeDataOrigin.OFFICIAL,
                verificationStatus = KnowledgeVerificationStatus.REVOKED,
                validityType = CodeValidityScope.STATIC,
                accessType = BunkerAccessType.STATIC_CODE,
                intelPatchId = "season-2",
                activePatchId = "season-2",
            ),
        )
    }

    @Test
    fun aliasParsingAndWordBoundaryMatchingWorkAccurately() {
        assertEquals(
            listOf("Bunker 01", "Bunker One", "Red Access"),
            RoomKnowledgeRepository.parseAlternativeSpellings("Bunker 01| Bunker One , Red Access | Bunker 01 "),
        )
        assertTrue(RoomKnowledgeRepository.matchesWordBoundaryOrExact("ENTER BUNKER 01 KEYPAD", "bunker 01"))
        assertTrue(RoomKnowledgeRepository.matchesWordBoundaryOrExact("Bunker   01", "bunker 01"))
        assertFalse(RoomKnowledgeRepository.matchesWordBoundaryOrExact("BUNKER 012", "bunker 01"))
        assertFalse(RoomKnowledgeRepository.matchesWordBoundaryOrExact("SUBUNKER 01", "bunker 01"))
        assertFalse(RoomKnowledgeRepository.matchesWordBoundaryOrExact("ANY TEXT", "   "))
    }

    @Test
    fun enumStorageConversionsFallbackSafely() {
        assertEquals(PoiCategory.BUNKER, PoiCategory.fromStorage("bunker"))
        assertEquals(PoiCategory.KEY_LOCATION, PoiCategory.fromStorage("key_location"))
        assertEquals(PoiCategory.BOSS, PoiCategory.fromStorage("boss"))
        assertEquals(PoiCategory.HAZARD_POINT, PoiCategory.fromStorage("hazard_point"))
        assertEquals(PoiCategory.MISSION, PoiCategory.fromStorage("mission"))
        assertEquals(PoiCategory.EXFIL, PoiCategory.fromStorage("exfil"))
        assertEquals(PoiCategory.BUILDING, PoiCategory.fromStorage("building"))
        assertEquals(PoiCategory.OTHER, PoiCategory.fromStorage("unknown_cat"))
        assertEquals(MapZoneType.BOSS_ZONE, MapZoneType.fromStorage("boss_zone"))
        assertEquals(MapZoneType.OTHER, MapZoneType.fromStorage("bogus"))
        assertEquals(RecognitionTargetType.MAP_ZONE, RecognitionTargetType.fromStorage("map_zone"))
        assertEquals(KnowledgeDataOrigin.COMMUNITY_CURATED, KnowledgeDataOrigin.fromStorage("community_curated"))
        assertEquals(CodeValidityScope.DYNAMIC, CodeValidityScope.fromStorage("bogus"))
        assertEquals(KnowledgeDataOrigin.AI_UNVERIFIED, KnowledgeDataOrigin.fromStorage("something_else"))
        assertEquals(KnowledgeTrustLevel.A, KnowledgeTrustLevel.fromStorage("high"))
        assertEquals(KnowledgeTrustLevel.NONE, KnowledgeTrustLevel.fromStorage(null))
    }

    private fun sampleIntelRecord(
        accessType: BunkerAccessType,
        validityType: CodeValidityScope,
        dataOrigin: KnowledgeDataOrigin,
        verificationStatus: KnowledgeVerificationStatus,
        freshness: KnowledgeFreshnessStatus,
        isCurrentForPatchOverride: Boolean = freshness == KnowledgeFreshnessStatus.CURRENT,
    ) = BunkerIntelRecord(
        id = "intel-1",
        poiId = "poi-1",
        accessType = accessType,
        accessCode = "1234",
        instructions = "Test instructions",
        patchId = "season-1-reloaded",
        validityType = validityType,
        sourceId = if (dataOrigin == KnowledgeDataOrigin.OFFICIAL) "src-1" else null,
        sourcePublisher = if (dataOrigin == KnowledgeDataOrigin.OFFICIAL) "Official" else null,
        sourceUrl = null,
        confidence = KnowledgeTrustLevel.A,
        verificationStatus = verificationStatus,
        dataOrigin = dataOrigin,
        verifiedAt = "2026-12-05",
        freshness = freshness,
        isCurrentForPatch = isCurrentForPatchOverride,
    )
}
