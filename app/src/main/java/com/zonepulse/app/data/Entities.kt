package com.zonepulse.app.data

import androidx.room.Entity
import androidx.room.ColumnInfo
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

/** Official facts are kept separate from community observations and calculated values. */
@Entity(tableName = "content_sources", indices = [Index("url")])
data class ContentSourceEntity(
    @PrimaryKey val id: String,
    val url: String,
    val publisher: String,
    val checkedAt: String,
)

@Entity(tableName = "catalog_state")
data class CatalogStateEntity(
    @PrimaryKey val id: String = "official_catalog",
    val version: Int,
    @ColumnInfo(defaultValue = "'season-1-reloaded'") val patchId: String = "season-1-reloaded",
    @ColumnInfo(defaultValue = "'Season 1 Reloaded'") val patchLabel: String = "Season 1 Reloaded",
    @ColumnInfo(defaultValue = "''") val updatedAt: String = "",
)

@Entity(
    tableName = "game_maps",
    indices = [Index("modeId"), Index("sourceId"), Index("availabilityStatus")],
    foreignKeys = [
        ForeignKey(
            entity = ContentSourceEntity::class,
            parentColumns = ["id"],
            childColumns = ["sourceId"],
            onDelete = ForeignKey.RESTRICT,
        ),
    ],
)
data class GameMapEntity(
    @PrimaryKey val id: String,
    val name: String,
    val modeId: String,
    val description: String,
    val sourceId: String,
    val dataVersion: Int,
    @ColumnInfo(defaultValue = "'ACTIVE'") val availabilityStatus: String = "ACTIVE",
)

@Entity(
    tableName = "apex_attachments",
    indices = [Index("weapon"), Index("sourceId")],
    foreignKeys = [
        ForeignKey(
            entity = ContentSourceEntity::class,
            parentColumns = ["id"],
            childColumns = ["sourceId"],
            onDelete = ForeignKey.RESTRICT,
        ),
    ],
)
data class ApexAttachmentEntity(
    @PrimaryKey val id: String,
    val name: String,
    val weapon: String,
    val effect: String,
    val availability: String,
    /** Comma-separated normalized slot IDs, for example LASER. */
    val blockedSlots: String,
    val sourceId: String,
    val dataVersion: Int,
)

/** A missing measurement stays SQL NULL and therefore cannot produce a Meta Score. */
@Entity(tableName = "meta_score_measurements", primaryKeys = ["buildId", "scenarioId"])
data class MetaScoreMeasurementEntity(
    val buildId: String,
    val scenarioId: String,
    val damagePressure: Double?,
    val control: Double?,
    val handling: Double?,
    val magazineUptime: Double?,
    val roleFit: Double?,
    val confidence: String?,
    val sampleCount: Int,
    val sourceId: String?,
    val measuredAt: String?,
)

/** A canonical weapon entry. Asset references are optional and do not imply image permission. */
@Entity(
    tableName = "weapons",
    indices = [Index("weaponClass"), Index("sourceId")],
    foreignKeys = [
        ForeignKey(
            entity = ContentSourceEntity::class,
            parentColumns = ["id"],
            childColumns = ["sourceId"],
            onDelete = ForeignKey.SET_NULL,
        ),
    ],
)
data class WeaponEntity(
    @PrimaryKey val id: String,
    val name: String,
    val weaponClass: String,
    val imageAssetRef: String?,
    val sourceId: String?,
    val dataVersion: Int,
)

/** Attachment facts are stored once and referenced from compatibility and build rows. */
@Entity(
    tableName = "weapon_attachments",
    indices = [Index("slotId"), Index("sourceId")],
    foreignKeys = [
        ForeignKey(
            entity = ContentSourceEntity::class,
            parentColumns = ["id"],
            childColumns = ["sourceId"],
            onDelete = ForeignKey.SET_NULL,
        ),
    ],
)
data class WeaponAttachmentEntity(
    @PrimaryKey val id: String,
    val name: String,
    val slotId: String,
    val effect: String,
    val availabilityStatus: String,
    val sourceId: String?,
    val dataVersion: Int,
    /** Comma-separated normalized slot IDs blocked when this conversion attachment is installed. */
    @ColumnInfo(defaultValue = "''") val blockedSlots: String = "",
)

@Entity(
    tableName = "weapon_attachment_compatibility",
    primaryKeys = ["weaponId", "attachmentId"],
    indices = [Index("attachmentId"), Index("sourceId")],
    foreignKeys = [
        ForeignKey(
            entity = WeaponEntity::class,
            parentColumns = ["id"],
            childColumns = ["weaponId"],
            onDelete = ForeignKey.CASCADE,
        ),
        ForeignKey(
            entity = WeaponAttachmentEntity::class,
            parentColumns = ["id"],
            childColumns = ["attachmentId"],
            onDelete = ForeignKey.CASCADE,
        ),
        ForeignKey(
            entity = ContentSourceEntity::class,
            parentColumns = ["id"],
            childColumns = ["sourceId"],
            onDelete = ForeignKey.SET_NULL,
        ),
    ],
)
data class WeaponAttachmentCompatibilityEntity(
    val weaponId: String,
    val attachmentId: String,
    val sourceId: String?,
)

