package com.zonepulse.app.data.knowledge

enum class PoiCategory {
    BUNKER,
    ACCESS_SYSTEM,
    KEYCARD_DOOR,
    SECRET_ROOM,
    BUY_STATION,
    TACTICAL_OBJECT,
    LANDMARK,
    KEY_LOCATION,
    BOSS,
    HAZARD_POINT,
    MISSION,
    EXFIL,
    BUILDING,
    OTHER,
    ;

    companion object {
        fun fromStorage(raw: String?): PoiCategory =
            entries.firstOrNull { it.name.equals(raw?.trim(), ignoreCase = true) } ?: OTHER
    }
}

enum class BunkerAccessType {
    STATIC_CODE,
    SEASONAL_CODE,
    DYNAMIC_MATCH_CODE,
    KEYCARD,
    PUZZLE,
    POWER_RESTORE,
    BIOMETRIC,
    UNKNOWN,
    ;

    companion object {
        fun fromStorage(raw: String?): BunkerAccessType =
            entries.firstOrNull { it.name.equals(raw?.trim(), ignoreCase = true) } ?: UNKNOWN
    }
}

enum class CodeValidityScope {
    STATIC,
    SEASONAL,
    DYNAMIC,
    ;

    val allowsPermanentDisplay: Boolean
        get() = this == STATIC

    companion object {
        fun fromStorage(raw: String?): CodeValidityScope =
            entries.firstOrNull { it.name.equals(raw?.trim(), ignoreCase = true) } ?: DYNAMIC
    }
}

enum class KnowledgeDataOrigin {
    OFFICIAL,
    COMMUNITY_CURATED,
    USER_OBSERVATION,
    AI_UNVERIFIED,
    ;

    val isOfficial: Boolean
        get() = this == OFFICIAL

    val isProtectedNonOfficial: Boolean
        get() = this != OFFICIAL

    companion object {
        fun fromStorage(raw: String?): KnowledgeDataOrigin =
            entries.firstOrNull { it.name.equals(raw?.trim(), ignoreCase = true) } ?: AI_UNVERIFIED
    }
}

enum class KnowledgeVerificationStatus {
    VERIFIED,
    STALE,
    UNVERIFIED,
    USER_OBSERVED,
    AI_SUGGESTED,
    REVOKED,
    ;

    companion object {
        fun fromStorage(raw: String?): KnowledgeVerificationStatus =
            entries.firstOrNull { it.name.equals(raw?.trim(), ignoreCase = true) } ?: UNVERIFIED
    }
}

enum class KnowledgeTrustLevel {
    A,
    B,
    C,
    NONE,
    ;

    companion object {
        fun fromStorage(raw: String?): KnowledgeTrustLevel = when (raw?.trim()?.uppercase()) {
            "A", "HIGH" -> A
            "B", "MEDIUM" -> B
            "C", "LOW" -> C
            else -> NONE
        }
    }
}

enum class KnowledgeFreshnessStatus {
    CURRENT,
    STALE_PATCH,
    DYNAMIC_PER_MATCH,
    UNVERIFIED,
    COMMUNITY_CURATED,
    REVOKED,
}

enum class RecognitionTargetType {
    POI,
    BUNKER_INTEL,
    MAP,
    MAP_ZONE,
    WEAPON,
    APEX_ATTACHMENT,
    TACTICAL_OBJECT,
    KEYCARD,
    KEYPAD,
    MODE,
    ;

    companion object {
        fun fromStorage(raw: String?): RecognitionTargetType =
            entries.firstOrNull { it.name.equals(raw?.trim(), ignoreCase = true) } ?: TACTICAL_OBJECT
    }
}

enum class RecognitionType {
    OCR_TEXT,
    OCR_CODE_CONTEXT,
    VISUAL_LABEL,
    SYMBOL,
    AUDIO_CALLOUT,
    ;

    companion object {
        fun fromStorage(raw: String?): RecognitionType =
            entries.firstOrNull { it.name.equals(raw?.trim(), ignoreCase = true) } ?: OCR_TEXT
    }
}

enum class MapZoneType {
    HAZARD,
    GAS_RADIATION,
    BOSS_ZONE,
    EXTRACTION_ZONE,
    KEY_ZONE,
    RESTRICTED_AREA,
    LOOT_TIER,
    OTHER,
    ;

    companion object {
        fun fromStorage(raw: String?): MapZoneType =
            entries.firstOrNull { it.name.equals(raw?.trim(), ignoreCase = true) } ?: OTHER
    }
}

data class PoiRecord(
    val id: String,
    val mapId: String,
    val modeId: String,
    val name: String,
    val category: PoiCategory,
    val sector: String,
    val normalizedX: Double?,
    val normalizedY: Double?,
    val sourceId: String?,
    val sourcePublisher: String?,
    val sourceUrl: String?,
    val checkedAt: String?,
    val verificationStatus: KnowledgeVerificationStatus,
    val dataOrigin: KnowledgeDataOrigin,
    val patchId: String,
    val layerId: String = "surface",
    val subCategory: String = "",
    val notes: String = "",
    val updatedAt: String = "",
) {
    val isOfficialVerified: Boolean
        get() = dataOrigin == KnowledgeDataOrigin.OFFICIAL &&
            verificationStatus == KnowledgeVerificationStatus.VERIFIED

    val hasCoordinates: Boolean
        get() = normalizedX != null && normalizedY != null
}

