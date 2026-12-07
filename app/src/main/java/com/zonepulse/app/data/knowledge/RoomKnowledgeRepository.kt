package com.zonepulse.app.data.knowledge

import com.zonepulse.app.data.BunkerIntelEntity
import com.zonepulse.app.data.CatalogStateEntity
import com.zonepulse.app.data.ContentSourceEntity
import com.zonepulse.app.data.GameCatalogDao
import com.zonepulse.app.data.MapZoneEntity
import com.zonepulse.app.data.PoiEntity
import com.zonepulse.app.data.map.MapGeometryRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class RoomKnowledgeRepository @Inject constructor(
    private val knowledgeDao: KnowledgeDao,
    private val catalogDao: GameCatalogDao,
    private val mapGeometryRepository: MapGeometryRepository,
) : KnowledgeRepository {

    constructor(
        knowledgeDao: KnowledgeDao,
        catalogDao: GameCatalogDao,
    ) : this(
        knowledgeDao = knowledgeDao,
        catalogDao = catalogDao,
        mapGeometryRepository = NoOpMapGeometryRepository,
    )

    private object NoOpMapGeometryRepository : MapGeometryRepository {
        override suspend fun loadGeometry(mapId: String, modeId: String) = null
        override suspend fun getRenderableGeometry(mapId: String, modeId: String) = null
        override suspend fun getAllGeometries() = emptyList<com.zonepulse.app.data.map.MapGeometryPackage>()
    }

    override fun observePois(
        mapId: String,
        modeId: String,
        includeUnverified: Boolean,
        layerId: String?,
    ): Flow<List<PoiRecord>> {
        val cleanMapId = mapId.trim()
        val normalizedMode = modeId.trim().uppercase(Locale.ROOT)
        val cleanLayer = layerId?.trim()?.takeIf { it.isNotEmpty() }
        val poisFlow = when {
            includeUnverified && cleanLayer != null ->
                knowledgeDao.observePoisForMapModeAndLayer(cleanMapId, normalizedMode, cleanLayer)
            includeUnverified ->
                knowledgeDao.observePoisForMapAndMode(cleanMapId, normalizedMode)
            cleanLayer != null ->
                knowledgeDao.observeOfficialPoisForMapModeAndLayer(cleanMapId, normalizedMode, cleanLayer)
            else ->
                knowledgeDao.observeOfficialPoisForMapAndMode(cleanMapId, normalizedMode)
        }
        return combine(poisFlow, catalogDao.observeSources()) { pois, sources ->
            val sourcesById = sources.associateBy(ContentSourceEntity::id)
            pois.map { it.toRecord(sourcesById[it.sourceId]) }
        }
    }

    override fun observePoisSeparated(
        mapId: String,
        modeId: String,
        layerId: String?,
    ): Flow<OfficialVsUnverifiedPois> {
        val cleanMapId = mapId.trim()
        val normalizedMode = modeId.trim().uppercase(Locale.ROOT)
        val cleanLayer = layerId?.trim()?.takeIf { it.isNotEmpty() }
        val poisFlow = if (cleanLayer != null) {
            knowledgeDao.observePoisForMapModeAndLayer(cleanMapId, normalizedMode, cleanLayer)
        } else {
            knowledgeDao.observePoisForMapAndMode(cleanMapId, normalizedMode)
        }
        return combine(poisFlow, catalogDao.observeSources()) { pois, sources ->
            val sourcesById = sources.associateBy(ContentSourceEntity::id)
            val records = pois.map { it.toRecord(sourcesById[it.sourceId]) }
            OfficialVsUnverifiedPois(
                officialVerified = records.filter { it.isOfficialVerified },
                unverifiedObservations = records.filter {
                    !it.isOfficialVerified && it.dataOrigin != KnowledgeDataOrigin.COMMUNITY_CURATED
                },
                communityCurated = records.filter { it.dataOrigin == KnowledgeDataOrigin.COMMUNITY_CURATED },
            )
        }
    }

    override fun observeMapZones(
        mapId: String,
        modeId: String,
        includeUnverified: Boolean,
        layerId: String?,
    ): Flow<List<MapZoneRecord>> {
        val cleanMapId = mapId.trim()
        val normalizedMode = modeId.trim().uppercase(Locale.ROOT)
        val cleanLayer = layerId?.trim()?.takeIf { it.isNotEmpty() }
        val zonesFlow = when {
            includeUnverified && cleanLayer != null ->
                knowledgeDao.observeMapZonesForMapModeAndLayer(cleanMapId, normalizedMode, cleanLayer)
            includeUnverified ->
                knowledgeDao.observeMapZonesForMapAndMode(cleanMapId, normalizedMode)
            cleanLayer != null ->
                knowledgeDao.observeOfficialMapZonesForMapModeAndLayer(cleanMapId, normalizedMode, cleanLayer)
            else ->
                knowledgeDao.observeOfficialMapZonesForMapAndMode(cleanMapId, normalizedMode)
        }
        return combine(zonesFlow, catalogDao.observeSources()) { zones, sources ->
            val sourcesById = sources.associateBy(ContentSourceEntity::id)
            val aspectRatio = resolveMapAspectRatio(cleanMapId, normalizedMode)
            zones.mapNotNull { it.toRecordOrNull(sourcesById[it.sourceId], aspectRatio) }
        }
    }

    override fun observeMapZonesSeparated(
        mapId: String,
        modeId: String,
        layerId: String?,
    ): Flow<OfficialVsUnverifiedZones> {
        val cleanMapId = mapId.trim()
        val normalizedMode = modeId.trim().uppercase(Locale.ROOT)
        val cleanLayer = layerId?.trim()?.takeIf { it.isNotEmpty() }
        val zonesFlow = if (cleanLayer != null) {
            knowledgeDao.observeMapZonesForMapModeAndLayer(cleanMapId, normalizedMode, cleanLayer)
        } else {
            knowledgeDao.observeMapZonesForMapAndMode(cleanMapId, normalizedMode)
        }
        return combine(zonesFlow, catalogDao.observeSources()) { zones, sources ->
            val sourcesById = sources.associateBy(ContentSourceEntity::id)
            val aspectRatio = resolveMapAspectRatio(cleanMapId, normalizedMode)
            val records = zones.mapNotNull { it.toRecordOrNull(sourcesById[it.sourceId], aspectRatio) }
            OfficialVsUnverifiedZones(
                officialVerified = records.filter { it.isOfficialVerified },
                unverifiedObservations = records.filter {
                    !it.isOfficialVerified && it.dataOrigin != KnowledgeDataOrigin.COMMUNITY_CURATED
                },
                communityCurated = records.filter { it.dataOrigin == KnowledgeDataOrigin.COMMUNITY_CURATED },
            )
        }
    }

    override fun observeBunkerIntelForPoi(
        poiId: String,
        activePatchId: String?,
    ): Flow<OfficialVsUnverifiedIntel> = combine(
        knowledgeDao.observeBunkerIntelForPoi(poiId.trim()),
        catalogDao.observeSources(),
        catalogDao.observeCatalogState(),
    ) { entries, sources, catalogState ->
        val resolvedPatchId = activePatchId?.takeIf { it.isNotBlank() } ?: catalogState?.patchId
        val sourcesById = sources.associateBy(ContentSourceEntity::id)
        val records = entries.map { it.toRecord(sourcesById[it.sourceId], resolvedPatchId) }
        OfficialVsUnverifiedIntel(
            officialVerified = records.filter { it.isOfficialVerified },
            unverifiedObservations = records.filter {
                !it.isOfficialVerified && it.dataOrigin != KnowledgeDataOrigin.COMMUNITY_CURATED
            },
            communityCurated = records.filter { it.dataOrigin == KnowledgeDataOrigin.COMMUNITY_CURATED },
        )
    }

    override fun observeBunkerIntelForMap(
        mapId: String,
        modeId: String,
        activePatchId: String?,
    ): Flow<List<BunkerWithPoi>> {
        val normalizedMode = modeId.trim().uppercase(Locale.ROOT)
        return combine(
            knowledgeDao.observePoisForMapAndMode(mapId.trim(), normalizedMode),
            knowledgeDao.observeBunkerIntelForMapAndMode(mapId.trim(), normalizedMode),
            catalogDao.observeSources(),
            catalogDao.observeCatalogState(),
        ) { pois, intelList, sources, catalogState ->
            val resolvedPatchId = activePatchId?.takeIf { it.isNotBlank() } ?: catalogState?.patchId
            val sourcesById = sources.associateBy(ContentSourceEntity::id)
            val intelByPoiId = intelList.groupBy(BunkerIntelEntity::poiId)
            pois.mapNotNull { poiEntity ->
                val rawIntel = intelByPoiId[poiEntity.id].orEmpty()
                val isBunkerPoi = PoiCategory.fromStorage(poiEntity.category) in BUNKER_CATEGORIES
                if (rawIntel.isEmpty() && !isBunkerPoi) {
                    return@mapNotNull null
                }
                val records = rawIntel.map { it.toRecord(sourcesById[it.sourceId], resolvedPatchId) }
                BunkerWithPoi(
                    poi = poiEntity.toRecord(sourcesById[poiEntity.sourceId]),
                    intel = OfficialVsUnverifiedIntel(
                        officialVerified = records.filter { it.isOfficialVerified },
                        unverifiedObservations = records.filter {
                            !it.isOfficialVerified && it.dataOrigin != KnowledgeDataOrigin.COMMUNITY_CURATED
                        },
                        communityCurated = records.filter { it.dataOrigin == KnowledgeDataOrigin.COMMUNITY_CURATED },
                    ),
                )
            }
        }
    }

    override suspend fun resolveAliases(
        rawText: String,
        languageCode: String?,
        recognitionTypes: Set<RecognitionType>,
    ): List<AliasResolution> {
        val cleaned = rawText.trim()
        if (cleaned.isEmpty()) return emptyList()
        val lang = languageCode?.trim()?.lowercase(Locale.ROOT)?.takeIf { it.isNotEmpty() }
        val aliases = knowledgeDao.getAllActiveAliases()
        return aliases.mapNotNull { alias ->
            val recType = RecognitionType.fromStorage(alias.recognitionType)
            if (recognitionTypes.isNotEmpty() && recType !in recognitionTypes) {
                return@mapNotNull null
            }
            val aliasLang = alias.languageCode.trim().lowercase(Locale.ROOT)
            if (lang != null && aliasLang != "all" && aliasLang != "*" && aliasLang != lang) {
                return@mapNotNull null
            }
            val alternatives = parseAlternativeSpellings(alias.alternativeSpellings)
            val candidates = (listOf(alias.canonicalTerm) + alternatives)
                .map { it.trim() }
                .filter { it.isNotEmpty() }
            val matchedToken = candidates.firstOrNull { token ->
                matchesWordBoundaryOrExact(cleaned, token)
            } ?: return@mapNotNull null

            AliasResolution(
                aliasId = alias.id,
                canonicalTerm = alias.canonicalTerm,
                matchedToken = matchedToken,
                alternativeSpellings = alternatives,
                targetId = alias.targetId,
                targetType = RecognitionTargetType.fromStorage(alias.targetType),
                recognitionType = recType,
                languageCode = alias.languageCode,
                dataOrigin = KnowledgeDataOrigin.fromStorage(alias.dataOrigin),
                verificationStatus = KnowledgeVerificationStatus.fromStorage(alias.verificationStatus),
            )
        }.sortedWith(
            compareByDescending<AliasResolution> { it.isOfficial }
                .thenByDescending { it.matchedToken.length }
                .thenBy { it.canonicalTerm },
        )
    }

    override suspend fun searchKnowledge(
        query: String,
        modeId: String?,
        mapId: String?,
        languageCode: String?,
        activePatchId: String?,
    ): List<KnowledgeMatch> {
        val cleanQuery = query.trim()
        if (cleanQuery.isEmpty()) return emptyList()

        val normalizedMode = modeId?.trim()?.uppercase(Locale.ROOT)?.takeIf { it.isNotEmpty() }
        val cleanMapId = mapId?.trim()?.takeIf { it.isNotEmpty() }
        val sourcesById = catalogDao.observeSources().first().associateBy(ContentSourceEntity::id)
        val catalogState: CatalogStateEntity? = catalogDao.observeCatalogState().first()
        val resolvedPatchId = activePatchId?.takeIf { it.isNotBlank() } ?: catalogState?.patchId

        val results = LinkedHashMap<String, KnowledgeMatch>()

        // 1. Alias resolutions (highest precision for OCR / tactical terms)
        val aliasMatches = resolveAliases(cleanQuery, languageCode = languageCode)
        for (resolution in aliasMatches) {
            when (resolution.targetType) {
                RecognitionTargetType.POI -> {
                    val poi = knowledgeDao.getPoiById(resolution.targetId) ?: continue
                    if (poi.verificationStatus == "REVOKED") continue
                    if (normalizedMode != null && poi.modeId != normalizedMode) continue
                    if (cleanMapId != null && poi.mapId != cleanMapId) continue
                    val record = poi.toRecord(sourcesById[poi.sourceId])
                    results.putIfAbsent(
                        "POI:${record.id}",
                        KnowledgeMatch(
                            targetId = record.id,
                            targetType = RecognitionTargetType.POI,
                            title = record.name,
                            subtitle = "${record.category.name} · ${record.sector.ifBlank { record.mapId }}",
                            modeId = record.modeId,
                            mapId = record.mapId,
                            matchedBy = "alias:${resolution.matchedToken}",
                            dataOrigin = record.dataOrigin,
                            verificationStatus = record.verificationStatus,
                            trustLevel = if (record.isOfficialVerified) KnowledgeTrustLevel.A else KnowledgeTrustLevel.NONE,
                            poi = record,
                        ),
                    )
                }

                RecognitionTargetType.MAP_ZONE -> {
                    val zone = knowledgeDao.getMapZoneById(resolution.targetId) ?: continue
                    if (zone.verificationStatus == "REVOKED") continue
                    if (normalizedMode != null && zone.modeId != normalizedMode) continue
                    if (cleanMapId != null && zone.mapId != cleanMapId) continue
                    val aspectRatio = resolveMapAspectRatio(zone.mapId, zone.modeId)
                    val record = zone.toRecordOrNull(sourcesById[zone.sourceId], aspectRatio) ?: continue
                    results.putIfAbsent(
                        "MAP_ZONE:${record.id}",
                        KnowledgeMatch(
                            targetId = record.id,
                            targetType = RecognitionTargetType.MAP_ZONE,
                            title = record.name,
                            subtitle = "${record.zoneType.name} · ${record.layerId}",
                            modeId = record.modeId,
                            mapId = record.mapId,
                            matchedBy = "alias:${resolution.matchedToken}",
                            dataOrigin = record.dataOrigin,
                            verificationStatus = record.verificationStatus,
                            trustLevel = if (record.isOfficialVerified) KnowledgeTrustLevel.A else KnowledgeTrustLevel.NONE,
                            mapZone = record,
                        ),
                    )
                }

                RecognitionTargetType.BUNKER_INTEL -> {
                    val intel = knowledgeDao.getBunkerIntelById(resolution.targetId) ?: continue
                    if (intel.verificationStatus == "REVOKED") continue
                    val poi = knowledgeDao.getPoiById(intel.poiId)
                    if (normalizedMode != null && poi != null && poi.modeId != normalizedMode) continue
                    if (cleanMapId != null && poi != null && poi.mapId != cleanMapId) continue
                    val intelRecord = intel.toRecord(sourcesById[intel.sourceId], resolvedPatchId)
                    val poiRecord = poi?.toRecord(sourcesById[poi.sourceId])
                    results.putIfAbsent(
                        "BUNKER_INTEL:${intelRecord.id}",
                        KnowledgeMatch(
                            targetId = intelRecord.id,
                            targetType = RecognitionTargetType.BUNKER_INTEL,
                            title = poiRecord?.name ?: resolution.canonicalTerm,
                            subtitle = intelRecord.accessCode.ifBlank { intelRecord.accessType.name },
                            modeId = poiRecord?.modeId,
                            mapId = poiRecord?.mapId,
                            matchedBy = "alias:${resolution.matchedToken}",
                            dataOrigin = intelRecord.dataOrigin,
                            verificationStatus = intelRecord.verificationStatus,
                            trustLevel = intelRecord.confidence,
                            poi = poiRecord,
                            bunkerIntel = intelRecord,
                        ),
                    )
                }

                RecognitionTargetType.MAP -> {
                    val map = catalogDao.getMapById(resolution.targetId) ?: continue
                    if (normalizedMode != null && map.modeId != normalizedMode) continue
                    if (cleanMapId != null && map.id != cleanMapId) continue
                    results.putIfAbsent(
                        "MAP:${map.id}",
                        KnowledgeMatch(
                            targetId = map.id,
                            targetType = RecognitionTargetType.MAP,
                            title = map.name,
                            subtitle = "${map.modeId} · ${map.availabilityStatus}",
                            modeId = map.modeId,
                            mapId = map.id,
                            matchedBy = "alias:${resolution.matchedToken}",
                            dataOrigin = resolution.dataOrigin,
                            verificationStatus = resolution.verificationStatus,
                            trustLevel = if (resolution.isOfficial) KnowledgeTrustLevel.A else KnowledgeTrustLevel.NONE,
                        ),
                    )
                }

                else -> {
                    results.putIfAbsent(
                        "${resolution.targetType.name}:${resolution.targetId}",
                        KnowledgeMatch(
                            targetId = resolution.targetId,
                            targetType = resolution.targetType,
                            title = resolution.canonicalTerm,
                            subtitle = resolution.recognitionType.name,
                            modeId = normalizedMode,
                            mapId = cleanMapId,
                            matchedBy = "alias:${resolution.matchedToken}",
                            dataOrigin = resolution.dataOrigin,
                            verificationStatus = resolution.verificationStatus,
                            trustLevel = if (resolution.isOfficial) KnowledgeTrustLevel.A else KnowledgeTrustLevel.NONE,
                        ),
                    )
                }
            }
        }

        // 2. Direct POI matches
        knowledgeDao.searchPoisByText(cleanQuery).forEach { poi ->
            if (normalizedMode != null && poi.modeId != normalizedMode) return@forEach
            if (cleanMapId != null && poi.mapId != cleanMapId) return@forEach
            val record = poi.toRecord(sourcesById[poi.sourceId])
            results.putIfAbsent(
                "POI:${record.id}",
                KnowledgeMatch(
                    targetId = record.id,
                    targetType = RecognitionTargetType.POI,
                    title = record.name,
                    subtitle = "${record.category.name} · ${record.sector.ifBlank { record.mapId }}",
                    modeId = record.modeId,
                    mapId = record.mapId,
                    matchedBy = "poi_text",
                    dataOrigin = record.dataOrigin,
                    verificationStatus = record.verificationStatus,
                    trustLevel = if (record.isOfficialVerified) KnowledgeTrustLevel.A else KnowledgeTrustLevel.NONE,
                    poi = record,
                ),
            )
        }

        // 3. Direct MapZone matches
        knowledgeDao.searchMapZonesByText(cleanQuery).forEach { zone ->
            if (normalizedMode != null && zone.modeId != normalizedMode) return@forEach
            if (cleanMapId != null && zone.mapId != cleanMapId) return@forEach
            val aspectRatio = resolveMapAspectRatio(zone.mapId, zone.modeId)
            val record = zone.toRecordOrNull(sourcesById[zone.sourceId], aspectRatio) ?: return@forEach
            results.putIfAbsent(
                "MAP_ZONE:${record.id}",
                KnowledgeMatch(
                    targetId = record.id,
                    targetType = RecognitionTargetType.MAP_ZONE,
                    title = record.name,
                    subtitle = "${record.zoneType.name} · ${record.layerId}",
                    modeId = record.modeId,
                    mapId = record.mapId,
                    matchedBy = "zone_text",
                    dataOrigin = record.dataOrigin,
                    verificationStatus = record.verificationStatus,
                    trustLevel = if (record.isOfficialVerified) KnowledgeTrustLevel.A else KnowledgeTrustLevel.NONE,
                    mapZone = record,
                ),
            )
        }

        // 4. Direct Bunker Intel matches
        knowledgeDao.searchBunkerIntelByText(cleanQuery).forEach { intel ->
            val poi = knowledgeDao.getPoiById(intel.poiId)
            if (normalizedMode != null && poi != null && poi.modeId != normalizedMode) return@forEach
            if (cleanMapId != null && poi != null && poi.mapId != cleanMapId) return@forEach
            val intelRecord = intel.toRecord(sourcesById[intel.sourceId], resolvedPatchId)
            val poiRecord = poi?.toRecord(sourcesById[poi.sourceId])
            results.putIfAbsent(
                "BUNKER_INTEL:${intelRecord.id}",
                KnowledgeMatch(
                    targetId = intelRecord.id,
                    targetType = RecognitionTargetType.BUNKER_INTEL,
                    title = poiRecord?.name ?: intelRecord.poiId,
                    subtitle = intelRecord.accessCode.ifBlank { intelRecord.accessType.name },
                    modeId = poiRecord?.modeId,
                    mapId = poiRecord?.mapId,
                    matchedBy = "bunker_text",
                    dataOrigin = intelRecord.dataOrigin,
                    verificationStatus = intelRecord.verificationStatus,
                    trustLevel = intelRecord.confidence,
                    poi = poiRecord,
                    bunkerIntel = intelRecord,
                ),
            )
        }

        // 5. Shared catalog lookups (Weapons & Active Maps)
        catalogDao.observeWeapons().first()
            .filter { it.name.contains(cleanQuery, ignoreCase = true) }
            .forEach { weapon ->
                results.putIfAbsent(
                    "WEAPON:${weapon.id}",
                    KnowledgeMatch(
                        targetId = weapon.id,
                        targetType = RecognitionTargetType.WEAPON,
                        title = weapon.name,
                        subtitle = weapon.weaponClass,
                        modeId = normalizedMode,
                        mapId = null,
                        matchedBy = "weapon_catalog",
                        dataOrigin = KnowledgeDataOrigin.OFFICIAL,
                        verificationStatus = KnowledgeVerificationStatus.VERIFIED,
                        trustLevel = KnowledgeTrustLevel.A,
                    ),
                )
            }

        catalogDao.observeMaps().first()
            .filter {
                (normalizedMode == null || it.modeId == normalizedMode) &&
                    it.name.contains(cleanQuery, ignoreCase = true)
            }
            .forEach { map ->
                results.putIfAbsent(
                    "MAP:${map.id}",
                    KnowledgeMatch(
                        targetId = map.id,
                        targetType = RecognitionTargetType.MAP,
                        title = map.name,
                        subtitle = map.modeId,
                        modeId = map.modeId,
                        mapId = map.id,
                        matchedBy = "map_catalog",
                        dataOrigin = KnowledgeDataOrigin.OFFICIAL,
                        verificationStatus = KnowledgeVerificationStatus.VERIFIED,
                        trustLevel = KnowledgeTrustLevel.A,
                    ),
                )
            }

        return results.values.sortedWith(
            compareByDescending<KnowledgeMatch> { it.dataOrigin == KnowledgeDataOrigin.OFFICIAL }
                .thenBy { it.verificationStatus != KnowledgeVerificationStatus.VERIFIED }
                .thenBy { it.title },
        )
    }

    override suspend fun evaluateIntelStatus(
        intelId: String,
        activePatchId: String?,
    ): KnowledgeStatusAssessment? {
        val entity = knowledgeDao.getBunkerIntelById(intelId.trim()) ?: return null
        val sourcesById = catalogDao.observeSources().first().associateBy(ContentSourceEntity::id)
        val resolvedPatchId = activePatchId?.takeIf { it.isNotBlank() }
            ?: catalogDao.observeCatalogState().first()?.patchId
        val record = entity.toRecord(sourcesById[entity.sourceId], resolvedPatchId)
        return assessIntelStatus(record, resolvedPatchId)
    }

    override fun assessIntelStatus(
        record: BunkerIntelRecord,
        activePatchId: String?,
    ): KnowledgeStatusAssessment {
        val freshness = computeFreshness(
            origin = record.dataOrigin,
            verificationStatus = record.verificationStatus,
            validityType = record.validityType,
            accessType = record.accessType,
            intelPatchId = record.patchId,
            activePatchId = activePatchId,
        )
        val isCurrent = freshness == KnowledgeFreshnessStatus.CURRENT
        val isPermanent = record.dataOrigin == KnowledgeDataOrigin.OFFICIAL &&
            record.verificationStatus == KnowledgeVerificationStatus.VERIFIED &&
            isCurrent &&
            record.validityType == CodeValidityScope.STATIC &&
            record.accessType != BunkerAccessType.DYNAMIC_MATCH_CODE
        val note = when (freshness) {
            KnowledgeFreshnessStatus.REVOKED -> "Revoked entry"
            KnowledgeFreshnessStatus.COMMUNITY_CURATED -> "Community-curated entry (not officially verified)"
            KnowledgeFreshnessStatus.UNVERIFIED -> "Unverified observation or AI suggestion"
            KnowledgeFreshnessStatus.DYNAMIC_PER_MATCH -> "Dynamic per-match code (never permanent)"
            KnowledgeFreshnessStatus.STALE_PATCH -> "Needs re-verification for patch ${activePatchId ?: "current"}"
            KnowledgeFreshnessStatus.CURRENT -> if (isPermanent) {
                "Verified static access fact"
            } else {
                "Verified for patch ${record.patchId}"
            }
        }
        return KnowledgeStatusAssessment(
            intelId = record.id,
            isOfficial = record.dataOrigin == KnowledgeDataOrigin.OFFICIAL,
            isVerified = record.isOfficialVerified,
            isPermanent = isPermanent,
            isCurrentForPatch = isCurrent,
            trustLevel = if (record.isOfficialVerified) record.confidence else KnowledgeTrustLevel.NONE,
            validityScope = record.validityType,
            freshness = freshness,
            statusNote = note,
        )
    }

    override suspend fun saveUnverifiedPoiObservation(
        id: String,
        mapId: String,
        modeId: String,
        name: String,
        category: PoiCategory,
        sector: String,
        normalizedX: Double?,
        normalizedY: Double?,
        isAiSuggestion: Boolean,
        patchId: String,
        layerId: String,
        subCategory: String,
        notes: String,
        updatedAt: String,
    ) {
        val cleanId = id.trim()
        val cleanName = name.trim()
        val cleanLayer = layerId.trim().ifEmpty { "surface" }
        require(cleanId.isNotEmpty() && cleanName.isNotEmpty()) { "Observation POI id and name must not be blank" }
        GeometryValidator.requireValid(GeometryValidator.validatePoiCoordinates(normalizedX, normalizedY))
        val origin = if (isAiSuggestion) KnowledgeDataOrigin.AI_UNVERIFIED else KnowledgeDataOrigin.USER_OBSERVATION
        val status = if (isAiSuggestion) KnowledgeVerificationStatus.AI_SUGGESTED else KnowledgeVerificationStatus.USER_OBSERVED
        knowledgeDao.upsertPoi(
            PoiEntity(
                id = cleanId,
                mapId = mapId.trim(),
                modeId = modeId.trim().uppercase(Locale.ROOT),
                name = cleanName,
                category = category.name,
                sector = sector.trim(),
                normalizedX = normalizedX,
                normalizedY = normalizedY,
                sourceId = null,
                verificationStatus = status.name,
                dataOrigin = origin.name,
                patchId = patchId.trim(),
                dataVersion = 0,
                layerId = cleanLayer,
                subCategory = subCategory.trim(),
                notes = notes.trim(),
                updatedAt = updatedAt.trim(),
            ),
        )
    }

    override suspend fun saveNonOfficialMapZone(
        id: String,
        mapId: String,
        modeId: String,
        layerId: String,
        name: String,
        zoneType: MapZoneType,
        shapeType: GeometryShapeType,
        geometryJson: String,
        centerX: Double?,
        centerY: Double?,
        radius: Double?,
        colorToken: String,
        notes: String,
        dataOrigin: KnowledgeDataOrigin,
        patchId: String,
        updatedAt: String,
        sourceId: String?,
    ) {
        require(dataOrigin != KnowledgeDataOrigin.OFFICIAL) {
            "saveNonOfficialMapZone cannot write OFFICIAL origin"
        }
        val cleanId = id.trim()
        val cleanMapId = mapId.trim()
        val normalizedMode = modeId.trim().uppercase(Locale.ROOT)
        val cleanLayer = layerId.trim().ifEmpty { "surface" }
        val cleanName = name.trim()
        require(cleanId.isNotEmpty() && cleanMapId.isNotEmpty() && cleanName.isNotEmpty()) {
            "MapZone id, mapId, and name must not be blank"
        }
        val aspectRatio = resolveMapAspectRatio(cleanMapId, normalizedMode)
        val parsed = GeometryValidator.parseAndValidateZoneGeometry(
            shapeTypeRaw = shapeType.name,
            geometryJson = geometryJson,
            centerX = centerX,
            centerY = centerY,
            radius = radius,
            aspectRatio = aspectRatio,
        ).getOrThrow()

        val status = when (dataOrigin) {
            KnowledgeDataOrigin.COMMUNITY_CURATED -> KnowledgeVerificationStatus.UNVERIFIED
            KnowledgeDataOrigin.USER_OBSERVATION -> KnowledgeVerificationStatus.USER_OBSERVED
            KnowledgeDataOrigin.AI_UNVERIFIED -> KnowledgeVerificationStatus.AI_SUGGESTED
            KnowledgeDataOrigin.OFFICIAL -> error("Unreachable")
        }

        knowledgeDao.upsertMapZone(
            MapZoneEntity(
                id = cleanId,
                mapId = cleanMapId,
                modeId = normalizedMode,
                layerId = cleanLayer,
                name = cleanName,
                zoneType = zoneType.name,
                shapeType = parsed.shapeType.name,
                geometryJson = geometryJson.trim(),
                centerX = parsed.centerX,
                centerY = parsed.centerY,
                radius = parsed.radius,
                colorToken = colorToken.trim().ifEmpty { "amber" },
                notes = notes.trim(),
                sourceId = sourceId?.trim()?.takeIf { it.isNotEmpty() },
                verificationStatus = status.name,
                dataOrigin = dataOrigin.name,
                patchId = patchId.trim(),
                updatedAt = updatedAt.trim(),
                dataVersion = 0,
            ),
        )
    }

    override suspend fun saveUnverifiedBunkerObservation(
        id: String,
        poiId: String,
        accessType: BunkerAccessType,
        accessCode: String,
        instructions: String,
        patchId: String,
        validityType: CodeValidityScope,
        observedAt: String,
        isAiSuggestion: Boolean,
    ) {
        val cleanId = id.trim()
        val cleanPoiId = poiId.trim()
        require(cleanId.isNotEmpty() && cleanPoiId.isNotEmpty()) { "Observation id and poiId must not be blank" }
        require(knowledgeDao.poiExists(cleanPoiId)) { "Unknown POI for observation: $cleanPoiId" }
        val resolvedValidity = if (accessType == BunkerAccessType.DYNAMIC_MATCH_CODE) {
            CodeValidityScope.DYNAMIC
        } else {
            validityType
        }
        val origin = if (isAiSuggestion) KnowledgeDataOrigin.AI_UNVERIFIED else KnowledgeDataOrigin.USER_OBSERVATION
        val status = if (isAiSuggestion) KnowledgeVerificationStatus.AI_SUGGESTED else KnowledgeVerificationStatus.USER_OBSERVED
        knowledgeDao.upsertSingleBunkerIntel(
            BunkerIntelEntity(
                id = cleanId,
                poiId = cleanPoiId,
                accessType = accessType.name,
                accessCode = accessCode.trim(),
                instructions = instructions.trim(),
                patchId = patchId.trim(),
                validityType = resolvedValidity.name,
                sourceId = null,
                confidence = KnowledgeTrustLevel.NONE.name,
                verificationStatus = status.name,
                dataOrigin = origin.name,
                verifiedAt = observedAt.trim(),
                dataVersion = 0,
            ),
        )
    }

    override fun observeAllPois(
        mapId: String?,
        modeId: String?,
    ): Flow<List<PoiRecord>> {
        val cleanMapId = mapId?.trim()?.takeIf { it.isNotEmpty() }
        val normalizedMode = modeId?.trim()?.uppercase(Locale.ROOT)?.takeIf { it.isNotEmpty() }
        return combine(
            knowledgeDao.observeAllActivePois(),
            catalogDao.observeSources(),
        ) { pois, sources ->
            val sourcesById = sources.associateBy(ContentSourceEntity::id)
            pois.asSequence()
                .filter { cleanMapId == null || it.mapId == cleanMapId }
                .filter { normalizedMode == null || it.modeId == normalizedMode }
                .map { it.toRecord(sourcesById[it.sourceId]) }
                .toList()
        }
    }

    override fun observeAllBunkersWithPoi(
        mapId: String?,
        modeId: String?,
        activePatchId: String?,
    ): Flow<List<BunkerWithPoi>> {
        val cleanMapId = mapId?.trim()?.takeIf { it.isNotEmpty() }
        val normalizedMode = modeId?.trim()?.uppercase(Locale.ROOT)?.takeIf { it.isNotEmpty() }
        return combine(
            knowledgeDao.observeAllActivePois(),
            knowledgeDao.observeAllActiveBunkerIntel(),
            catalogDao.observeSources(),
            catalogDao.observeCatalogState(),
        ) { pois, intelList, sources, catalogState ->
            val resolvedPatchId = activePatchId?.takeIf { it.isNotBlank() } ?: catalogState?.patchId
            val sourcesById = sources.associateBy(ContentSourceEntity::id)
            val intelByPoiId = intelList.groupBy(BunkerIntelEntity::poiId)
            pois.asSequence()
                .filter { cleanMapId == null || it.mapId == cleanMapId }
                .filter { normalizedMode == null || it.modeId == normalizedMode }
                .mapNotNull { poiEntity ->
                    val rawIntel = intelByPoiId[poiEntity.id].orEmpty()
                    val isBunkerPoi = PoiCategory.fromStorage(poiEntity.category) in BUNKER_CATEGORIES
                    if (rawIntel.isEmpty() && !isBunkerPoi) {
                        return@mapNotNull null
                    }
                    val records = rawIntel.map { it.toRecord(sourcesById[it.sourceId], resolvedPatchId) }
                    BunkerWithPoi(
                        poi = poiEntity.toRecord(sourcesById[poiEntity.sourceId]),
                        intel = OfficialVsUnverifiedIntel(
                            officialVerified = records.filter { it.isOfficialVerified },
                            unverifiedObservations = records.filter {
                                !it.isOfficialVerified && it.dataOrigin != KnowledgeDataOrigin.COMMUNITY_CURATED
                            },
                            communityCurated = records.filter { it.dataOrigin == KnowledgeDataOrigin.COMMUNITY_CURATED },
                        ),
                    )
                }
                .toList()
        }
    }

    override fun observeAllMapZones(
        mapId: String?,
        modeId: String?,
    ): Flow<List<MapZoneRecord>> {
        val cleanMapId = mapId?.trim()?.takeIf { it.isNotEmpty() }
        val normalizedMode = modeId?.trim()?.uppercase(Locale.ROOT)?.takeIf { it.isNotEmpty() }
        return combine(
            knowledgeDao.observeAllActiveMapZones(),
            catalogDao.observeSources(),
        ) { zones, sources ->
            val sourcesById = sources.associateBy(ContentSourceEntity::id)
            zones
                .filter { (cleanMapId == null || it.mapId == cleanMapId) && (normalizedMode == null || it.modeId == normalizedMode) }
                .mapNotNull { zone ->
                    val aspectRatio = resolveMapAspectRatio(zone.mapId, zone.modeId)
                    zone.toRecordOrNull(sourcesById[zone.sourceId], aspectRatio)
                }
        }
    }

    override suspend fun getPoiById(poiId: String): PoiRecord? {
        val entity = knowledgeDao.getPoiById(poiId.trim()) ?: return null
        if (entity.verificationStatus == KnowledgeVerificationStatus.REVOKED.name) return null
        val sourcesById = catalogDao.observeSources().first().associateBy(ContentSourceEntity::id)
        return entity.toRecord(sourcesById[entity.sourceId])
    }

    override suspend fun getBunkerIntelById(
        intelId: String,
        activePatchId: String?,
    ): BunkerIntelRecord? {
        val entity = knowledgeDao.getBunkerIntelById(intelId.trim()) ?: return null
        if (entity.verificationStatus == KnowledgeVerificationStatus.REVOKED.name) return null
        val sourcesById = catalogDao.observeSources().first().associateBy(ContentSourceEntity::id)
        val resolvedPatchId = activePatchId?.takeIf { it.isNotBlank() }
            ?: catalogDao.observeCatalogState().first()?.patchId
        return entity.toRecord(sourcesById[entity.sourceId], resolvedPatchId)
    }

    override suspend fun deleteUserPoiObservation(poiId: String): ObservationDeleteResult =
        knowledgeDao.safeDeleteUserPoiObservation(poiId)

    override suspend fun deleteUserBunkerObservation(intelId: String): ObservationDeleteResult =
        knowledgeDao.safeDeleteUserBunkerObservation(intelId)

    override suspend fun deleteUserMapZoneObservation(zoneId: String): ObservationDeleteResult =
        knowledgeDao.safeDeleteUserMapZoneObservation(zoneId)

    private suspend fun resolveMapAspectRatio(mapId: String, modeId: String): Double {
        val aspect = mapGeometryRepository.loadGeometry(mapId, modeId)?.calibration?.aspectRatio
        return if (aspect != null && aspect.isFinite() && aspect > 0.0) aspect else 1.0
    }

    private fun PoiEntity.toRecord(source: ContentSourceEntity?): PoiRecord {
        val coordsValid = GeometryValidator.validatePoiCoordinates(normalizedX, normalizedY).isValid
        return PoiRecord(
            id = id,
            mapId = mapId,
            modeId = modeId,
            name = name,
            category = PoiCategory.fromStorage(category),
            sector = sector,
            normalizedX = if (coordsValid) normalizedX else null,
            normalizedY = if (coordsValid) normalizedY else null,
            sourceId = sourceId,
            sourcePublisher = source?.publisher,
            sourceUrl = source?.url,
            checkedAt = source?.checkedAt,
            verificationStatus = KnowledgeVerificationStatus.fromStorage(verificationStatus),
            dataOrigin = KnowledgeDataOrigin.fromStorage(dataOrigin),
            patchId = patchId,
            layerId = layerId,
            subCategory = subCategory,
            notes = notes,
            updatedAt = updatedAt,
        )
    }

    private fun MapZoneEntity.toRecordOrNull(
        source: ContentSourceEntity?,
        aspectRatio: Double,
    ): MapZoneRecord? {
        val parsed = GeometryValidator.parseAndValidateZoneGeometry(
            shapeTypeRaw = shapeType,
            geometryJson = geometryJson,
            centerX = centerX,
            centerY = centerY,
            radius = radius,
            aspectRatio = aspectRatio,
        ).getOrNull() ?: return null

        return MapZoneRecord(
            id = id,
            mapId = mapId,
            modeId = modeId,
            layerId = layerId,
            name = name,
            zoneType = MapZoneType.fromStorage(zoneType),
            shapeType = parsed.shapeType,
            geometryJson = geometryJson,
            points = parsed.points,
            centerX = parsed.centerX,
            centerY = parsed.centerY,
            radius = parsed.radius,
            colorToken = colorToken,
            notes = notes,
            sourceId = sourceId,
            sourcePublisher = source?.publisher,
            sourceUrl = source?.url,
            checkedAt = source?.checkedAt,
            verificationStatus = KnowledgeVerificationStatus.fromStorage(verificationStatus),
            dataOrigin = KnowledgeDataOrigin.fromStorage(dataOrigin),
            patchId = patchId,
            updatedAt = updatedAt,
        )
    }

    private fun BunkerIntelEntity.toRecord(
        source: ContentSourceEntity?,
        activePatchId: String?,
    ): BunkerIntelRecord {
        val parsedOrigin = KnowledgeDataOrigin.fromStorage(dataOrigin)
        val parsedStatus = KnowledgeVerificationStatus.fromStorage(verificationStatus)
        val parsedAccessType = BunkerAccessType.fromStorage(accessType)
        val parsedValidity = if (parsedAccessType == BunkerAccessType.DYNAMIC_MATCH_CODE) {
            CodeValidityScope.DYNAMIC
        } else {
            CodeValidityScope.fromStorage(validityType)
        }
        val freshness = computeFreshness(
            origin = parsedOrigin,
            verificationStatus = parsedStatus,
            validityType = parsedValidity,
            accessType = parsedAccessType,
            intelPatchId = patchId,
            activePatchId = activePatchId,
        )
        return BunkerIntelRecord(
            id = id,
            poiId = poiId,
            accessType = parsedAccessType,
            accessCode = accessCode,
            instructions = instructions,
            patchId = patchId,
            validityType = parsedValidity,
            sourceId = sourceId,
            sourcePublisher = source?.publisher,
            sourceUrl = source?.url,
            confidence = if (parsedOrigin.isOfficial) KnowledgeTrustLevel.fromStorage(confidence) else KnowledgeTrustLevel.NONE,
            verificationStatus = parsedStatus,
            dataOrigin = parsedOrigin,
            verifiedAt = verifiedAt,
            freshness = freshness,
            isCurrentForPatch = freshness == KnowledgeFreshnessStatus.CURRENT,
        )
    }

    companion object {
        private val BUNKER_CATEGORIES = setOf(
            PoiCategory.BUNKER,
            PoiCategory.ACCESS_SYSTEM,
            PoiCategory.KEYCARD_DOOR,
            PoiCategory.SECRET_ROOM,
        )

        internal fun parseAlternativeSpellings(raw: String): List<String> =
            raw.split('|', ',')
                .map { it.trim() }
                .filter { it.isNotEmpty() }
                .distinct()

        internal fun matchesWordBoundaryOrExact(input: String, token: String): Boolean {
            val parts = token.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }
            if (parts.isEmpty()) return false
            val pattern = parts.joinToString("\\s+") { Regex.escape(it) }
            val regex = Regex("(?<![A-Za-z0-9])$pattern(?![A-Za-z0-9])", RegexOption.IGNORE_CASE)
            return regex.containsMatchIn(input)
        }

        /**
         * Unified strict freshness computation (003D / 003E / 004C):
         * - REVOKED status always yields REVOKED (highest priority for all origins).
         * - COMMUNITY_CURATED requires non-STALE status and a matching non-blank [activePatchId]
         *   and [intelPatchId] to remain COMMUNITY_CURATED; otherwise STALE_PATCH.
         * - USER_OBSERVATION / AI_UNVERIFIED / unverified statuses always yield UNVERIFIED.
         * - DYNAMIC codes always yield DYNAMIC_PER_MATCH.
         * - Any OFFICIAL entry (including STATIC) requires an explicit matching non-blank [activePatchId]
         *   and non-STALE status to be CURRENT; otherwise STALE_PATCH.
         */
        internal fun computeFreshness(
            origin: KnowledgeDataOrigin,
            verificationStatus: KnowledgeVerificationStatus,
            validityType: CodeValidityScope,
            accessType: BunkerAccessType,
            intelPatchId: String,
            activePatchId: String?,
        ): KnowledgeFreshnessStatus {
            if (verificationStatus == KnowledgeVerificationStatus.REVOKED) {
                return KnowledgeFreshnessStatus.REVOKED
            }
            val patchMatches = !activePatchId.isNullOrBlank() &&
                intelPatchId.isNotBlank() &&
                intelPatchId.equals(activePatchId, ignoreCase = true)
            if (origin == KnowledgeDataOrigin.COMMUNITY_CURATED) {
                return if (verificationStatus == KnowledgeVerificationStatus.STALE || !patchMatches) {
                    KnowledgeFreshnessStatus.STALE_PATCH
                } else {
                    KnowledgeFreshnessStatus.COMMUNITY_CURATED
                }
            }
            if (origin != KnowledgeDataOrigin.OFFICIAL ||
                verificationStatus in setOf(
                    KnowledgeVerificationStatus.UNVERIFIED,
                    KnowledgeVerificationStatus.USER_OBSERVED,
                    KnowledgeVerificationStatus.AI_SUGGESTED,
                )
            ) {
                return KnowledgeFreshnessStatus.UNVERIFIED
            }
            if (validityType == CodeValidityScope.DYNAMIC || accessType == BunkerAccessType.DYNAMIC_MATCH_CODE) {
                return KnowledgeFreshnessStatus.DYNAMIC_PER_MATCH
            }
            if (verificationStatus == KnowledgeVerificationStatus.STALE || !patchMatches) {
                return KnowledgeFreshnessStatus.STALE_PATCH
            }
            return KnowledgeFreshnessStatus.CURRENT
        }
    }
}
