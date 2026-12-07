package com.zonepulse.app.scanner

import com.zonepulse.app.data.CatalogRepository
import com.zonepulse.app.data.GameMode
import com.zonepulse.app.data.knowledge.AliasResolution
import com.zonepulse.app.data.knowledge.BunkerAccessType
import com.zonepulse.app.data.knowledge.BunkerIntelRecord
import com.zonepulse.app.data.knowledge.KnowledgeDataOrigin
import com.zonepulse.app.data.knowledge.KnowledgeFreshnessStatus
import com.zonepulse.app.data.knowledge.KnowledgeMatch
import com.zonepulse.app.data.knowledge.KnowledgeRepository
import com.zonepulse.app.data.knowledge.KnowledgeVerificationStatus
import com.zonepulse.app.data.knowledge.PoiCategory
import com.zonepulse.app.data.knowledge.PoiRecord
import com.zonepulse.app.data.knowledge.RecognitionTargetType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Integrates literal OCR / user-corrected text and active tactical context (Map, Mode, Patch)
 * with the shared Room [KnowledgeRepository].
 *
 * Strict guarantees:
 * - Never fabricates bunker codes, POIs, or verification status.
 * - Keeps OFFICIAL verified facts strictly separated from USER_OBSERVATION and AI_UNVERIFIED entries.
 * - Flags blurry/unreadable OCR, camera/OCR errors, multiple codes, multiple matches,
 *   dynamic per-match codes, stale patch entries, and conflicting intel cleanly.
 */
