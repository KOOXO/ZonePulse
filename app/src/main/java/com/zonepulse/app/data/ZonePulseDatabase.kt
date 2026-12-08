package com.zonepulse.app.data

import androidx.room.Dao
import androidx.room.Database
import androidx.room.AutoMigration
import androidx.room.Insert
import androidx.room.Query
import androidx.room.OnConflictStrategy
import androidx.room.RoomDatabase
import androidx.room.Upsert
import com.zonepulse.app.data.knowledge.KnowledgeDao
import kotlinx.coroutines.flow.Flow

@Dao
interface GameCatalogDao {
    @Query("SELECT version FROM catalog_state WHERE id = 'official_catalog' LIMIT 1")
    suspend fun getCatalogVersion(): Int?

    @Query("SELECT * FROM catalog_state WHERE id = 'official_catalog' LIMIT 1")
    fun observeCatalogState(): Flow<CatalogStateEntity?>

    @Query("SELECT * FROM catalog_state WHERE id = 'official_catalog' LIMIT 1")
    suspend fun getCatalogState(): CatalogStateEntity?

    @Query("SELECT COUNT(*) FROM weapons")
    suspend fun getWeaponCount(): Int

    @Upsert
    suspend fun upsertSources(items: List<ContentSourceEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMaps(items: List<GameMapEntity>)

    @Upsert
    suspend fun upsertMaps(items: List<GameMapEntity>)

    @Query(
        "UPDATE game_maps SET availabilityStatus = 'RETIRED' " +
            "WHERE id NOT IN (:keepIds) AND (" +
            "EXISTS (SELECT 1 FROM pois AS p WHERE p.mapId = game_maps.id AND p.dataOrigin != 'OFFICIAL') " +
            "OR EXISTS (SELECT 1 FROM map_zones AS z WHERE z.mapId = game_maps.id AND z.dataOrigin != 'OFFICIAL') " +
            "OR EXISTS (SELECT 1 FROM bunker_intel AS bi INNER JOIN pois AS p ON p.id = bi.poiId WHERE p.mapId = game_maps.id AND bi.dataOrigin != 'OFFICIAL') " +
            "OR EXISTS (SELECT 1 FROM recognition_aliases AS ra WHERE ra.dataOrigin != 'OFFICIAL' AND (" +
            "(ra.targetType = 'MAP' AND ra.targetId = game_maps.id) " +
            "OR (ra.targetType = 'POI' AND ra.targetId IN (SELECT id FROM pois WHERE mapId = game_maps.id)) " +
            "OR (ra.targetType = 'MAP_ZONE' AND ra.targetId IN (SELECT id FROM map_zones WHERE mapId = game_maps.id)) " +
            "OR (ra.targetType = 'BUNKER_INTEL' AND ra.targetId IN (SELECT bi.id FROM bunker_intel AS bi INNER JOIN pois AS p ON p.id = bi.poiId WHERE p.mapId = game_maps.id))" +
            ")))",
    )
    suspend fun markMapsRetiredNotIn(keepIds: List<String>)

    @Query(
        "UPDATE game_maps SET availabilityStatus = 'RETIRED' " +
            "WHERE " +
            "EXISTS (SELECT 1 FROM pois AS p WHERE p.mapId = game_maps.id AND p.dataOrigin != 'OFFICIAL') " +
            "OR EXISTS (SELECT 1 FROM map_zones AS z WHERE z.mapId = game_maps.id AND z.dataOrigin != 'OFFICIAL') " +
            "OR EXISTS (SELECT 1 FROM bunker_intel AS bi INNER JOIN pois AS p ON p.id = bi.poiId WHERE p.mapId = game_maps.id AND bi.dataOrigin != 'OFFICIAL') " +
            "OR EXISTS (SELECT 1 FROM recognition_aliases AS ra WHERE ra.dataOrigin != 'OFFICIAL' AND (" +
            "(ra.targetType = 'MAP' AND ra.targetId = game_maps.id) " +
            "OR (ra.targetType = 'POI' AND ra.targetId IN (SELECT id FROM pois WHERE mapId = game_maps.id)) " +
            "OR (ra.targetType = 'MAP_ZONE' AND ra.targetId IN (SELECT id FROM map_zones WHERE mapId = game_maps.id)) " +
            "OR (ra.targetType = 'BUNKER_INTEL' AND ra.targetId IN (SELECT bi.id FROM bunker_intel AS bi INNER JOIN pois AS p ON p.id = bi.poiId WHERE p.mapId = game_maps.id))" +
            "))",
    )
    suspend fun markAllMapsRetiredWithProtectedData()

    @Query(
        "SELECT id FROM game_maps " +
            "WHERE id NOT IN (:keepIds) AND NOT (" +
            "EXISTS (SELECT 1 FROM pois AS p WHERE p.mapId = game_maps.id AND p.dataOrigin != 'OFFICIAL') " +
            "OR EXISTS (SELECT 1 FROM map_zones AS z WHERE z.mapId = game_maps.id AND z.dataOrigin != 'OFFICIAL') " +
            "OR EXISTS (SELECT 1 FROM bunker_intel AS bi INNER JOIN pois AS p ON p.id = bi.poiId WHERE p.mapId = game_maps.id AND bi.dataOrigin != 'OFFICIAL') " +
            "OR EXISTS (SELECT 1 FROM recognition_aliases AS ra WHERE ra.dataOrigin != 'OFFICIAL' AND (" +
            "(ra.targetType = 'MAP' AND ra.targetId = game_maps.id) " +
            "OR (ra.targetType = 'POI' AND ra.targetId IN (SELECT id FROM pois WHERE mapId = game_maps.id)) " +
            "OR (ra.targetType = 'MAP_ZONE' AND ra.targetId IN (SELECT id FROM map_zones WHERE mapId = game_maps.id)) " +
            "OR (ra.targetType = 'BUNKER_INTEL' AND ra.targetId IN (SELECT bi.id FROM bunker_intel AS bi INNER JOIN pois AS p ON p.id = bi.poiId WHERE p.mapId = game_maps.id))" +
            ")))",
    )
    suspend fun getDeletableMapIdsNotIn(keepIds: List<String>): List<String>

    @Query(
        "SELECT id FROM game_maps " +
            "WHERE NOT (" +
            "EXISTS (SELECT 1 FROM pois AS p WHERE p.mapId = game_maps.id AND p.dataOrigin != 'OFFICIAL') " +
            "OR EXISTS (SELECT 1 FROM map_zones AS z WHERE z.mapId = game_maps.id AND z.dataOrigin != 'OFFICIAL') " +
            "OR EXISTS (SELECT 1 FROM bunker_intel AS bi INNER JOIN pois AS p ON p.id = bi.poiId WHERE p.mapId = game_maps.id AND bi.dataOrigin != 'OFFICIAL') " +
            "OR EXISTS (SELECT 1 FROM recognition_aliases AS ra WHERE ra.dataOrigin != 'OFFICIAL' AND (" +
            "(ra.targetType = 'MAP' AND ra.targetId = game_maps.id) " +
            "OR (ra.targetType = 'POI' AND ra.targetId IN (SELECT id FROM pois WHERE mapId = game_maps.id)) " +
            "OR (ra.targetType = 'MAP_ZONE' AND ra.targetId IN (SELECT id FROM map_zones WHERE mapId = game_maps.id)) " +
            "OR (ra.targetType = 'BUNKER_INTEL' AND ra.targetId IN (SELECT bi.id FROM bunker_intel AS bi INNER JOIN pois AS p ON p.id = bi.poiId WHERE p.mapId = game_maps.id))" +
            ")))",
    )
    suspend fun getAllDeletableMapIds(): List<String>

    @Query(
        "DELETE FROM game_maps " +
            "WHERE id IN (:mapIds) AND NOT (" +
            "EXISTS (SELECT 1 FROM pois AS p WHERE p.mapId = game_maps.id AND p.dataOrigin != 'OFFICIAL') " +
            "OR EXISTS (SELECT 1 FROM map_zones AS z WHERE z.mapId = game_maps.id AND z.dataOrigin != 'OFFICIAL') " +
            "OR EXISTS (SELECT 1 FROM bunker_intel AS bi INNER JOIN pois AS p ON p.id = bi.poiId WHERE p.mapId = game_maps.id AND bi.dataOrigin != 'OFFICIAL') " +
            "OR EXISTS (SELECT 1 FROM recognition_aliases AS ra WHERE ra.dataOrigin != 'OFFICIAL' AND (" +
            "(ra.targetType = 'MAP' AND ra.targetId = game_maps.id) " +
            "OR (ra.targetType = 'POI' AND ra.targetId IN (SELECT id FROM pois WHERE mapId = game_maps.id)) " +
            "OR (ra.targetType = 'MAP_ZONE' AND ra.targetId IN (SELECT id FROM map_zones WHERE mapId = game_maps.id)) " +
            "OR (ra.targetType = 'BUNKER_INTEL' AND ra.targetId IN (SELECT bi.id FROM bunker_intel AS bi INNER JOIN pois AS p ON p.id = bi.poiId WHERE p.mapId = game_maps.id))" +
            ")))",
    )
    suspend fun deleteUnprotectedMapsByIds(mapIds: List<String>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertApexAttachments(items: List<ApexAttachmentEntity>)

    @Upsert
    suspend fun upsertWeapons(items: List<WeaponEntity>)

    @Upsert
    suspend fun upsertWeaponAttachments(items: List<WeaponAttachmentEntity>)

    @Upsert
    suspend fun upsertAttachmentCompatibility(items: List<WeaponAttachmentCompatibilityEntity>)

    @Upsert
    suspend fun upsertBuilds(items: List<WeaponBuildEntity>)

    @Upsert
    suspend fun upsertBuildAttachments(items: List<WeaponBuildAttachmentEntity>)

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertBuildAttachments(items: List<WeaponBuildAttachmentEntity>)

    @Upsert
    suspend fun upsertMeasurement(item: MetaScoreMeasurementEntity)

    @Upsert
    suspend fun upsertPatchChanges(items: List<PatchChangeEntryEntity>)

    @Upsert
    suspend fun upsertRankings(items: List<MetaRankingEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun setCatalogState(state: CatalogStateEntity)

    @Query("DELETE FROM game_maps")
    suspend fun clearMaps()

    @Query("DELETE FROM apex_attachments")
    suspend fun clearApexAttachments()

    @Query("DELETE FROM meta_rankings")
    suspend fun clearRankings()

    @Query("DELETE FROM patch_changes")
    suspend fun deleteAllPatchChanges()

    @Query("DELETE FROM weapon_builds WHERE evidenceType != 'USER_CUSTOM'")
    suspend fun deleteNonCustomBuilds()

    @Query(
        "DELETE FROM meta_score_measurements WHERE COALESCE(sourceId, '') != 'user-firing-range' " +
            "AND buildId NOT IN (SELECT id FROM weapon_builds WHERE evidenceType = 'USER_CUSTOM')",
    )
    suspend fun deleteCatalogMeasurements()

    @Query(
        "DELETE FROM weapon_attachment_compatibility " +
            "WHERE attachmentId NOT IN (SELECT id FROM weapon_attachments WHERE availabilityStatus = 'USER_CUSTOM')",
    )
    suspend fun deleteNonCustomCompatibility()

    @Query(
        "DELETE FROM weapon_attachments WHERE availabilityStatus != 'USER_CUSTOM' " +
            "AND id NOT IN (SELECT DISTINCT attachmentId FROM weapon_build_attachments)",
    )
    suspend fun deleteUnusedCatalogAttachments()

    @Query("UPDATE weapon_builds SET status = 'REVOKED' WHERE id = :buildId AND evidenceType != 'USER_CUSTOM'")
    suspend fun revokeBuildById(buildId: String)

    @Query("DELETE FROM meta_rankings WHERE primaryBuildId = :buildId")
    suspend fun deleteRankingsForBuild(buildId: String)

    @Query("DELETE FROM meta_score_measurements WHERE buildId = :buildId")
    suspend fun deleteMeasurementsForBuild(buildId: String)

    @Query("DELETE FROM weapon_builds WHERE id = :buildId AND evidenceType = 'USER_CUSTOM'")
    suspend fun deleteCustomBuild(buildId: String)

    @Query("SELECT * FROM game_maps WHERE availabilityStatus = 'ACTIVE' ORDER BY modeId, name")
    fun observeMaps(): Flow<List<GameMapEntity>>

    @Query("SELECT * FROM game_maps ORDER BY modeId, name")
    fun observeAllMapsIncludingRetired(): Flow<List<GameMapEntity>>

    @Query("SELECT * FROM game_maps WHERE id = :mapId LIMIT 1")
    suspend fun getMapById(mapId: String): GameMapEntity?

    @Query("SELECT * FROM game_maps")
    suspend fun getAllMaps(): List<GameMapEntity>

    @Query("SELECT * FROM weapons WHERE id = :weaponId LIMIT 1")
    suspend fun getWeaponById(weaponId: String): WeaponEntity?

    @Query("SELECT * FROM apex_attachments ORDER BY name")
    fun observeApexAttachments(): Flow<List<ApexAttachmentEntity>>

    @Query("SELECT * FROM content_sources ORDER BY publisher, checkedAt DESC")
    fun observeSources(): Flow<List<ContentSourceEntity>>

    @Query("SELECT * FROM weapons ORDER BY weaponClass, name")
    fun observeWeapons(): Flow<List<WeaponEntity>>

    @Query("SELECT * FROM weapon_attachments ORDER BY slotId, name")
    fun observeWeaponAttachments(): Flow<List<WeaponAttachmentEntity>>

    @Query("SELECT * FROM weapon_builds WHERE modeId = :modeId AND patchId = :patchId AND status IN ('APPROVED', 'STALE') ORDER BY roleId, label")
    fun observeBuilds(modeId: String, patchId: String): Flow<List<WeaponBuildEntity>>

    @Query("SELECT * FROM weapon_builds WHERE status IN ('APPROVED', 'STALE') ORDER BY roleId, label")
    fun observeAllActiveBuilds(): Flow<List<WeaponBuildEntity>>

    @Query("SELECT * FROM weapon_builds WHERE id = :buildId LIMIT 1")
    suspend fun getBuild(buildId: String): WeaponBuildEntity?

    @Query("SELECT * FROM weapon_build_attachments WHERE buildId = :buildId ORDER BY slotOrder, slotId")
    fun observeAttachmentsForBuild(buildId: String): Flow<List<WeaponBuildAttachmentEntity>>

    @Query("SELECT * FROM weapon_attachment_compatibility WHERE weaponId = :weaponId ORDER BY attachmentId")
    fun observeCompatibility(weaponId: String): Flow<List<WeaponAttachmentCompatibilityEntity>>

    @Query("SELECT * FROM weapon_attachment_compatibility ORDER BY weaponId, attachmentId")
    fun observeAllCompatibility(): Flow<List<WeaponAttachmentCompatibilityEntity>>

    @Query("SELECT slotId FROM weapon_attachments WHERE id = :attachmentId LIMIT 1")
    suspend fun getAttachmentSlot(attachmentId: String): String?

    @Query("SELECT * FROM weapon_attachments WHERE id = :attachmentId LIMIT 1")
    suspend fun getWeaponAttachmentById(attachmentId: String): WeaponAttachmentEntity?

    @Query("SELECT * FROM weapon_attachments WHERE name = :name COLLATE NOCASE LIMIT 1")
    suspend fun getWeaponAttachmentByName(name: String): WeaponAttachmentEntity?

    @Query(
        "SELECT * FROM weapon_attachments " +
            "WHERE name = :name COLLATE NOCASE AND slotId = :slotId LIMIT 1",
    )
    suspend fun getWeaponAttachmentByNameAndSlot(
        name: String,
        slotId: String,
    ): WeaponAttachmentEntity?

    @Query("SELECT EXISTS(SELECT 1 FROM weapon_attachment_compatibility WHERE weaponId = :weaponId AND attachmentId = :attachmentId)")
    suspend fun isAttachmentCompatible(weaponId: String, attachmentId: String): Boolean

    @Query("DELETE FROM weapon_build_attachments WHERE buildId = :buildId")
    suspend fun clearBuildAttachments(buildId: String)

    @Query("SELECT measurements.* FROM meta_score_measurements AS measurements INNER JOIN weapon_builds AS builds ON builds.id = measurements.buildId WHERE measurements.buildId = :buildId AND measurements.scenarioId = :scenarioId AND builds.status IN ('APPROVED', 'STALE') LIMIT 1")
    suspend fun getMeasurements(buildId: String, scenarioId: String): MetaScoreMeasurementEntity?

    @Query(
        "SELECT attachments.* FROM weapon_build_attachments AS attachments " +
            "INNER JOIN weapon_builds AS builds ON builds.id = attachments.buildId " +
            "WHERE builds.modeId = :modeId AND builds.patchId = :patchId AND builds.status IN ('APPROVED', 'STALE') " +
            "ORDER BY attachments.buildId, attachments.slotOrder, attachments.slotId",
    )
    fun observeBuildAttachmentsForMode(modeId: String, patchId: String): Flow<List<WeaponBuildAttachmentEntity>>

    @Query(
        "SELECT measurements.* FROM meta_score_measurements AS measurements " +
            "INNER JOIN weapon_builds AS builds ON builds.id = measurements.buildId " +
            "WHERE builds.modeId = :modeId AND builds.patchId = :patchId AND builds.status IN ('APPROVED', 'STALE')",
    )
    fun observeMeasurementsForMode(modeId: String, patchId: String): Flow<List<MetaScoreMeasurementEntity>>

    @Query("SELECT * FROM patch_changes WHERE status IN ('APPROVED', 'STALE') ORDER BY publishedAt DESC, id")
    fun observePatchChanges(): Flow<List<PatchChangeEntryEntity>>

    @Query("SELECT * FROM patch_changes WHERE weaponId = :weaponId AND status IN ('APPROVED', 'STALE') ORDER BY publishedAt DESC, id")
    fun observePatchChangesForWeapon(weaponId: String): Flow<List<PatchChangeEntryEntity>>

    @Query("SELECT * FROM meta_rankings WHERE modeId = :modeId AND patchId = :patchId AND status IN ('APPROVED', 'STALE') ORDER BY roleId, rank")
    fun observeRankings(modeId: String, patchId: String): Flow<List<MetaRankingEntity>>
}

@Database(
    entities = [
        ContentSourceEntity::class,
        CatalogStateEntity::class,
        GameMapEntity::class,
        ApexAttachmentEntity::class,
        MetaScoreMeasurementEntity::class,
        WeaponEntity::class,
        WeaponAttachmentEntity::class,
        WeaponAttachmentCompatibilityEntity::class,
        WeaponBuildEntity::class,
        WeaponBuildAttachmentEntity::class,
        PatchChangeEntryEntity::class,
        MetaRankingEntity::class,
        PoiEntity::class,
        BunkerIntelEntity::class,
        RecognitionAliasEntity::class,
        MapZoneEntity::class,
    ],
    autoMigrations = [
        AutoMigration(from = 1, to = 2),
        AutoMigration(from = 2, to = 3),
        AutoMigration(from = 3, to = 4),
        AutoMigration(from = 4, to = 5),
        AutoMigration(from = 5, to = 6),
        AutoMigration(from = 6, to = 7),
        AutoMigration(from = 7, to = 8),
    ],
    version = 8,
    exportSchema = true,
)
abstract class ZonePulseDatabase : RoomDatabase() {
    abstract fun catalogDao(): GameCatalogDao
    abstract fun knowledgeDao(): KnowledgeDao
}