data class MapZoneRecord(
    val id: String,
    val mapId: String,
    val modeId: String,
    val layerId: String,
    val name: String,
    val zoneType: MapZoneType,
    val shapeType: GeometryShapeType,
    val geometryJson: String,
    val points: List<NormalizedPoint>,
    val centerX: Double?,
    val centerY: Double?,
    val radius: Double?,
    val colorToken: String,
    val notes: String,
    val sourceId: String?,
    val sourcePublisher: String?,
    val sourceUrl: String?,
    val checkedAt: String?,
    val verificationStatus: KnowledgeVerificationStatus,
    val dataOrigin: KnowledgeDataOrigin,
    val patchId: String,
    val updatedAt: String,
) {
    val isOfficialVerified: Boolean
        get() = dataOrigin == KnowledgeDataOrigin.OFFICIAL &&
            verificationStatus == KnowledgeVerificationStatus.VERIFIED
}

data class BunkerIntelRecord(
    val id: String,
    val poiId: String,
    val accessType: BunkerAccessType,
    val accessCode: String,
    val instructions: String,
    val patchId: String,
    val validityType: CodeValidityScope,
    val sourceId: String?,
    val sourcePublisher: String?,
    val sourceUrl: String?,
    val confidence: KnowledgeTrustLevel,
    val verificationStatus: KnowledgeVerificationStatus,
    val dataOrigin: KnowledgeDataOrigin,
    val verifiedAt: String,
    val freshness: KnowledgeFreshnessStatus,
    val isCurrentForPatch: Boolean,
) {
    val isOfficialVerified: Boolean
        get() = dataOrigin == KnowledgeDataOrigin.OFFICIAL &&
            verificationStatus == KnowledgeVerificationStatus.VERIFIED

    /**
     * Strict 6-condition rule (003D / 003E):
     * Dynamic codes, stale/unverified patches, community-curated entries, and observations
     * can NEVER be presented as permanently valid.
     */
    val isPermanent: Boolean
        get() = dataOrigin == KnowledgeDataOrigin.OFFICIAL &&
            verificationStatus == KnowledgeVerificationStatus.VERIFIED &&
            isCurrentForPatch &&
            freshness == KnowledgeFreshnessStatus.CURRENT &&
            validityType == CodeValidityScope.STATIC &&
            accessType != BunkerAccessType.DYNAMIC_MATCH_CODE

    val isDynamicPerMatch: Boolean
        get() = validityType == CodeValidityScope.DYNAMIC ||
            accessType == BunkerAccessType.DYNAMIC_MATCH_CODE

    val requiresInMatchVerification: Boolean
        get() = isDynamicPerMatch ||
            !isOfficialVerified ||
            freshness != KnowledgeFreshnessStatus.CURRENT ||
            !isCurrentForPatch
}

data class OfficialVsUnverifiedPois(
    val officialVerified: List<PoiRecord>,
    val unverifiedObservations: List<PoiRecord>,
    val communityCurated: List<PoiRecord> = emptyList(),
)

data class OfficialVsUnverifiedIntel(
    val officialVerified: List<BunkerIntelRecord>,
    val unverifiedObservations: List<BunkerIntelRecord>,
    val communityCurated: List<BunkerIntelRecord> = emptyList(),
)

data class OfficialVsUnverifiedZones(
    val officialVerified: List<MapZoneRecord>,
    val unverifiedObservations: List<MapZoneRecord>,
    val communityCurated: List<MapZoneRecord> = emptyList(),
)

data class BunkerWithPoi(
    val poi: PoiRecord,
    val intel: OfficialVsUnverifiedIntel,
)

data class AliasResolution(
    val aliasId: String,
    val canonicalTerm: String,
    val matchedToken: String,
    val alternativeSpellings: List<String>,
    val targetId: String,
    val targetType: RecognitionTargetType,
    val recognitionType: RecognitionType,
    val languageCode: String,
    val dataOrigin: KnowledgeDataOrigin,
    val verificationStatus: KnowledgeVerificationStatus,
) {
    val isOfficial: Boolean
        get() = dataOrigin == KnowledgeDataOrigin.OFFICIAL &&
            verificationStatus == KnowledgeVerificationStatus.VERIFIED
}

data class KnowledgeStatusAssessment(
    val intelId: String,
    val isOfficial: Boolean,
    val isVerified: Boolean,
    val isPermanent: Boolean,
    val isCurrentForPatch: Boolean,
    val trustLevel: KnowledgeTrustLevel,
    val validityScope: CodeValidityScope,
    val freshness: KnowledgeFreshnessStatus,
    val statusNote: String,
)

data class KnowledgeMatch(
    val targetId: String,
    val targetType: RecognitionTargetType,
    val title: String,
    val subtitle: String,
    val modeId: String?,
    val mapId: String?,
    val matchedBy: String,
    val dataOrigin: KnowledgeDataOrigin,
    val verificationStatus: KnowledgeVerificationStatus,
    val trustLevel: KnowledgeTrustLevel,
    val poi: PoiRecord? = null,
    val bunkerIntel: BunkerIntelRecord? = null,
    val mapZone: MapZoneRecord? = null,
)

enum class ObservationDeleteResult {
    DELETED,
    NOT_FOUND,
    FORBIDDEN_ORIGIN,
    BLOCKED_BY_PROTECTED_DEPENDENCY,
}