@Singleton
class ScannerIntelligenceEngine @Inject constructor(
    private val knowledgeRepository: KnowledgeRepository,
    private val catalogRepository: CatalogRepository,
) {

    suspend fun analyze(
        rawText: String,
        activeMapId: String,
        activeMode: GameMode,
        languageCode: String? = Locale.getDefault().language,
        hadCameraOrOcrError: Boolean = false,
        isEditedInput: Boolean = false,
    ): ScannerIntelligenceResult = analyze(
        rawText = rawText,
        activeMapId = activeMapId,
        activeModeId = activeMode.toStorageModeId(),
        languageCode = languageCode,
        hadCameraOrOcrError = hadCameraOrOcrError,
        isEditedInput = isEditedInput,
    )

    suspend fun analyze(
        rawText: String,
        activeMapId: String,
        activeModeId: String,
        languageCode: String? = Locale.getDefault().language,
        hadCameraOrOcrError: Boolean = false,
        isEditedInput: Boolean = false,
    ): ScannerIntelligenceResult = withContext(Dispatchers.Default) {
        val cleanMapId = activeMapId.trim()
        val cleanModeId = activeModeId.trim().uppercase(Locale.ROOT)
        val activePatchId = runCatching { catalogRepository.observeCatalogState().first()?.patchId }.getOrNull()

        if (hadCameraOrOcrError && !isEditedInput) {
            return@withContext ScannerIntelligenceResult(
                rawText = rawText,
                normalizedText = "",
                normalizedLines = emptyList(),
                readQuality = ScannerReadQuality.CAMERA_ERROR,
                trustStatus = ScannerTrustStatus.UNKNOWN,
                detectedCategories = listOf(ScannerObjectCategory.UNKNOWN),
                extractedCodes = emptyList(),
                matches = emptyList(),
                issues = setOf(ScannerAnalysisIssue.CAMERA_OR_OCR_ERROR),
                isEditedInput = false,
                activeMapId = cleanMapId,
                activeModeId = cleanModeId,
                activePatchId = activePatchId,
            )
        }

        val normalized = ScannerOcrNormalizer.normalize(rawText)
        if (normalized.readQuality == ScannerReadQuality.UNREADABLE) {
            return@withContext ScannerIntelligenceResult(
                rawText = rawText,
                normalizedText = normalized.normalizedText,
                normalizedLines = normalized.normalizedLines,
                readQuality = ScannerReadQuality.UNREADABLE,
                trustStatus = ScannerTrustStatus.UNKNOWN,
                detectedCategories = listOf(ScannerObjectCategory.UNKNOWN),
                extractedCodes = emptyList(),
                matches = emptyList(),
                issues = setOf(ScannerAnalysisIssue.UNREADABLE_OR_BLURRY),
                isEditedInput = isEditedInput,
                activeMapId = cleanMapId,
                activeModeId = cleanModeId,
                activePatchId = activePatchId,
            )
        }

        val cleanLang = languageCode?.trim()?.lowercase(Locale.ROOT)?.takeIf { it.isNotEmpty() }
        val scannedCodeDigits = normalized.extractedCodes.map { it.normalizedDigits }.toSet()

        val activeMapPoisSeparated = knowledgeRepository.observePoisSeparated(cleanMapId, cleanModeId).first()
        val activeMapPois = activeMapPoisSeparated.officialVerified +
            activeMapPoisSeparated.communityCurated +
            activeMapPoisSeparated.unverifiedObservations
        val activeMapPoiById = activeMapPois.associateBy(PoiRecord::id)

        val activeMapZonesSeparated = knowledgeRepository.observeMapZonesSeparated(cleanMapId, cleanModeId).first()
        val activeMapZones = activeMapZonesSeparated.officialVerified +
            activeMapZonesSeparated.communityCurated +
            activeMapZonesSeparated.unverifiedObservations
        val activeMapZoneById = activeMapZones.associateBy { it.id }

        val activeMapBunkers = knowledgeRepository.observeBunkerIntelForMap(
            mapId = cleanMapId,
            modeId = cleanModeId,
            activePatchId = activePatchId,
        ).first()
        val activeMapBunkersByPoiId = activeMapBunkers.associateBy { it.poi.id }

        // 1. Collect matched POIs and direct non-POI knowledge hits
        val matchedPois = LinkedHashMap<String, MatchedPoiCandidate>()
        val otherHits = LinkedHashMap<String, ScannerKnowledgeHit>()

        // 1a. Alias resolution across the full normalized OCR text
        val aliases = knowledgeRepository.resolveAliases(
            rawText = normalized.normalizedText,
            languageCode = cleanLang,
        )
        for (alias in aliases) {
            when (alias.targetType) {
                RecognitionTargetType.POI -> {
                    val activePoi = activeMapPoiById[alias.targetId]
                    if (activePoi != null) {
                        matchedPois.putIfAbsent(
                            activePoi.id,
                            MatchedPoiCandidate(activePoi, "alias:${alias.matchedToken}", isOtherMap = false),
                        )
                    } else {
                        // Look up cross-map POI via searchKnowledge using canonicalTerm
                        val crossHits = knowledgeRepository.searchKnowledge(
                            query = alias.canonicalTerm,
                            modeId = null,
                            mapId = null,
                            languageCode = cleanLang,
                            activePatchId = activePatchId,
                        )
                        crossHits.firstOrNull { it.poi?.id == alias.targetId }?.poi?.let { crossPoi ->
                            matchedPois.putIfAbsent(
                                crossPoi.id,
                                MatchedPoiCandidate(
                                    crossPoi,
                                    "alias:${alias.matchedToken}",
                                    isOtherMap = crossPoi.mapId != cleanMapId || crossPoi.modeId != cleanModeId,
                                ),
                            )
                        }
                    }
                }

                RecognitionTargetType.BUNKER_INTEL -> {
                    val matchingFromActiveMap = activeMapBunkers.firstOrNull { bunker ->
                        (bunker.intel.officialVerified +
                            bunker.intel.communityCurated +
                            bunker.intel.unverifiedObservations)
                            .any { it.id == alias.targetId }
                    }
                    if (matchingFromActiveMap != null) {
                        matchedPois.putIfAbsent(
                            matchingFromActiveMap.poi.id,
                            MatchedPoiCandidate(
                                matchingFromActiveMap.poi,
                                "alias:${alias.matchedToken}",
                                isOtherMap = false,
                            ),
                        )
                    } else {
                        val crossHits = knowledgeRepository.searchKnowledge(
                            query = alias.matchedToken,
                            modeId = null,
                            mapId = null,
                            languageCode = cleanLang,
                            activePatchId = activePatchId,
                        )
                        val bunkerMatch = crossHits.firstOrNull { it.bunkerIntel?.id == alias.targetId }
                        val poi = bunkerMatch?.poi
                        if (poi != null) {
                            matchedPois.putIfAbsent(
                                poi.id,
                                MatchedPoiCandidate(
                                    poi,
                                    "alias:${alias.matchedToken}",
                                    isOtherMap = poi.mapId != cleanMapId || poi.modeId != cleanModeId,
                                ),
                            )
                        }
                    }
                }

                RecognitionTargetType.MAP_ZONE -> {
                    val activeZone = activeMapZoneById[alias.targetId]
                    if (activeZone != null) {
                        val key = "${RecognitionTargetType.MAP_ZONE.name}:${activeZone.id}"
                        otherHits.putIfAbsent(
                            key,
                            ScannerKnowledgeHit(
                                id = key,
                                title = activeZone.name,
                                subtitle = "${activeZone.zoneType.name} · ${activeZone.layerId}",
                                category = ScannerObjectCategory.TACTICAL_OBJECT,
                                trustStatus = mapOriginToTrust(
                                    origin = activeZone.dataOrigin,
                                    status = activeZone.verificationStatus,
                                    entryPatchId = activeZone.patchId,
                                    activePatchId = activePatchId,
                                ),
                                matchedBy = "alias:${alias.matchedToken}",
                                poi = null,
                                intelEntries = emptyList(),
                                isOtherMap = false,
                            ),
                        )
                    } else {
                        val crossHits = knowledgeRepository.searchKnowledge(
                            query = alias.canonicalTerm,
                            modeId = null,
                            mapId = null,
                            languageCode = cleanLang,
                            activePatchId = activePatchId,
                        )
                        val zoneMatch = crossHits.firstOrNull { it.mapZone?.id == alias.targetId }?.mapZone
                        if (zoneMatch != null) {
                            val key = "${RecognitionTargetType.MAP_ZONE.name}:${zoneMatch.id}"
                            otherHits.putIfAbsent(
                                key,
                                ScannerKnowledgeHit(
                                    id = key,
                                    title = zoneMatch.name,
                                    subtitle = "${zoneMatch.zoneType.name} · ${zoneMatch.layerId}",
                                    category = ScannerObjectCategory.TACTICAL_OBJECT,
                                    trustStatus = mapOriginToTrust(
                                        origin = zoneMatch.dataOrigin,
                                        status = zoneMatch.verificationStatus,
                                        entryPatchId = zoneMatch.patchId,
                                        activePatchId = activePatchId,
                                    ),
                                    matchedBy = "alias:${alias.matchedToken}",
                                    poi = null,
                                    intelEntries = emptyList(),
                                    isOtherMap = zoneMatch.mapId != cleanMapId || zoneMatch.modeId != cleanModeId,
                                ),
                            )
                        }
                    }
                }

                else -> {
                    addAliasOnlyHit(otherHits, alias, activePatchId)
                }
            }
        }

        // 1b. Direct matching on active map POIs & stored BunkerIntel codes
        for (poi in activeMapPois) {
            val nameMatched = poi.name.length >= 3 &&
                ScannerOcrNormalizer.containsWordOrPhrase(normalized.normalizedText, poi.name)
            val sectorMatched = poi.sector.length >= 2 &&
                (
                    ScannerOcrNormalizer.containsWordOrPhrase(normalized.normalizedText, "sector ${poi.sector}") ||
                        ScannerOcrNormalizer.containsWordOrPhrase(normalized.normalizedText, "sektor ${poi.sector}")
                    )
            if (nameMatched || sectorMatched) {
                matchedPois.putIfAbsent(
                    poi.id,
                    MatchedPoiCandidate(
                        poi = poi,
                        matchedBy = if (nameMatched) "poi_name" else "poi_sector",
                        isOtherMap = false,
                    ),
                )
            }
        }

        if (scannedCodeDigits.isNotEmpty()) {
            for (bunker in activeMapBunkers) {
                val allIntel = bunker.intel.officialVerified +
                    bunker.intel.communityCurated +
                    bunker.intel.unverifiedObservations
                val codeMatched = allIntel.any { intel ->
                    val normalizedStoredCode = intel.accessCode.filter { it.isDigit() }
                    normalizedStoredCode.isNotEmpty() && normalizedStoredCode in scannedCodeDigits
                }
                if (codeMatched) {
                    matchedPois.putIfAbsent(
                        bunker.poi.id,
                        MatchedPoiCandidate(bunker.poi, "bunker_code", isOtherMap = false),
                    )
                }
            }
        }

        // 1c. Targeted searchKnowledge on clean tokens (active map first, then cross-map fallback)
        val activeSearchHits = mutableListOf<KnowledgeMatch>()
        for (token in normalized.searchTokens) {
            activeSearchHits += knowledgeRepository.searchKnowledge(
                query = token,
                modeId = cleanModeId,
                mapId = cleanMapId,
                languageCode = cleanLang,
                activePatchId = activePatchId,
            )
        }
        processSearchMatches(
            searchMatches = activeSearchHits,
            cleanMapId = cleanMapId,
            cleanModeId = cleanModeId,
            activePatchId = activePatchId,
            matchedPois = matchedPois,
            otherHits = otherHits,
        )

        if (matchedPois.isEmpty() && otherHits.isEmpty()) {
            val crossSearchHits = mutableListOf<KnowledgeMatch>()
            for (token in normalized.searchTokens) {
                crossSearchHits += knowledgeRepository.searchKnowledge(
                    query = token,
                    modeId = null,
                    mapId = null,
                    languageCode = cleanLang,
                    activePatchId = activePatchId,
                )
            }
            processSearchMatches(
                searchMatches = crossSearchHits,
                cleanMapId = cleanMapId,
                cleanModeId = cleanModeId,
                activePatchId = activePatchId,
                matchedPois = matchedPois,
                otherHits = otherHits,
            )
        }

        // 2. Enrich every matched POI with BunkerIntel, freshness assessments & contradiction checks
        val poiHits = matchedPois.values.map { candidate ->
            val separatedIntel = activeMapBunkersByPoiId[candidate.poi.id]?.intel
                ?: knowledgeRepository.observeBunkerIntelForPoi(candidate.poi.id, activePatchId).first()
            buildPoiHit(
                candidate = candidate,
                officialIntel = separatedIntel.officialVerified,
                communityIntel = separatedIntel.communityCurated,
                unverifiedIntel = separatedIntel.unverifiedObservations,
                activePatchId = activePatchId,
                scannedCodeDigits = scannedCodeDigits,
            )
        }

        val allHits = (poiHits + otherHits.values)
            .sortedWith(
                compareBy<ScannerKnowledgeHit> { it.isOtherMap }
                    .thenBy { trustPriority(it.trustStatus) }
                    .thenBy { it.hasContradiction }
                    .thenBy { it.title },
            )

        // 3. Corroborate extracted codes only when matched against a VERIFIED, CURRENT, non-dynamic official record
        val verifiedStoredCodes = allHits
            .flatMap { it.intelEntries }
            .filter { entry ->
                entry.trustStatus == ScannerTrustStatus.VERIFIED &&
                    entry.intel.isOfficialVerified &&
                    !entry.intel.isDynamicPerMatch &&
                    entry.assessment.isCurrentForPatch
            }
            .map { it.intel.accessCode.filter { ch -> ch.isDigit() } }
            .filter { it.isNotEmpty() }
            .toSet()

        val finalizedExtractedCodes = normalized.extractedCodes.map { code ->
            code.copy(matchesVerifiedRecord = code.normalizedDigits in verifiedStoredCodes)
        }

        // 4. Assemble issues and overall trust status
        val issues = linkedSetOf<ScannerAnalysisIssue>()
        if (normalized.readQuality == ScannerReadQuality.UNCERTAIN) {
            issues += ScannerAnalysisIssue.UNCERTAIN_OCR_READ
        }
        if (finalizedExtractedCodes.size > 1) {
            issues += ScannerAnalysisIssue.MULTIPLE_CODES_DETECTED
        }
        if (allHits.size > 1) {
            issues += ScannerAnalysisIssue.MULTIPLE_CANDIDATES_MATCHED
        }
        if (allHits.isEmpty()) {
            issues += ScannerAnalysisIssue.NO_DATABASE_MATCH
        } else if (allHits.none { it.trustStatus == ScannerTrustStatus.VERIFIED }) {
            issues += ScannerAnalysisIssue.UNVERIFIED_ONLY
        }
        if (allHits.any { it.hasContradiction }) {
            issues += ScannerAnalysisIssue.CONFLICTING_INTEL
        }
        if (allHits.any { hit -> hit.intelEntries.any { it.intel.isDynamicPerMatch } }) {
            issues += ScannerAnalysisIssue.DYNAMIC_CODE_WARNING
        }
        val hasStaleCommunityPoiOrZone = allHits.any { hit ->
            val poi = hit.poi
            if (poi != null) {
                poi.dataOrigin == KnowledgeDataOrigin.COMMUNITY_CURATED &&
                    (poi.verificationStatus == KnowledgeVerificationStatus.STALE || !isPatchCurrent(poi.patchId, activePatchId))
            } else {
                false
            }
        } || activeMapZones.any { zone ->
            "MAP_ZONE:${zone.id}" in otherHits &&
                zone.dataOrigin == KnowledgeDataOrigin.COMMUNITY_CURATED &&
                (zone.verificationStatus == KnowledgeVerificationStatus.STALE || !isPatchCurrent(zone.patchId, activePatchId))
        }
        if (hasStaleCommunityPoiOrZone ||
            allHits.any { hit -> hit.intelEntries.any { it.assessment.freshness == KnowledgeFreshnessStatus.STALE_PATCH } }
        ) {
            issues += ScannerAnalysisIssue.STALE_PATCH_WARNING
        }

        val overallTrustStatus = computeOverallTrustStatus(allHits)

        val mergedCategories = linkedSetOf<ScannerObjectCategory>()
        allHits.mapTo(mergedCategories) { it.category }
        normalized.inferredCategories.filterTo(mergedCategories) { it != ScannerObjectCategory.UNKNOWN }
        val finalCategories = if (mergedCategories.isEmpty()) {
            listOf(ScannerObjectCategory.UNKNOWN)
        } else {
            mergedCategories.toList()
        }

        ScannerIntelligenceResult(
            rawText = rawText,
            normalizedText = normalized.normalizedText,
            normalizedLines = normalized.normalizedLines,
            readQuality = normalized.readQuality,
            trustStatus = overallTrustStatus,
            detectedCategories = finalCategories,
            extractedCodes = finalizedExtractedCodes,
            matches = allHits,
            issues = issues,
            isEditedInput = isEditedInput,
            activeMapId = cleanMapId,
            activeModeId = cleanModeId,
            activePatchId = activePatchId,
        )
    }

    private fun processSearchMatches(
        searchMatches: List<KnowledgeMatch>,
        cleanMapId: String,
        cleanModeId: String,
        activePatchId: String?,
        matchedPois: LinkedHashMap<String, MatchedPoiCandidate>,
        otherHits: LinkedHashMap<String, ScannerKnowledgeHit>,
    ) {
        for (match in searchMatches) {
            val poi = match.poi
            if (poi != null) {
                matchedPois.putIfAbsent(
                    poi.id,
                    MatchedPoiCandidate(
                        poi = poi,
                        matchedBy = match.matchedBy,
                        isOtherMap = poi.mapId != cleanMapId || poi.modeId != cleanModeId,
                    ),
                )
            } else {
                val key = "${match.targetType.name}:${match.targetId}"
                val entryPatchId = match.mapZone?.patchId ?: match.bunkerIntel?.patchId ?: ""
                val trust = mapOriginToTrust(
                    origin = match.dataOrigin,
                    status = match.verificationStatus,
                    entryPatchId = entryPatchId,
                    activePatchId = activePatchId,
                )
                otherHits.putIfAbsent(
                    key,
                    ScannerKnowledgeHit(
                        id = key,
                        title = match.title,
                        subtitle = match.subtitle,
                        category = mapTargetTypeToCategory(match.targetType),
                        trustStatus = trust,
                        matchedBy = match.matchedBy,
                        poi = null,
                        intelEntries = emptyList(),
                        isOtherMap = (match.mapId != null && match.mapId != cleanMapId) ||
                            (match.modeId != null && match.modeId != cleanModeId),
                    ),
                )
            }
        }
    }

    private fun addAliasOnlyHit(
        otherHits: LinkedHashMap<String, ScannerKnowledgeHit>,
        alias: AliasResolution,
        activePatchId: String?,
    ) {
        val key = "${alias.targetType.name}:${alias.targetId}"
        val trust = mapOriginToTrust(
            origin = alias.dataOrigin,
            status = alias.verificationStatus,
            entryPatchId = activePatchId.orEmpty(),
            activePatchId = activePatchId,
        )
        otherHits.putIfAbsent(
            key,
            ScannerKnowledgeHit(
                id = key,
                title = alias.canonicalTerm,
                subtitle = alias.targetType.name,
                category = mapTargetTypeToCategory(alias.targetType),
                trustStatus = trust,
                matchedBy = "alias:${alias.matchedToken}",
                poi = null,
                intelEntries = emptyList(),
                isOtherMap = false,
            ),
        )
    }

    private fun buildPoiHit(
        candidate: MatchedPoiCandidate,
        officialIntel: List<BunkerIntelRecord>,
        communityIntel: List<BunkerIntelRecord>,
        unverifiedIntel: List<BunkerIntelRecord>,
        activePatchId: String?,
        scannedCodeDigits: Set<String>,
    ): ScannerKnowledgeHit {
        val poi = candidate.poi
        val allIntel = officialIntel + communityIntel + unverifiedIntel

        val assessedEntries = allIntel.map { intel ->
            val assessment = knowledgeRepository.assessIntelStatus(intel, activePatchId)
            val entryTrust = when {
                assessment.freshness == KnowledgeFreshnessStatus.REVOKED -> ScannerTrustStatus.UNKNOWN
                intel.dataOrigin == KnowledgeDataOrigin.COMMUNITY_CURATED -> {
                    if (intel.verificationStatus == KnowledgeVerificationStatus.STALE ||
                        assessment.freshness == KnowledgeFreshnessStatus.STALE_PATCH
                    ) {
                        ScannerTrustStatus.UNVERIFIED
                    } else {
                        ScannerTrustStatus.COMMUNITY
                    }
                }
                intel.dataOrigin == KnowledgeDataOrigin.USER_OBSERVATION -> ScannerTrustStatus.OBSERVATION
                intel.dataOrigin == KnowledgeDataOrigin.AI_UNVERIFIED -> ScannerTrustStatus.UNVERIFIED
                !intel.isOfficialVerified -> ScannerTrustStatus.UNVERIFIED
                assessment.freshness == KnowledgeFreshnessStatus.STALE_PATCH -> ScannerTrustStatus.UNVERIFIED
                else -> ScannerTrustStatus.VERIFIED
            }
            val storedDigits = intel.accessCode.filter { it.isDigit() }
            val matchesScanned = storedDigits.isNotEmpty() && storedDigits in scannedCodeDigits
            val conflictsWithScanned = storedDigits.isNotEmpty() &&
                !intel.isDynamicPerMatch &&
                scannedCodeDigits.isNotEmpty() &&
                storedDigits !in scannedCodeDigits

            ScannerIntelCodeMatch(
                intel = intel,
                assessment = assessment,
                trustStatus = entryTrust,
                matchesScannedCode = matchesScanned,
                conflictsWithScannedCode = conflictsWithScanned,
            )
        }

        // Contradiction detection:
        // 1. Multiple distinct non-empty non-dynamic official codes for the same POI
        val officialNonDynamicCodes = assessedEntries
            .filter {
                it.intel.isOfficialVerified &&
                    !it.intel.isDynamicPerMatch &&
                    it.intel.accessCode.isNotBlank()
            }
            .map { it.intel.accessCode.filter { ch -> ch.isDigit() }.ifEmpty { it.intel.accessCode.trim() } }
            .distinct()

        // 2. Unverified observation code conflicts with an official static/seasonal code
        val observationCodes = assessedEntries
            .filter { !it.intel.isOfficialVerified && it.intel.accessCode.isNotBlank() }
            .map { it.intel.accessCode.filter { ch -> ch.isDigit() }.ifEmpty { it.intel.accessCode.trim() } }
            .distinct()

        val officialInternalConflict = officialNonDynamicCodes.size > 1
        val scannedMismatchConflict = assessedEntries.any {
            it.intel.isOfficialVerified && it.conflictsWithScannedCode
        }
        val observationVsOfficialConflict = officialNonDynamicCodes.isNotEmpty() &&
            observationCodes.any { obsCode -> obsCode !in officialNonDynamicCodes }

        val hasContradiction = officialInternalConflict || scannedMismatchConflict || observationVsOfficialConflict
        val contradictionReason = when {
            officialInternalConflict -> "Multiple conflicting official codes exist for this POI"
            scannedMismatchConflict -> "Scanned digits do not match the stored official access code"
            observationVsOfficialConflict -> "Local observation differs from the official access code"
            else -> null
        }

        // POI trust remains strictly independent from linked Intel trust (004C):
        // A COMMUNITY_CURATED / USER_OBSERVATION / AI_UNVERIFIED POI is NEVER promoted to VERIFIED.
        val poiBaseTrust = mapOriginToTrust(
            origin = poi.dataOrigin,
            status = poi.verificationStatus,
            entryPatchId = poi.patchId,
            activePatchId = activePatchId,
        )
        val hitTrust = when {
            officialInternalConflict -> ScannerTrustStatus.UNVERIFIED
            else -> poiBaseTrust
        }

        val category = resolveHitCategory(poi.category, assessedEntries.map { it.intel })
        val subtitleParts = buildList {
            add(poi.category.name)
            if (poi.sector.isNotBlank()) add("Sektor ${poi.sector}")
            if (candidate.isOtherMap) add("${poi.mapId} (${poi.modeId})")
        }

        return ScannerKnowledgeHit(
            id = "POI:${poi.id}",
            title = poi.name,
            subtitle = subtitleParts.joinToString(" · "),
            category = category,
            trustStatus = hitTrust,
            matchedBy = candidate.matchedBy,
            poi = poi,
            intelEntries = assessedEntries,
            isOtherMap = candidate.isOtherMap,
            hasContradiction = hasContradiction,
            contradictionReason = contradictionReason,
        )
    }

    private fun computeOverallTrustStatus(hits: List<ScannerKnowledgeHit>): ScannerTrustStatus {
        if (hits.isEmpty()) return ScannerTrustStatus.UNKNOWN
        val hasUnconflictedVerified = hits.any {
            it.trustStatus == ScannerTrustStatus.VERIFIED && !it.hasContradiction
        }
        if (hasUnconflictedVerified) return ScannerTrustStatus.VERIFIED

        if (hits.any { it.trustStatus == ScannerTrustStatus.VERIFIED && it.hasContradiction }) {
            return ScannerTrustStatus.UNVERIFIED
        }

        val hasUnconflictedCommunity = hits.any {
            it.trustStatus == ScannerTrustStatus.COMMUNITY && !it.hasContradiction
        }
        if (hasUnconflictedCommunity) return ScannerTrustStatus.COMMUNITY

        val hasObservation = hits.any { it.trustStatus == ScannerTrustStatus.OBSERVATION }
        if (hasObservation) {
            return ScannerTrustStatus.OBSERVATION
        }
        return ScannerTrustStatus.UNVERIFIED
    }

    private fun isPatchCurrent(entryPatchId: String, activePatchId: String?): Boolean =
        !activePatchId.isNullOrBlank() &&
            entryPatchId.isNotBlank() &&
            entryPatchId.equals(activePatchId, ignoreCase = true)

    private fun mapOriginToTrust(
        origin: KnowledgeDataOrigin,
        status: KnowledgeVerificationStatus,
        entryPatchId: String,
        activePatchId: String?,
    ): ScannerTrustStatus = when {
        status == KnowledgeVerificationStatus.REVOKED -> ScannerTrustStatus.UNKNOWN
        origin == KnowledgeDataOrigin.COMMUNITY_CURATED -> {
            if (status == KnowledgeVerificationStatus.STALE || !isPatchCurrent(entryPatchId, activePatchId)) {
                ScannerTrustStatus.UNVERIFIED
            } else {
                ScannerTrustStatus.COMMUNITY
            }
        }
        origin == KnowledgeDataOrigin.USER_OBSERVATION ||
            status == KnowledgeVerificationStatus.USER_OBSERVED -> ScannerTrustStatus.OBSERVATION
        origin == KnowledgeDataOrigin.OFFICIAL &&
            status == KnowledgeVerificationStatus.VERIFIED -> ScannerTrustStatus.VERIFIED
        else -> ScannerTrustStatus.UNVERIFIED
    }

    private fun resolveHitCategory(
        poiCategory: PoiCategory,
        intel: List<BunkerIntelRecord>,
    ): ScannerObjectCategory = when (poiCategory) {
        PoiCategory.BUNKER -> ScannerObjectCategory.BUNKER
        PoiCategory.ACCESS_SYSTEM -> ScannerObjectCategory.KEYPAD
        PoiCategory.KEYCARD_DOOR -> ScannerObjectCategory.KEYCARD_DOOR
        PoiCategory.SECRET_ROOM -> ScannerObjectCategory.SECRET_ROOM
        PoiCategory.BUY_STATION,
        PoiCategory.TACTICAL_OBJECT,
        PoiCategory.LANDMARK,
        PoiCategory.KEY_LOCATION,
        PoiCategory.BOSS,
        PoiCategory.HAZARD_POINT,
        PoiCategory.MISSION,
        PoiCategory.EXFIL,
        PoiCategory.BUILDING,
        -> ScannerObjectCategory.TACTICAL_OBJECT
        PoiCategory.OTHER -> when {
            intel.any { it.accessType == BunkerAccessType.KEYCARD } -> ScannerObjectCategory.KEYCARD_DOOR
            intel.any {
                it.accessType in setOf(
                    BunkerAccessType.STATIC_CODE,
                    BunkerAccessType.SEASONAL_CODE,
                    BunkerAccessType.DYNAMIC_MATCH_CODE,
                )
            } -> ScannerObjectCategory.KEYPAD
            else -> ScannerObjectCategory.TACTICAL_OBJECT
        }
    }

    private fun mapTargetTypeToCategory(targetType: RecognitionTargetType): ScannerObjectCategory =
        when (targetType) {
            RecognitionTargetType.POI -> ScannerObjectCategory.BUNKER
            RecognitionTargetType.BUNKER_INTEL,
            RecognitionTargetType.KEYPAD,
            -> ScannerObjectCategory.KEYPAD
            RecognitionTargetType.KEYCARD -> ScannerObjectCategory.KEYCARD_DOOR
            RecognitionTargetType.TACTICAL_OBJECT,
            RecognitionTargetType.WEAPON,
            RecognitionTargetType.APEX_ATTACHMENT,
            RecognitionTargetType.MAP,
            RecognitionTargetType.MAP_ZONE,
            RecognitionTargetType.MODE,
            -> ScannerObjectCategory.TACTICAL_OBJECT
        }

    private fun trustPriority(status: ScannerTrustStatus): Int = when (status) {
        ScannerTrustStatus.VERIFIED -> 0
        ScannerTrustStatus.COMMUNITY -> 1
        ScannerTrustStatus.OBSERVATION -> 2
        ScannerTrustStatus.UNVERIFIED -> 3
        ScannerTrustStatus.UNKNOWN -> 4
    }

    private data class MatchedPoiCandidate(
        val poi: PoiRecord,
        val matchedBy: String,
        val isOtherMap: Boolean,
    )
}

internal fun GameMode.toStorageModeId(): String = when (this) {
    GameMode.BattleRoyale -> "BATTLE_ROYALE"
    GameMode.Resurgence -> "RESURGENCE"
    GameMode.Dmz -> "DMZ"
}