/** A versioned loadout claim; evidenceType separates official facts from measurements/observations. */
@Entity(
    tableName = "weapon_builds",
    indices = [Index("weaponId"), Index("modeId", "patchId"), Index("sourceId")],
    foreignKeys = [
        ForeignKey(
            entity = WeaponEntity::class,
            parentColumns = ["id"],
            childColumns = ["weaponId"],
            onDelete = ForeignKey.CASCADE,
        ),
        ForeignKey(
            entity = ContentSourceEntity::class,
            parentColumns = ["id"],
            childColumns = ["sourceId"],
            onDelete = ForeignKey.SET_NULL,
        ),
    ],
)
data class WeaponBuildEntity(
    @PrimaryKey val id: String,
    val weaponId: String,
    val modeId: String,
    val roleId: String,
    val patchId: String,
    val label: String,
    val evidenceType: String,
    val status: String,
    val sourceId: String?,
    val lastVerifiedAt: String?,
    val dataVersion: Int,
    @ColumnInfo(defaultValue = "'EDITORIAL'") val recommendationTier: String = "EDITORIAL",
    @ColumnInfo(defaultValue = "''") val focusLabel: String = "",
    @ColumnInfo(defaultValue = "''") val rationale: String = "",
    val buildCode: String? = null,
    val ttkMs: Int? = null,
    val pickRatePercent: Double? = null,
    val easeScore: Double? = null,
    val baseRecoilRise: Double? = null,
    val baseRecoilDrift: Double? = null,
    val baseRecoilSpread: Double? = null,
    val metaRecoilRise: Double? = null,
    val metaRecoilDrift: Double? = null,
    val metaRecoilSpread: Double? = null,
)

/** Mode-specific meta ranking entries for ZonePulse (strictly isolated by modeId). */
@Entity(
    tableName = "meta_rankings",
    primaryKeys = ["modeId", "roleId", "rank"],
    indices = [Index("weaponId"), Index("primaryBuildId"), Index("patchId"), Index("sourceId")],
    foreignKeys = [
        ForeignKey(
            entity = WeaponEntity::class,
            parentColumns = ["id"],
            childColumns = ["weaponId"],
            onDelete = ForeignKey.CASCADE,
        ),
        ForeignKey(
            entity = ContentSourceEntity::class,
            parentColumns = ["id"],
            childColumns = ["sourceId"],
            onDelete = ForeignKey.SET_NULL,
        ),
    ],
)
data class MetaRankingEntity(
    val modeId: String,
    val roleId: String,
    val rank: Int,
    val weaponId: String,
    val primaryBuildId: String?,
    val patchId: String,
    val badgeLabel: String,
    val tierLabel: String,
    val sourceId: String?,
    val updatedAt: String,
    val status: String,
    val dataVersion: Int,
)

/** The composite key enforces one selected attachment for each slot on a build. */
@Entity(
    tableName = "weapon_build_attachments",
    primaryKeys = ["buildId", "slotId"],
    indices = [Index("attachmentId")],
    foreignKeys = [
        ForeignKey(
            entity = WeaponBuildEntity::class,
            parentColumns = ["id"],
            childColumns = ["buildId"],
            onDelete = ForeignKey.CASCADE,
        ),
        ForeignKey(
            entity = WeaponAttachmentEntity::class,
            parentColumns = ["id"],
            childColumns = ["attachmentId"],
            onDelete = ForeignKey.RESTRICT,
        ),
    ],
)
data class WeaponBuildAttachmentEntity(
    val buildId: String,
    val slotId: String,
    val attachmentId: String,
    val slotOrder: Int,
)

/** Verified patch-note deltas kept strictly separate from Meta Score or community picks. */
@Entity(
    tableName = "patch_changes",
    indices = [Index("weaponId"), Index("patchId"), Index("sourceId")],
    foreignKeys = [
        ForeignKey(
            entity = WeaponEntity::class,
            parentColumns = ["id"],
            childColumns = ["weaponId"],
            onDelete = ForeignKey.SET_NULL,
        ),
        ForeignKey(
            entity = ContentSourceEntity::class,
            parentColumns = ["id"],
            childColumns = ["sourceId"],
            onDelete = ForeignKey.SET_NULL,
        ),
    ],
)
data class PatchChangeEntryEntity(
    @PrimaryKey val id: String,
    val weaponId: String?,
    val modeScope: String,
    val patchId: String,
    val patchLabel: String,
    val publishedAt: String,
    val changeType: String,
    val summary: String,
    val sourceId: String?,
    val status: String,
    val dataVersion: Int,
)

/**
 * Shared tactical point of interest (bunker, access system, secret room, tactical landmark).
 * Normalized coordinates remain nullable so unverified positions are never fabricated.
 */
