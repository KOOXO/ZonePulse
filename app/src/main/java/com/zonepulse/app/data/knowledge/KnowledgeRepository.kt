package com.zonepulse.app.data.knowledge

import kotlinx.coroutines.flow.Flow

/**
 * Shared Knowledge Engine contract used by Scanner, Map, and Arsenal.
 * Guarantees separation between OFFICIAL verified facts, COMMUNITY_CURATED entries,
 * and USER_OBSERVATION / AI_UNVERIFIED entries, as well as strict distinction between
 * STATIC, SEASONAL, and DYNAMIC access codes.
 */
interface KnowledgeRepository {
    fun observePois(
        mapId: String,
        modeId: String,
        includeUnverified: Boolean = false,
        layerId: String? = null,
    ): Flow<List<PoiRecord>>

    fun observePoisSeparated(
        mapId: String,
        modeId: String,
        layerId: String? = null,
    ): Flow<OfficialVsUnverifiedPois>

    fun observeMapZones(
        mapId: String,
        modeId: String,
        includeUnverified: Boolean = false,
        layerId: String? = null,
    ): Flow<List<MapZoneRecord>>

    fun observeMapZonesSeparated(
        mapId: String,
        modeId: String,
        layerId: String? = null,
    ): Flow<OfficialVsUnverifiedZones>

    fun observeBunkerIntelForPoi(
        poiId: String,
        activePatchId: String? = null,
    ): Flow<OfficialVsUnverifiedIntel>

    fun observeBunkerIntelForMap(
        mapId: String,
        modeId: String,
        activePatchId: String? = null,
    ): Flow<List<BunkerWithPoi>>

    suspend fun resolveAliases(
        rawText: String,
        languageCode: String? = null,
        recognitionTypes: Set<RecognitionType> = emptySet(),
    ): List<AliasResolution>

    suspend fun searchKnowledge(
        query: String,
        modeId: String? = null,
        mapId: String? = null,
        languageCode: String? = null,
        activePatchId: String? = null,
    ): List<KnowledgeMatch>

    suspend fun evaluateIntelStatus(
        intelId: String,
        activePatchId: String? = null,
    ): KnowledgeStatusAssessment?

    fun assessIntelStatus(
        record: BunkerIntelRecord,
        activePatchId: String?,
    ): KnowledgeStatusAssessment

    /**
     * Records a local player observation or unverified AI suggestion without ever writing OFFICIAL status.
     */
    suspend fun saveUnverifiedPoiObservation(
        id: String,
        mapId: String,
        modeId: String,
        name: String,
        category: PoiCategory,
        sector: String,
        normalizedX: Double? = null,
        normalizedY: Double? = null,
        isAiSuggestion: Boolean = false,
        patchId: String = "",
        layerId: String = "surface",
        subCategory: String = "",
        notes: String = "",
        updatedAt: String = "",
    )

    /**
     * Records a community-curated or unverified/user/AI map zone after strict [GeometryValidator] checks.
     */
    suspend fun saveNonOfficialMapZone(
        id: String,
        mapId: String,
        modeId: String,
        layerId: String = "surface",
        name: String,
        zoneType: MapZoneType,
        shapeType: GeometryShapeType,
        geometryJson: String,
        centerX: Double? = null,
        centerY: Double? = null,
        radius: Double? = null,
        colorToken: String = "amber",
        notes: String = "",
        dataOrigin: KnowledgeDataOrigin,
        patchId: String = "",
        updatedAt: String = "",
        sourceId: String? = null,
    )

    /**
     * Records an unverified bunker/code observation or AI suggestion strictly isolated from OFFICIAL facts.
     */
    suspend fun saveUnverifiedBunkerObservation(
        id: String,
        poiId: String,
        accessType: BunkerAccessType,
        accessCode: String,
        instructions: String,
        patchId: String,
        validityType: CodeValidityScope,
        observedAt: String,
        isAiSuggestion: Boolean = false,
    )

    fun observeAllPois(
        mapId: String? = null,
        modeId: String? = null,
    ): Flow<List<PoiRecord>>

    fun observeAllBunkersWithPoi(
        mapId: String? = null,
        modeId: String? = null,
        activePatchId: String? = null,
    ): Flow<List<BunkerWithPoi>>

    fun observeAllMapZones(
        mapId: String? = null,
        modeId: String? = null,
    ): Flow<List<MapZoneRecord>>

    suspend fun getPoiById(poiId: String): PoiRecord?

    suspend fun getBunkerIntelById(
        intelId: String,
        activePatchId: String? = null,
    ): BunkerIntelRecord?

    /**
     * Strictly guarded deletion of a personal USER_OBSERVATION POI pin.
     * Aborts if origin != USER_OBSERVATION or if any non-USER_OBSERVATION child intel/alias depends on it.
     */
    suspend fun deleteUserPoiObservation(poiId: String): ObservationDeleteResult

    /**
     * Strictly guarded deletion of a personal USER_OBSERVATION bunker/access note.
     */
    suspend fun deleteUserBunkerObservation(intelId: String): ObservationDeleteResult

    /**
     * Strictly guarded deletion of a personal USER_OBSERVATION map zone.
     */
    suspend fun deleteUserMapZoneObservation(zoneId: String): ObservationDeleteResult
}
