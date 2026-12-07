package com.zonepulse.app.scanner

import com.zonepulse.app.data.knowledge.BunkerIntelRecord
import com.zonepulse.app.data.knowledge.KnowledgeDataOrigin
import com.zonepulse.app.data.knowledge.KnowledgeFreshnessStatus
import com.zonepulse.app.data.knowledge.KnowledgeRepository
import com.zonepulse.app.data.knowledge.KnowledgeStatusAssessment
import com.zonepulse.app.data.knowledge.KnowledgeVerificationStatus
import com.zonepulse.app.data.knowledge.PoiRecord
import com.zonepulse.app.data.prefs.HistoricalScanSnapshot
import javax.inject.Inject
import javax.inject.Singleton

data class HistoricalScanReevaluation(
    val snapshot: HistoricalScanSnapshot,
    val activePatchId: String?,
    val isPatchMismatch: Boolean,
    val liveResult: ScannerIntelligenceResult?,
    val livePoi: PoiRecord?,
    val liveIntel: BunkerIntelRecord?,
    val liveIntelAssessment: KnowledgeStatusAssessment?,
    val liveTrustStatus: ScannerTrustStatus,
)

@Singleton
class HistoricalScanReevaluator @Inject constructor(
    private val knowledgeRepository: KnowledgeRepository,
    private val scannerIntelligenceEngine: ScannerIntelligenceEngine,
) {
    suspend fun reevaluate(
        snapshot: HistoricalScanSnapshot,
        activePatchId: String?,
        languageCode: String? = null,
    ): HistoricalScanReevaluation {
        val cleanActivePatch = activePatchId?.trim()?.takeIf { it.isNotEmpty() }
        val isPatchMismatch = computeScanPatchMismatch(
            patchIdAtScan = snapshot.patchIdAtScan,
            currentPatchId = cleanActivePatch,
        )

        val queryText = snapshot.rawText.ifBlank { snapshot.normalizedText }.trim()
        val liveResult = if (queryText.isNotEmpty()) {
            runCatching {
                scannerIntelligenceEngine.analyze(
                    rawText = queryText,
                    activeMapId = snapshot.mapId,
                    activeModeId = snapshot.modeId,
                    languageCode = languageCode,
                    hadCameraOrOcrError = false,
                    isEditedInput = false,
                )
            }.getOrNull()
        } else {
            null
        }

        val livePoi = snapshot.matchedPoiId?.let { poiId ->
            runCatching { knowledgeRepository.getPoiById(poiId) }.getOrNull()
        }
        val liveIntel = snapshot.matchedIntelId?.let { intelId ->
            runCatching { knowledgeRepository.getBunkerIntelById(intelId, cleanActivePatch) }.getOrNull()
        }
        val liveAssessment = liveIntel?.let { intel ->
            knowledgeRepository.assessIntelStatus(intel, cleanActivePatch)
        }

        // Live trust strictly reflects the current Knowledge Engine, NEVER promoted from historical trustStatusAtScan.
        val liveTrustStatus = resolveLiveTrustStatus(
            liveResult = liveResult,
            livePoi = livePoi,
            liveIntel = liveIntel,
            liveAssessment = liveAssessment,
        )

        return HistoricalScanReevaluation(
            snapshot = snapshot,
            activePatchId = cleanActivePatch,
            isPatchMismatch = isPatchMismatch,
            liveResult = liveResult,
            livePoi = livePoi,
            liveIntel = liveIntel,
            liveIntelAssessment = liveAssessment,
            liveTrustStatus = liveTrustStatus,
        )
    }

    companion object {
        fun computeScanPatchMismatch(
            patchIdAtScan: String?,
            currentPatchId: String?,
        ): Boolean {
            val scanPatch = patchIdAtScan?.trim()?.takeIf { it.isNotEmpty() }
            val activePatch = currentPatchId?.trim()?.takeIf { it.isNotEmpty() }
            if (scanPatch == null && activePatch == null) return false
            if (scanPatch == null || activePatch == null) return true
            return !scanPatch.equals(activePatch, ignoreCase = true)
        }

        internal fun resolveLiveTrustStatus(
            liveResult: ScannerIntelligenceResult?,
            livePoi: PoiRecord?,
            liveIntel: BunkerIntelRecord?,
            liveAssessment: KnowledgeStatusAssessment?,
        ): ScannerTrustStatus {
            if (liveResult != null && liveResult.matches.isNotEmpty()) {
                return liveResult.trustStatus
            }
            if (liveIntel != null && liveAssessment != null) {
                return when {
                    liveAssessment.freshness == KnowledgeFreshnessStatus.REVOKED -> ScannerTrustStatus.UNKNOWN
                    liveIntel.dataOrigin == KnowledgeDataOrigin.COMMUNITY_CURATED -> {
                        if (liveAssessment.freshness == KnowledgeFreshnessStatus.STALE_PATCH) {
                            ScannerTrustStatus.UNVERIFIED
                        } else {
                            ScannerTrustStatus.COMMUNITY
                        }
                    }
                    liveIntel.dataOrigin == KnowledgeDataOrigin.USER_OBSERVATION -> ScannerTrustStatus.OBSERVATION
                    liveIntel.dataOrigin == KnowledgeDataOrigin.AI_UNVERIFIED -> ScannerTrustStatus.UNVERIFIED
                    liveIntel.isOfficialVerified && liveAssessment.isCurrentForPatch -> ScannerTrustStatus.VERIFIED
                    else -> ScannerTrustStatus.UNVERIFIED
                }
            }
            if (livePoi != null) {
                return when {
                    livePoi.verificationStatus == KnowledgeVerificationStatus.REVOKED -> ScannerTrustStatus.UNKNOWN
                    livePoi.dataOrigin == KnowledgeDataOrigin.COMMUNITY_CURATED -> {
                        if (livePoi.verificationStatus == KnowledgeVerificationStatus.STALE) {
                            ScannerTrustStatus.UNVERIFIED
                        } else {
                            ScannerTrustStatus.COMMUNITY
                        }
                    }
                    livePoi.dataOrigin == KnowledgeDataOrigin.USER_OBSERVATION -> ScannerTrustStatus.OBSERVATION
                    livePoi.isOfficialVerified -> ScannerTrustStatus.VERIFIED
                    else -> ScannerTrustStatus.UNVERIFIED
                }
            }
            return ScannerTrustStatus.UNKNOWN
        }
    }
}
