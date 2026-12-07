package com.zonepulse.app.scanner

import com.zonepulse.app.data.knowledge.BunkerIntelRecord
import com.zonepulse.app.data.knowledge.KnowledgeStatusAssessment
import com.zonepulse.app.data.knowledge.PoiRecord

/**
 * Traceable verification classification for every Scanner Intelligence Engine outcome.
 * Unverified OCR candidates or AI hypotheses must never be promoted to [VERIFIED].
 */
enum class ScannerTrustStatus {
    VERIFIED,
    COMMUNITY,
    UNVERIFIED,
    OBSERVATION,
    UNKNOWN,
}

enum class ScannerObjectCategory {
    BUNKER,
    KEYPAD,
    CODE_SEQUENCE,
    WRITTEN_HINT,
    KEYCARD_DOOR,
    SECRET_ROOM,
    TACTICAL_OBJECT,
    UNKNOWN,
}

enum class ScannerReadQuality {
    GOOD,
    UNCERTAIN,
    UNREADABLE,
    CAMERA_ERROR,
}

enum class ScannerAnalysisIssue {
    CAMERA_OR_OCR_ERROR,
    UNREADABLE_OR_BLURRY,
    UNCERTAIN_OCR_READ,
    MULTIPLE_CODES_DETECTED,
    MULTIPLE_CANDIDATES_MATCHED,
    NO_DATABASE_MATCH,
    CONFLICTING_INTEL,
    UNVERIFIED_ONLY,
    DYNAMIC_CODE_WARNING,
    STALE_PATCH_WARNING,
}

data class ExtractedCodeCandidate(
    val rawMatch: String,
    val normalizedDigits: String,
    val isUncertain: Boolean,
    val contextLine: String,
    val matchesVerifiedRecord: Boolean = false,
)

data class NormalizedOcrResult(
    val rawText: String,
    val normalizedText: String,
    val normalizedLines: List<String>,
    val searchTokens: List<String>,
    val readQuality: ScannerReadQuality,
    val extractedCodes: List<ExtractedCodeCandidate>,
    val inferredCategories: List<ScannerObjectCategory>,
    val noiseRatio: Double,
)

data class ScannerIntelCodeMatch(
    val intel: BunkerIntelRecord,
    val assessment: KnowledgeStatusAssessment,
    val trustStatus: ScannerTrustStatus,
    val matchesScannedCode: Boolean,
    val conflictsWithScannedCode: Boolean,
)

data class ScannerKnowledgeHit(
    val id: String,
    val title: String,
    val subtitle: String,
    val category: ScannerObjectCategory,
    val trustStatus: ScannerTrustStatus,
    val matchedBy: String,
    val poi: PoiRecord? = null,
    val intelEntries: List<ScannerIntelCodeMatch> = emptyList(),
    val isOtherMap: Boolean = false,
    val hasContradiction: Boolean = false,
    val contradictionReason: String? = null,
)

data class ScannerIntelligenceResult(
    val rawText: String,
    val normalizedText: String,
    val normalizedLines: List<String>,
    val readQuality: ScannerReadQuality,
    val trustStatus: ScannerTrustStatus,
    val detectedCategories: List<ScannerObjectCategory>,
    val extractedCodes: List<ExtractedCodeCandidate>,
    val matches: List<ScannerKnowledgeHit>,
    val issues: Set<ScannerAnalysisIssue>,
    val isEditedInput: Boolean,
    val activeMapId: String,
    val activeModeId: String,
    val activePatchId: String?,
)
