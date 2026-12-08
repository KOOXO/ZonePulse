package com.zonepulse.app.data.sync

import com.zonepulse.app.data.ApexAttachmentEntity
import com.zonepulse.app.data.BunkerIntelEntity
import com.zonepulse.app.data.ContentSourceEntity
import com.zonepulse.app.data.GameMapEntity
import com.zonepulse.app.data.MapZoneEntity
import com.zonepulse.app.data.MetaRankingEntity
import com.zonepulse.app.data.MetaScoreMeasurementEntity
import com.zonepulse.app.data.PatchChangeEntryEntity
import com.zonepulse.app.data.PoiEntity
import com.zonepulse.app.data.RecognitionAliasEntity
import com.zonepulse.app.data.WeaponAttachmentCompatibilityEntity
import com.zonepulse.app.data.WeaponAttachmentEntity
import com.zonepulse.app.data.WeaponBuildAttachmentEntity
import com.zonepulse.app.data.WeaponBuildEntity
import com.zonepulse.app.data.WeaponEntity

data class CatalogManifest(
    val schemaVersion: Int,
    val catalogVersion: Int,
    val patchId: String,
    val patchLabel: String,
    val publishedAtUtc: String,
    val minAppVersionCode: Int,
    val catalogUrl: String,
    val catalogSha256: String,
    val signatureAlg: String,
    val signature: String,
    val revokedBuildIds: List<String>,
)

data class CatalogBuildBundle(
    val build: WeaponBuildEntity,
    val attachments: List<WeaponBuildAttachmentEntity>,
)

data class CatalogPayload(
    val schemaVersion: Int,
    val catalogVersion: Int,
    val patchId: String,
    val patchLabel: String,
    val updatedAt: String,
    val revokedBuildIds: List<String>,
    val sources: List<ContentSourceEntity>,
    val maps: List<GameMapEntity>,
    val apexAttachments: List<ApexAttachmentEntity>,
    val weapons: List<WeaponEntity>,
    val weaponAttachments: List<WeaponAttachmentEntity>,
    val compatibility: List<WeaponAttachmentCompatibilityEntity>,
    val builds: List<CatalogBuildBundle>,
    val rankings: List<MetaRankingEntity>,
    val measurements: List<MetaScoreMeasurementEntity>,
    val patchChanges: List<PatchChangeEntryEntity>,
    val hasPoisSection: Boolean = false,
    val hasMapZonesSection: Boolean = false,
    val hasBunkerIntelSection: Boolean = false,
    val hasRecognitionAliasesSection: Boolean = false,
    val pois: List<PoiEntity> = emptyList(),
    val mapZones: List<MapZoneEntity> = emptyList(),
    val bunkerIntel: List<BunkerIntelEntity> = emptyList(),
    val recognitionAliases: List<RecognitionAliasEntity> = emptyList(),
)

enum class CatalogSyncStatus {
    NOT_SEEDED,
    SEEDED,
    UP_TO_DATE,
    UPDATED,
    OFFLINE,
    FAILED,
    UNCONFIGURED,
}

sealed interface CatalogBootstrapState {
    data object Seeding : CatalogBootstrapState

    data class Ready(
        val catalogVersion: Int,
        val patchId: String,
        val patchLabel: String,
        val weaponCount: Int,
        val hadSeedErrorWithCachedFallback: Boolean = false,
    ) : CatalogBootstrapState

    data class Failed(
        val reason: String,
        val attemptCount: Int,
    ) : CatalogBootstrapState
}

data class CatalogSyncSnapshot(
    val status: CatalogSyncStatus,
    val catalogVersion: Int,
    val lastAttemptEpochMs: Long,
    val lastSuccessEpochMs: Long,
    val errorCode: String?,
)

sealed interface CatalogSyncOutcome {
    data class Updated(val catalogVersion: Int, val patchId: String) : CatalogSyncOutcome
    data class UpToDate(val catalogVersion: Int) : CatalogSyncOutcome
    data object Unconfigured : CatalogSyncOutcome
    data class TransientFailure(val reason: String) : CatalogSyncOutcome
    data class SecurityOrSchemaFailure(val reason: String) : CatalogSyncOutcome
}
