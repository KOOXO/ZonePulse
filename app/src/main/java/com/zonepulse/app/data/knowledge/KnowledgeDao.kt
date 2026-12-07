package com.zonepulse.app.data.knowledge

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Upsert
import com.zonepulse.app.data.BunkerIntelEntity
import com.zonepulse.app.data.MapZoneEntity
import com.zonepulse.app.data.PoiEntity
import com.zonepulse.app.data.RecognitionAliasEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface KnowledgeDao {
    @Upsert
    suspend fun upsertPois(items: List<PoiEntity>)

    @Upsert
    suspend fun upsertPoi(item: PoiEntity)

    @Query(
        "SELECT id FROM pois WHERE dataOrigin IN ('USER_OBSERVATION', 'AI_UNVERIFIED')",
    )
    suspend fun getLocalObservationPoiIds(): List<String>

    @Query(
        "SELECT id FROM pois WHERE dataOrigin = 'COMMUNITY_CURATED'",
    )
    suspend fun getCommunityCuratedPoiIds(): List<String>

    @Query(
        "UPDATE pois SET verificationStatus = 'STALE' " +
            "WHERE dataOrigin = 'OFFICIAL' AND (" +
            "id IN (SELECT DISTINCT poiId FROM bunker_intel WHERE dataOrigin != 'OFFICIAL') " +
            "OR id IN (SELECT DISTINCT targetId FROM recognition_aliases WHERE targetType = 'POI' AND dataOrigin != 'OFFICIAL') " +
            "OR id IN (SELECT DISTINCT bi.poiId FROM bunker_intel AS bi INNER JOIN recognition_aliases AS ra ON ra.targetType = 'BUNKER_INTEL' AND ra.targetId = bi.id WHERE ra.dataOrigin != 'OFFICIAL')" +
            ")",
    )
    suspend fun markAllProtectedOfficialPoisStale()

    @Query(
        "UPDATE pois SET verificationStatus = 'STALE' " +
            "WHERE dataOrigin = 'OFFICIAL' AND id NOT IN (:keepIds) AND (" +
            "id IN (SELECT DISTINCT poiId FROM bunker_intel WHERE dataOrigin != 'OFFICIAL') " +
            "OR id IN (SELECT DISTINCT targetId FROM recognition_aliases WHERE targetType = 'POI' AND dataOrigin != 'OFFICIAL') " +
            "OR id IN (SELECT DISTINCT bi.poiId FROM bunker_intel AS bi INNER JOIN recognition_aliases AS ra ON ra.targetType = 'BUNKER_INTEL' AND ra.targetId = bi.id WHERE ra.dataOrigin != 'OFFICIAL')" +
            ")",
    )
    suspend fun markProtectedOfficialPoisStaleNotIn(keepIds: List<String>)

    @Query(
        "DELETE FROM pois " +
            "WHERE dataOrigin = 'OFFICIAL' AND id NOT IN (" +
            "SELECT DISTINCT poiId FROM bunker_intel WHERE dataOrigin != 'OFFICIAL' " +
            "UNION SELECT DISTINCT targetId FROM recognition_aliases WHERE targetType = 'POI' AND dataOrigin != 'OFFICIAL' " +
            "UNION SELECT DISTINCT bi.poiId FROM bunker_intel AS bi INNER JOIN recognition_aliases AS ra ON ra.targetType = 'BUNKER_INTEL' AND ra.targetId = bi.id WHERE ra.dataOrigin != 'OFFICIAL'" +
            ")",
    )
    suspend fun deleteAllUnreferencedOfficialPois()

    @Query(
        "DELETE FROM pois " +
            "WHERE dataOrigin = 'OFFICIAL' AND id NOT IN (:keepIds) AND id NOT IN (" +
            "SELECT DISTINCT poiId FROM bunker_intel WHERE dataOrigin != 'OFFICIAL' " +
            "UNION SELECT DISTINCT targetId FROM recognition_aliases WHERE targetType = 'POI' AND dataOrigin != 'OFFICIAL' " +
            "UNION SELECT DISTINCT bi.poiId FROM bunker_intel AS bi INNER JOIN recognition_aliases AS ra ON ra.targetType = 'BUNKER_INTEL' AND ra.targetId = bi.id WHERE ra.dataOrigin != 'OFFICIAL'" +
            ")",
    )
    suspend fun deleteUnreferencedOfficialPoisNotIn(keepIds: List<String>)

    @Query("SELECT EXISTS(SELECT 1 FROM pois WHERE id = :poiId)")
    suspend fun poiExists(poiId: String): Boolean

    @Query("SELECT * FROM pois WHERE id = :poiId LIMIT 1")
    suspend fun getPoiById(poiId: String): PoiEntity?

    @Query(
        "SELECT * FROM pois " +
            "WHERE mapId = :mapId AND modeId = :modeId AND verificationStatus != 'REVOKED' " +
            "ORDER BY CASE dataOrigin WHEN 'OFFICIAL' THEN 0 WHEN 'COMMUNITY_CURATED' THEN 1 ELSE 2 END, category, name",
    )
    fun observePoisForMapAndMode(mapId: String, modeId: String): Flow<List<PoiEntity>>

    @Query(
        "SELECT * FROM pois " +
            "WHERE mapId = :mapId AND modeId = :modeId AND layerId = :layerId AND verificationStatus != 'REVOKED' " +
            "ORDER BY CASE dataOrigin WHEN 'OFFICIAL' THEN 0 WHEN 'COMMUNITY_CURATED' THEN 1 ELSE 2 END, category, name",
    )
    fun observePoisForMapModeAndLayer(mapId: String, modeId: String, layerId: String): Flow<List<PoiEntity>>

    @Query(
        "SELECT * FROM pois " +
            "WHERE mapId = :mapId AND modeId = :modeId " +
            "AND dataOrigin = 'OFFICIAL' AND verificationStatus IN ('VERIFIED', 'STALE') " +
            "ORDER BY category, name",
    )
    fun observeOfficialPoisForMapAndMode(mapId: String, modeId: String): Flow<List<PoiEntity>>

    @Query(
        "SELECT * FROM pois " +
            "WHERE mapId = :mapId AND modeId = :modeId AND layerId = :layerId " +
            "AND dataOrigin = 'OFFICIAL' AND verificationStatus IN ('VERIFIED', 'STALE') " +
            "ORDER BY category, name",
    )
    fun observeOfficialPoisForMapModeAndLayer(mapId: String, modeId: String, layerId: String): Flow<List<PoiEntity>>

    @Query(
        "SELECT * FROM pois WHERE verificationStatus != 'REVOKED' " +
            "AND (name LIKE '%' || :query || '%' OR sector LIKE '%' || :query || '%' OR category LIKE '%' || :query || '%' OR subCategory LIKE '%' || :query || '%') " +
            "ORDER BY CASE dataOrigin WHEN 'OFFICIAL' THEN 0 WHEN 'COMMUNITY_CURATED' THEN 1 ELSE 2 END, name",
    )
    suspend fun searchPoisByText(query: String): List<PoiEntity>

    // --- Map Zones ---

    @Upsert
    suspend fun upsertMapZones(items: List<MapZoneEntity>)

    @Upsert
    suspend fun upsertMapZone(item: MapZoneEntity)

    @Query("SELECT id FROM map_zones WHERE dataOrigin IN ('USER_OBSERVATION', 'AI_UNVERIFIED')")
    suspend fun getLocalObservationMapZoneIds(): List<String>

    @Query("SELECT id FROM map_zones WHERE dataOrigin = 'COMMUNITY_CURATED'")
    suspend fun getCommunityCuratedMapZoneIds(): List<String>

    @Query(
        "UPDATE map_zones SET verificationStatus = 'STALE' " +
            "WHERE dataOrigin = 'OFFICIAL' AND " +
            "id IN (SELECT DISTINCT targetId FROM recognition_aliases WHERE targetType = 'MAP_ZONE' AND dataOrigin != 'OFFICIAL')",
    )
    suspend fun markAllProtectedOfficialMapZonesStale()

    @Query(
        "UPDATE map_zones SET verificationStatus = 'STALE' " +
            "WHERE dataOrigin = 'OFFICIAL' AND id NOT IN (:keepIds) AND " +
            "id IN (SELECT DISTINCT targetId FROM recognition_aliases WHERE targetType = 'MAP_ZONE' AND dataOrigin != 'OFFICIAL')",
    )
    suspend fun markProtectedOfficialMapZonesStaleNotIn(keepIds: List<String>)

    @Query(
        "DELETE FROM map_zones " +
            "WHERE dataOrigin = 'OFFICIAL' AND id NOT IN (" +
            "SELECT DISTINCT targetId FROM recognition_aliases WHERE targetType = 'MAP_ZONE' AND dataOrigin != 'OFFICIAL'" +
            ")",
    )
    suspend fun deleteAllUnreferencedOfficialMapZones()

    @Query(
        "DELETE FROM map_zones " +
            "WHERE dataOrigin = 'OFFICIAL' AND id NOT IN (:keepIds) AND id NOT IN (" +
            "SELECT DISTINCT targetId FROM recognition_aliases WHERE targetType = 'MAP_ZONE' AND dataOrigin != 'OFFICIAL'" +
            ")",
    )
    suspend fun deleteUnreferencedOfficialMapZonesNotIn(keepIds: List<String>)

    @Query("SELECT * FROM map_zones WHERE id = :zoneId LIMIT 1")
    suspend fun getMapZoneById(zoneId: String): MapZoneEntity?

    @Query(
        "SELECT * FROM map_zones " +
            "WHERE mapId = :mapId AND modeId = :modeId AND verificationStatus != 'REVOKED' " +
            "ORDER BY CASE dataOrigin WHEN 'OFFICIAL' THEN 0 WHEN 'COMMUNITY_CURATED' THEN 1 ELSE 2 END, zoneType, name",
    )
    fun observeMapZonesForMapAndMode(mapId: String, modeId: String): Flow<List<MapZoneEntity>>

    @Query(
        "SELECT * FROM map_zones " +
            "WHERE mapId = :mapId AND modeId = :modeId AND layerId = :layerId AND verificationStatus != 'REVOKED' " +
            "ORDER BY CASE dataOrigin WHEN 'OFFICIAL' THEN 0 WHEN 'COMMUNITY_CURATED' THEN 1 ELSE 2 END, zoneType, name",
    )
    fun observeMapZonesForMapModeAndLayer(mapId: String, modeId: String, layerId: String): Flow<List<MapZoneEntity>>

    @Query(
        "SELECT * FROM map_zones " +
            "WHERE mapId = :mapId AND modeId = :modeId " +
            "AND dataOrigin = 'OFFICIAL' AND verificationStatus IN ('VERIFIED', 'STALE') " +
            "ORDER BY zoneType, name",
    )
    fun observeOfficialMapZonesForMapAndMode(mapId: String, modeId: String): Flow<List<MapZoneEntity>>

    @Query(
        "SELECT * FROM map_zones " +
            "WHERE mapId = :mapId AND modeId = :modeId AND layerId = :layerId " +
            "AND dataOrigin = 'OFFICIAL' AND verificationStatus IN ('VERIFIED', 'STALE') " +
            "ORDER BY zoneType, name",
    )
    fun observeOfficialMapZonesForMapModeAndLayer(mapId: String, modeId: String, layerId: String): Flow<List<MapZoneEntity>>

    @Query(
        "SELECT * FROM map_zones WHERE verificationStatus != 'REVOKED' " +
            "AND (name LIKE '%' || :query || '%' OR zoneType LIKE '%' || :query || '%' OR notes LIKE '%' || :query || '%') " +
            "ORDER BY CASE dataOrigin WHEN 'OFFICIAL' THEN 0 WHEN 'COMMUNITY_CURATED' THEN 1 ELSE 2 END, name",
    )
    suspend fun searchMapZonesByText(query: String): List<MapZoneEntity>

    // --- Bunker Intel ---

    @Upsert
    suspend fun upsertBunkerIntel(items: List<BunkerIntelEntity>)

    @Upsert
    suspend fun upsertSingleBunkerIntel(item: BunkerIntelEntity)

    @Query("SELECT id FROM bunker_intel WHERE dataOrigin IN ('USER_OBSERVATION', 'AI_UNVERIFIED')")
    suspend fun getLocalObservationBunkerIntelIds(): List<String>

    @Query("SELECT id FROM bunker_intel WHERE dataOrigin = 'COMMUNITY_CURATED'")
    suspend fun getCommunityCuratedBunkerIntelIds(): List<String>

    @Query(
        "UPDATE bunker_intel SET verificationStatus = 'STALE' " +
            "WHERE dataOrigin = 'OFFICIAL' AND " +
            "id IN (SELECT DISTINCT targetId FROM recognition_aliases WHERE targetType = 'BUNKER_INTEL' AND dataOrigin != 'OFFICIAL')",
    )
    suspend fun markAllProtectedOfficialBunkerIntelStale()

    @Query(
        "UPDATE bunker_intel SET verificationStatus = 'STALE' " +
            "WHERE dataOrigin = 'OFFICIAL' AND id NOT IN (:keepIds) AND " +
            "id IN (SELECT DISTINCT targetId FROM recognition_aliases WHERE targetType = 'BUNKER_INTEL' AND dataOrigin != 'OFFICIAL')",
    )
    suspend fun markProtectedOfficialBunkerIntelStaleNotIn(keepIds: List<String>)

    @Query(
        "DELETE FROM bunker_intel " +
            "WHERE dataOrigin = 'OFFICIAL' AND id NOT IN (" +
            "SELECT DISTINCT targetId FROM recognition_aliases WHERE targetType = 'BUNKER_INTEL' AND dataOrigin != 'OFFICIAL'" +
            ")",
    )
    suspend fun deleteAllUnreferencedOfficialBunkerIntel()

    @Query(
        "DELETE FROM bunker_intel " +
            "WHERE dataOrigin = 'OFFICIAL' AND id NOT IN (:keepIds) AND id NOT IN (" +
            "SELECT DISTINCT targetId FROM recognition_aliases WHERE targetType = 'BUNKER_INTEL' AND dataOrigin != 'OFFICIAL'" +
            ")",
    )
    suspend fun deleteUnreferencedOfficialBunkerIntelNotIn(keepIds: List<String>)

    @Query("SELECT * FROM bunker_intel WHERE id = :intelId LIMIT 1")
    suspend fun getBunkerIntelById(intelId: String): BunkerIntelEntity?

    @Query(
        "SELECT * FROM bunker_intel " +
            "WHERE poiId = :poiId AND verificationStatus != 'REVOKED' " +
            "ORDER BY CASE dataOrigin WHEN 'OFFICIAL' THEN 0 WHEN 'COMMUNITY_CURATED' THEN 1 WHEN 'USER_OBSERVATION' THEN 2 ELSE 3 END, verifiedAt DESC, id",
    )
    fun observeBunkerIntelForPoi(poiId: String): Flow<List<BunkerIntelEntity>>

    @Query(
        "SELECT bi.* FROM bunker_intel AS bi " +
            "INNER JOIN pois AS p ON p.id = bi.poiId " +
            "WHERE p.mapId = :mapId AND p.modeId = :modeId " +
            "AND p.verificationStatus != 'REVOKED' AND bi.verificationStatus != 'REVOKED' " +
            "ORDER BY p.name, CASE bi.dataOrigin WHEN 'OFFICIAL' THEN 0 WHEN 'COMMUNITY_CURATED' THEN 1 WHEN 'USER_OBSERVATION' THEN 2 ELSE 3 END, bi.id",
    )
    fun observeBunkerIntelForMapAndMode(mapId: String, modeId: String): Flow<List<BunkerIntelEntity>>

    @Query(
        "SELECT * FROM bunker_intel WHERE verificationStatus != 'REVOKED' " +
            "AND (accessCode LIKE '%' || :query || '%' OR instructions LIKE '%' || :query || '%' OR accessType LIKE '%' || :query || '%') " +
            "ORDER BY CASE dataOrigin WHEN 'OFFICIAL' THEN 0 WHEN 'COMMUNITY_CURATED' THEN 1 ELSE 2 END, id",
    )
    suspend fun searchBunkerIntelByText(query: String): List<BunkerIntelEntity>

    // --- Recognition Aliases ---

    @Upsert
    suspend fun upsertAliases(items: List<RecognitionAliasEntity>)

    @Query("SELECT id FROM recognition_aliases WHERE dataOrigin IN ('USER_OBSERVATION', 'AI_UNVERIFIED')")
    suspend fun getLocalObservationAliasIds(): List<String>

    @Query("SELECT id FROM recognition_aliases WHERE dataOrigin = 'COMMUNITY_CURATED'")
    suspend fun getCommunityCuratedAliasIds(): List<String>

    @Query("DELETE FROM recognition_aliases WHERE dataOrigin = 'OFFICIAL'")
    suspend fun deleteAllOfficialAliases()

    @Query("DELETE FROM recognition_aliases WHERE dataOrigin = 'OFFICIAL' AND id NOT IN (:keepIds)")
    suspend fun deleteOfficialAliasesNotIn(keepIds: List<String>)

    @Query(
        "DELETE FROM recognition_aliases WHERE dataOrigin = 'OFFICIAL' AND (" +
            "(targetType = 'MAP' AND targetId IN (:mapIds)) " +
            "OR (targetType = 'POI' AND targetId IN (SELECT id FROM pois WHERE mapId IN (:mapIds))) " +
            "OR (targetType = 'MAP_ZONE' AND targetId IN (SELECT id FROM map_zones WHERE mapId IN (:mapIds))) " +
            "OR (targetType = 'BUNKER_INTEL' AND targetId IN (SELECT bi.id FROM bunker_intel AS bi INNER JOIN pois AS p ON p.id = bi.poiId WHERE p.mapId IN (:mapIds)))" +
            ")",
    )
    suspend fun deleteOfficialAliasesForMaps(mapIds: List<String>)

    @Query(
        "DELETE FROM recognition_aliases " +
            "WHERE dataOrigin = 'OFFICIAL' AND targetType = 'POI' " +
            "AND targetId NOT IN (SELECT id FROM pois)",
    )
    suspend fun deleteOrphanedOfficialPoiAliases()

    @Query(
        "DELETE FROM recognition_aliases " +
            "WHERE dataOrigin = 'OFFICIAL' AND targetType = 'MAP_ZONE' " +
            "AND targetId NOT IN (SELECT id FROM map_zones)",
    )
    suspend fun deleteOrphanedOfficialMapZoneAliases()

    @Query(
        "DELETE FROM recognition_aliases " +
            "WHERE dataOrigin = 'OFFICIAL' AND targetType = 'BUNKER_INTEL' " +
            "AND targetId NOT IN (SELECT id FROM bunker_intel)",
    )
    suspend fun deleteOrphanedOfficialBunkerIntelAliases()

    @Query("SELECT * FROM recognition_aliases WHERE verificationStatus != 'REVOKED' ORDER BY canonicalTerm")
    fun observeAllAliases(): Flow<List<RecognitionAliasEntity>>

    @Query("SELECT * FROM recognition_aliases WHERE verificationStatus != 'REVOKED' ORDER BY canonicalTerm")
    suspend fun getAllActiveAliases(): List<RecognitionAliasEntity>

    @Query(
        "SELECT * FROM recognition_aliases " +
            "WHERE targetType = :targetType AND targetId = :targetId AND verificationStatus != 'REVOKED'",
    )
    suspend fun getAliasesForTarget(targetType: String, targetId: String): List<RecognitionAliasEntity>

    // --- Hub & Guarded USER_OBSERVATION Deletion ---

    @Query(
        "SELECT * FROM pois WHERE verificationStatus != 'REVOKED' " +
            "ORDER BY CASE dataOrigin WHEN 'OFFICIAL' THEN 0 WHEN 'COMMUNITY_CURATED' THEN 1 ELSE 2 END, mapId, category, name",
    )
    fun observeAllActivePois(): Flow<List<PoiEntity>>

    @Query(
        "SELECT * FROM map_zones WHERE verificationStatus != 'REVOKED' " +
            "ORDER BY CASE dataOrigin WHEN 'OFFICIAL' THEN 0 WHEN 'COMMUNITY_CURATED' THEN 1 ELSE 2 END, mapId, zoneType, name",
    )
    fun observeAllActiveMapZones(): Flow<List<MapZoneEntity>>

    @Query(
        "SELECT * FROM bunker_intel WHERE verificationStatus != 'REVOKED' " +
            "ORDER BY CASE dataOrigin WHEN 'OFFICIAL' THEN 0 WHEN 'COMMUNITY_CURATED' THEN 1 WHEN 'USER_OBSERVATION' THEN 2 ELSE 3 END, verifiedAt DESC, id",
    )
    fun observeAllActiveBunkerIntel(): Flow<List<BunkerIntelEntity>>

    @Query("SELECT COUNT(*) FROM bunker_intel WHERE poiId = :poiId AND dataOrigin != 'USER_OBSERVATION'")
    suspend fun countProtectedBunkerIntelForPoi(poiId: String): Int

    @Query(
        "SELECT COUNT(*) FROM recognition_aliases " +
            "WHERE dataOrigin != 'USER_OBSERVATION' AND (" +
            "(targetType = 'POI' AND targetId = :poiId) " +
            "OR (targetType = 'BUNKER_INTEL' AND targetId IN (SELECT id FROM bunker_intel WHERE poiId = :poiId))" +
            ")",
    )
    suspend fun countProtectedAliasesForPoiAndChildren(poiId: String): Int

    @Query(
        "SELECT COUNT(*) FROM recognition_aliases " +
            "WHERE dataOrigin != 'USER_OBSERVATION' AND targetType = :targetType AND targetId = :targetId",
    )
    suspend fun countProtectedAliasesForTarget(targetType: String, targetId: String): Int

    @Query(
        "DELETE FROM recognition_aliases " +
            "WHERE dataOrigin = 'USER_OBSERVATION' AND (" +
            "(targetType = 'POI' AND targetId = :poiId) " +
            "OR (targetType = 'BUNKER_INTEL' AND targetId IN (SELECT id FROM bunker_intel WHERE poiId = :poiId))" +
            ")",
    )
    suspend fun deleteUserAliasesForPoiAndChildren(poiId: String): Int

    @Query(
        "DELETE FROM recognition_aliases " +
            "WHERE dataOrigin = 'USER_OBSERVATION' AND targetType = :targetType AND targetId = :targetId",
    )
    suspend fun deleteUserAliasesForTarget(targetType: String, targetId: String): Int

    @Query("DELETE FROM bunker_intel WHERE poiId = :poiId AND dataOrigin = 'USER_OBSERVATION'")
    suspend fun deleteUserBunkerIntelForPoi(poiId: String): Int

    @Query("DELETE FROM bunker_intel WHERE id = :intelId AND dataOrigin = 'USER_OBSERVATION'")
    suspend fun deleteUserBunkerIntelById(intelId: String): Int

    @Query(
        "DELETE FROM pois WHERE id = :poiId AND dataOrigin = 'USER_OBSERVATION' " +
            "AND NOT EXISTS (SELECT 1 FROM bunker_intel WHERE poiId = :poiId AND dataOrigin != 'USER_OBSERVATION')",
    )
    suspend fun deleteUserPoiByIdIfSafe(poiId: String): Int

    @Query("DELETE FROM map_zones WHERE id = :zoneId AND dataOrigin = 'USER_OBSERVATION'")
    suspend fun deleteUserMapZoneById(zoneId: String): Int

    @Transaction
    suspend fun safeDeleteUserPoiObservation(poiId: String): ObservationDeleteResult {
        val cleanId = poiId.trim()
        val existing = getPoiById(cleanId) ?: return ObservationDeleteResult.NOT_FOUND
        if (existing.dataOrigin != KnowledgeDataOrigin.USER_OBSERVATION.name) {
            return ObservationDeleteResult.FORBIDDEN_ORIGIN
        }
        if (countProtectedBunkerIntelForPoi(cleanId) > 0) {
            return ObservationDeleteResult.BLOCKED_BY_PROTECTED_DEPENDENCY
        }
        if (countProtectedAliasesForPoiAndChildren(cleanId) > 0) {
            return ObservationDeleteResult.BLOCKED_BY_PROTECTED_DEPENDENCY
        }
        deleteUserAliasesForPoiAndChildren(cleanId)
        deleteUserBunkerIntelForPoi(cleanId)
        val deletedRows = deleteUserPoiByIdIfSafe(cleanId)
        return if (deletedRows == 1) {
            ObservationDeleteResult.DELETED
        } else {
            ObservationDeleteResult.BLOCKED_BY_PROTECTED_DEPENDENCY
        }
    }

    @Transaction
    suspend fun safeDeleteUserBunkerObservation(intelId: String): ObservationDeleteResult {
        val cleanId = intelId.trim()
        val existing = getBunkerIntelById(cleanId) ?: return ObservationDeleteResult.NOT_FOUND
        if (existing.dataOrigin != KnowledgeDataOrigin.USER_OBSERVATION.name) {
            return ObservationDeleteResult.FORBIDDEN_ORIGIN
        }
        if (countProtectedAliasesForTarget("BUNKER_INTEL", cleanId) > 0) {
            return ObservationDeleteResult.BLOCKED_BY_PROTECTED_DEPENDENCY
        }
        deleteUserAliasesForTarget("BUNKER_INTEL", cleanId)
        val deletedRows = deleteUserBunkerIntelById(cleanId)
        return if (deletedRows == 1) {
            ObservationDeleteResult.DELETED
        } else {
            ObservationDeleteResult.FORBIDDEN_ORIGIN
        }
    }

    @Transaction
    suspend fun safeDeleteUserMapZoneObservation(zoneId: String): ObservationDeleteResult {
        val cleanId = zoneId.trim()
        val existing = getMapZoneById(cleanId) ?: return ObservationDeleteResult.NOT_FOUND
        if (existing.dataOrigin != KnowledgeDataOrigin.USER_OBSERVATION.name) {
            return ObservationDeleteResult.FORBIDDEN_ORIGIN
        }
        if (countProtectedAliasesForTarget("MAP_ZONE", cleanId) > 0) {
            return ObservationDeleteResult.BLOCKED_BY_PROTECTED_DEPENDENCY
        }
        deleteUserAliasesForTarget("MAP_ZONE", cleanId)
        val deletedRows = deleteUserMapZoneById(cleanId)
        return if (deletedRows == 1) {
            ObservationDeleteResult.DELETED
        } else {
            ObservationDeleteResult.FORBIDDEN_ORIGIN
        }
    }
}