@Entity(
    tableName = "pois",
    indices = [
        Index("mapId", "modeId"),
        Index("mapId", "modeId", "layerId"),
        Index("modeId", "category"),
        Index("sourceId"),
        Index("dataOrigin", "verificationStatus"),
    ],
    foreignKeys = [
        ForeignKey(
            entity = GameMapEntity::class,
            parentColumns = ["id"],
            childColumns = ["mapId"],
            onDelete = ForeignKey.CASCADE,
        ),
        ForeignKey(
            entity = ContentSourceEntity::class,
            parentColumns = ["id"],
            childColumns = ["sourceId"],
            onDelete = ForeignKey.SET_NULL,
        ),
    ],
)
data class PoiEntity(
    @PrimaryKey val id: String,
    val mapId: String,
    val modeId: String,
    val name: String,
    val category: String,
    val sector: String,
    val normalizedX: Double?,
    val normalizedY: Double?,
    val sourceId: String?,
    val verificationStatus: String,
    val dataOrigin: String = "OFFICIAL",
    val patchId: String = "",
    val dataVersion: Int = 0,
    @ColumnInfo(defaultValue = "'surface'") val layerId: String = "surface",
    @ColumnInfo(defaultValue = "''") val subCategory: String = "",
    @ColumnInfo(defaultValue = "''") val notes: String = "",
    @ColumnInfo(defaultValue = "''") val updatedAt: String = "",
)

/**
 * Bunker, keypad, keycard, or secret-room access intel linked to a [PoiEntity].
 * Strictly distinguishes STATIC, SEASONAL, and DYNAMIC validity and separates OFFICIAL facts
 * from USER_OBSERVATION / AI_UNVERIFIED entries.
 */
@Entity(
    tableName = "bunker_intel",
    indices = [
        Index("poiId"),
        Index("patchId", "validityType"),
        Index("sourceId"),
        Index("dataOrigin", "verificationStatus"),
    ],
    foreignKeys = [
        ForeignKey(
            entity = PoiEntity::class,
            parentColumns = ["id"],
            childColumns = ["poiId"],
            onDelete = ForeignKey.CASCADE,
        ),
        ForeignKey(
            entity = ContentSourceEntity::class,
            parentColumns = ["id"],
            childColumns = ["sourceId"],
            onDelete = ForeignKey.SET_NULL,
        ),
    ],
)
data class BunkerIntelEntity(
    @PrimaryKey val id: String,
    val poiId: String,
    val accessType: String,
    val accessCode: String,
    val instructions: String,
    val patchId: String,
    val validityType: String,
    val sourceId: String?,
    val confidence: String,
    val verificationStatus: String,
    val dataOrigin: String = "OFFICIAL",
    val verifiedAt: String = "",
    val dataVersion: Int = 0,
)

/**
 * Canonical keywords and alternative OCR/spoken spellings mapped to tactical knowledge entries.
 */
@Entity(
    tableName = "recognition_aliases",
    indices = [
        Index("canonicalTerm"),
        Index("targetType", "targetId"),
        Index("recognitionType", "languageCode"),
        Index("sourceId"),
    ],
    foreignKeys = [
        ForeignKey(
            entity = ContentSourceEntity::class,
            parentColumns = ["id"],
            childColumns = ["sourceId"],
            onDelete = ForeignKey.SET_NULL,
        ),
    ],
)
data class RecognitionAliasEntity(
    @PrimaryKey val id: String,
    val canonicalTerm: String,
    val alternativeSpellings: String,
    val targetId: String,
    val targetType: String,
    val recognitionType: String,
    val languageCode: String,
    val dataOrigin: String = "OFFICIAL",
    val verificationStatus: String = "VERIFIED",
    val sourceId: String? = null,
    val dataVersion: Int = 0,
)

/**
 * Tactical map zone (hazard/gas zone, boss territory, extraction zone, key zone, restricted area).
 * Geometry is always validated via GeometryValidator before persistence and rendering.
 */
@Entity(
    tableName = "map_zones",
    indices = [
        Index("mapId", "modeId", "layerId"),
        Index("modeId", "zoneType"),
        Index("sourceId"),
        Index("dataOrigin", "verificationStatus"),
    ],
    foreignKeys = [
        ForeignKey(
            entity = GameMapEntity::class,
            parentColumns = ["id"],
            childColumns = ["mapId"],
            onDelete = ForeignKey.CASCADE,
        ),
        ForeignKey(
            entity = ContentSourceEntity::class,
            parentColumns = ["id"],
            childColumns = ["sourceId"],
            onDelete = ForeignKey.SET_NULL,
        ),
    ],
)
data class MapZoneEntity(
    @PrimaryKey val id: String,
    val mapId: String,
    val modeId: String,
    val layerId: String = "surface",
    val name: String,
    val zoneType: String,
    val shapeType: String,
    val geometryJson: String,
    val centerX: Double? = null,
    val centerY: Double? = null,
    val radius: Double? = null,
    val colorToken: String = "amber",
    val notes: String = "",
    val sourceId: String? = null,
    val verificationStatus: String = "VERIFIED",
    val dataOrigin: String = "OFFICIAL",
    val patchId: String = "",
    val updatedAt: String = "",
    val dataVersion: Int = 0,
)
