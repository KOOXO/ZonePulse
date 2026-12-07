package com.zonepulse.app.data.sync

import androidx.room.withTransaction
import com.zonepulse.app.BuildConfig
import com.zonepulse.app.data.BunkerIntelEntity
import com.zonepulse.app.data.CatalogStateEntity
import com.zonepulse.app.data.GameCatalogDao
import com.zonepulse.app.data.GameMapEntity
import com.zonepulse.app.data.MapZoneEntity
import com.zonepulse.app.data.PoiEntity
import com.zonepulse.app.data.RecognitionAliasEntity
import com.zonepulse.app.data.ZonePulseDatabase
import com.zonepulse.app.data.knowledge.GeometryValidator
import com.zonepulse.app.data.knowledge.KnowledgeDao
import com.zonepulse.app.data.map.MapGeometryRepository
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton

interface ClockProvider {
    fun nowEpochMs(): Long
}

@Singleton
class SystemClockProvider @Inject constructor() : ClockProvider {
    override fun nowEpochMs(): Long = System.currentTimeMillis()
}

data class CatalogSyncConfig(
    val manifestUrl: String = BuildConfig.CATALOG_MANIFEST_URL,
    val appVersionCode: Int = BuildConfig.VERSION_CODE,
)

@Singleton
class CatalogSyncRepository @Inject constructor(
    private val database: ZonePulseDatabase,
    private val dao: GameCatalogDao,
    private val knowledgeDao: KnowledgeDao,
    private val parser: CatalogPayloadParser,
    private val verifier: CatalogSignatureVerifier,
    private val transport: CatalogTransport,
    private val stateStore: CatalogSyncStateStore,
    private val clock: ClockProvider,
    private val config: CatalogSyncConfig,
    private val mapGeometryRepository: MapGeometryRepository,
) {
    constructor(
        database: ZonePulseDatabase,
        dao: GameCatalogDao,
        knowledgeDao: KnowledgeDao,
        parser: CatalogPayloadParser,
        verifier: CatalogSignatureVerifier,
        transport: CatalogTransport,
        stateStore: CatalogSyncStateStore,
        clock: ClockProvider,
        config: CatalogSyncConfig,
    ) : this(
        database = database,
        dao = dao,
        knowledgeDao = knowledgeDao,
        parser = parser,
        verifier = verifier,
        transport = transport,
        stateStore = stateStore,
        clock = clock,
        config = config,
        mapGeometryRepository = NoOpSyncMapGeometryRepository,
    )

    constructor(
        database: ZonePulseDatabase,
        dao: GameCatalogDao,
        parser: CatalogPayloadParser,
        verifier: CatalogSignatureVerifier,
        transport: CatalogTransport,
        stateStore: CatalogSyncStateStore,
        clock: ClockProvider,
        config: CatalogSyncConfig,
    ) : this(
        database = database,
        dao = dao,
        knowledgeDao = database.knowledgeDao(),
        parser = parser,
        verifier = verifier,
        transport = transport,
        stateStore = stateStore,
        clock = clock,
        config = config,
        mapGeometryRepository = NoOpSyncMapGeometryRepository,
    )

    private object NoOpSyncMapGeometryRepository : MapGeometryRepository {
        override suspend fun loadGeometry(mapId: String, modeId: String) = null
        override suspend fun getRenderableGeometry(mapId: String, modeId: String) = null
        override suspend fun getAllGeometries() = emptyList<com.zonepulse.app.data.map.MapGeometryPackage>()
    }
    fun observeSyncSnapshot() = stateStore.syncState

    suspend fun importFromCatalogBytes(
        rawBytes: ByteArray,
        markAsSeeded: Boolean = false,
        allowSameVersion: Boolean = false,
    ): CatalogPayload {
        val payload = parser.parseAndValidateCatalog(rawBytes)
        importParsedPayload(payload, markAsSeeded = markAsSeeded, allowSameVersion = allowSameVersion)
        return payload
    }

    suspend fun importParsedPayload(
        payload: CatalogPayload,
        markAsSeeded: Boolean = false,
        allowSameVersion: Boolean = false,
        revokedIdsOverride: List<String> = emptyList(),
    ) {
        parser.validatePayload(payload)
        val mergedRevoked = (payload.revokedBuildIds + revokedIdsOverride).distinct()
        val now = clock.nowEpochMs()

        database.withTransaction {
            val currentVersion = dao.getCatalogVersion() ?: 0
            if (!allowSameVersion && payload.catalogVersion <= currentVersion) {
                return@withTransaction
            }

            dao.upsertSources(payload.sources)
            dao.upsertWeapons(payload.weapons)

            if (payload.maps.isNotEmpty()) {
                val activeMaps = payload.maps.map { it.copy(availabilityStatus = "ACTIVE") }
                dao.upsertMaps(activeMaps)
                val keepMapIds = activeMaps.map(GameMapEntity::id)
                dao.markMapsRetiredNotIn(keepMapIds)
                val deletableMapIds = dao.getDeletableMapIdsNotIn(keepMapIds)
                if (deletableMapIds.isNotEmpty()) {
                    knowledgeDao.deleteOfficialAliasesForMaps(deletableMapIds)
                    dao.deleteUnprotectedMapsByIds(deletableMapIds)
                }
            } else {
                dao.markAllMapsRetiredWithProtectedData()
                val deletableMapIds = dao.getAllDeletableMapIds()
                if (deletableMapIds.isNotEmpty()) {
                    knowledgeDao.deleteOfficialAliasesForMaps(deletableMapIds)
                    dao.deleteUnprotectedMapsByIds(deletableMapIds)
                }
            }

            dao.clearApexAttachments()
            if (payload.apexAttachments.isNotEmpty()) {
                dao.insertApexAttachments(payload.apexAttachments)
            }

            dao.clearRankings()
            dao.deleteAllPatchChanges()
            dao.deleteCatalogMeasurements()
            dao.deleteNonCustomBuilds()
            dao.deleteNonCustomCompatibility()
            dao.deleteUnusedCatalogAttachments()

            if (payload.weaponAttachments.isNotEmpty()) {
                dao.upsertWeaponAttachments(payload.weaponAttachments)
            }
            if (payload.compatibility.isNotEmpty()) {
                dao.upsertAttachmentCompatibility(payload.compatibility)
            }
            if (payload.builds.isNotEmpty()) {
                dao.upsertBuilds(payload.builds.map(CatalogBuildBundle::build))
                val slotEntities = payload.builds.flatMap(CatalogBuildBundle::attachments)
                if (slotEntities.isNotEmpty()) {
                    dao.insertBuildAttachments(slotEntities)
                }
            }
            if (payload.measurements.isNotEmpty()) {
                payload.measurements.forEach { dao.upsertMeasurement(it) }
            }
            if (payload.rankings.isNotEmpty()) {
                dao.upsertRankings(payload.rankings)
            }
            if (payload.patchChanges.isNotEmpty()) {
                dao.upsertPatchChanges(payload.patchChanges)
            }

            // Knowledge Engine sections (003D / 003E):
            // - Only update sections explicitly supplied in the payload.
            // - Never overwrite local USER_OBSERVATION / AI_UNVERIFIED entries on ID collision,
            //   and never let OFFICIAL overwrite COMMUNITY_CURATED entries.
            // - Never delete non-official POIs/Zones/Intel/Aliases; mark removed OFFICIAL parents
            //   STALE if non-official dependents exist instead of triggering CASCADE deletion.
            if (payload.hasPoisSection) {
                payload.pois.forEach { poi ->
                    GeometryValidator.requireValid(
                        GeometryValidator.validatePoiCoordinates(poi.normalizedX, poi.normalizedY),
                    )
                }
                val localObsPoiIds = knowledgeDao.getLocalObservationPoiIds().toSet()
                val communityPoiIds = knowledgeDao.getCommunityCuratedPoiIds().toSet()
                val safePois = payload.pois.filter { poi ->
                    poi.id !in localObsPoiIds &&
                        !(poi.dataOrigin == "OFFICIAL" && poi.id in communityPoiIds)
                }
                if (safePois.isNotEmpty()) {
                    knowledgeDao.upsertPois(safePois)
                }
                val keepOfficialPoiIds = safePois
                    .filter { it.dataOrigin == "OFFICIAL" }
                    .map(PoiEntity::id)
                if (keepOfficialPoiIds.isNotEmpty()) {
                    knowledgeDao.markProtectedOfficialPoisStaleNotIn(keepOfficialPoiIds)
                    knowledgeDao.deleteUnreferencedOfficialPoisNotIn(keepOfficialPoiIds)
                } else {
                    knowledgeDao.markAllProtectedOfficialPoisStale()
                    knowledgeDao.deleteAllUnreferencedOfficialPois()
                }
                knowledgeDao.deleteOrphanedOfficialPoiAliases()
                knowledgeDao.deleteOrphanedOfficialBunkerIntelAliases()
            }

            if (payload.hasMapZonesSection) {
                for (zone in payload.mapZones) {
                    val aspectRatio = resolveAspectRatio(zone.mapId, zone.modeId)
                    GeometryValidator.requireValid(
                        GeometryValidator.validateZoneGeometry(
                            shapeTypeRaw = zone.shapeType,
                            geometryJson = zone.geometryJson,
                            centerX = zone.centerX,
                            centerY = zone.centerY,
                            radius = zone.radius,
                            aspectRatio = aspectRatio,
                        ),
                    )
                }
                val localObsZoneIds = knowledgeDao.getLocalObservationMapZoneIds().toSet()
                val communityZoneIds = knowledgeDao.getCommunityCuratedMapZoneIds().toSet()
                val safeZones = payload.mapZones.filter { zone ->
                    zone.id !in localObsZoneIds &&
                        !(zone.dataOrigin == "OFFICIAL" && zone.id in communityZoneIds)
                }
                if (safeZones.isNotEmpty()) {
                    knowledgeDao.upsertMapZones(safeZones)
                }
                val keepOfficialZoneIds = safeZones
                    .filter { it.dataOrigin == "OFFICIAL" }
                    .map(MapZoneEntity::id)
                if (keepOfficialZoneIds.isNotEmpty()) {
                    knowledgeDao.markProtectedOfficialMapZonesStaleNotIn(keepOfficialZoneIds)
                    knowledgeDao.deleteUnreferencedOfficialMapZonesNotIn(keepOfficialZoneIds)
                } else {
                    knowledgeDao.markAllProtectedOfficialMapZonesStale()
                    knowledgeDao.deleteAllUnreferencedOfficialMapZones()
                }
                knowledgeDao.deleteOrphanedOfficialMapZoneAliases()
            }

            if (payload.hasBunkerIntelSection) {
                payload.bunkerIntel.forEach { intel ->
                    require(knowledgeDao.poiExists(intel.poiId)) {
                        "BunkerIntel ${intel.id} references unknown poiId ${intel.poiId}"
                    }
                }
                val localObsIntelIds = knowledgeDao.getLocalObservationBunkerIntelIds().toSet()
                val communityIntelIds = knowledgeDao.getCommunityCuratedBunkerIntelIds().toSet()
                val safeIntel = payload.bunkerIntel.filter { intel ->
                    intel.id !in localObsIntelIds &&
                        !(intel.dataOrigin == "OFFICIAL" && intel.id in communityIntelIds)
                }
                if (safeIntel.isNotEmpty()) {
                    knowledgeDao.upsertBunkerIntel(safeIntel)
                }
                val keepOfficialIntelIds = safeIntel
                    .filter { it.dataOrigin == "OFFICIAL" }
                    .map(BunkerIntelEntity::id)
                if (keepOfficialIntelIds.isNotEmpty()) {
                    knowledgeDao.markProtectedOfficialBunkerIntelStaleNotIn(keepOfficialIntelIds)
                    knowledgeDao.deleteUnreferencedOfficialBunkerIntelNotIn(keepOfficialIntelIds)
                } else {
                    knowledgeDao.markAllProtectedOfficialBunkerIntelStale()
                    knowledgeDao.deleteAllUnreferencedOfficialBunkerIntel()
                }
                knowledgeDao.deleteOrphanedOfficialBunkerIntelAliases()
            }

            if (payload.hasRecognitionAliasesSection) {
                val localObsAliasIds = knowledgeDao.getLocalObservationAliasIds().toSet()
                val communityAliasIds = knowledgeDao.getCommunityCuratedAliasIds().toSet()
                val safeAliases = payload.recognitionAliases.filter { alias ->
                    alias.id !in localObsAliasIds &&
                        !(alias.dataOrigin == "OFFICIAL" && alias.id in communityAliasIds)
                }
                if (safeAliases.isNotEmpty()) {
                    knowledgeDao.upsertAliases(safeAliases)
                }
                val keepOfficialAliasIds = safeAliases
                    .filter { it.dataOrigin == "OFFICIAL" }
                    .map(RecognitionAliasEntity::id)
                if (keepOfficialAliasIds.isNotEmpty()) {
                    knowledgeDao.deleteOfficialAliasesNotIn(keepOfficialAliasIds)
                } else {
                    knowledgeDao.deleteAllOfficialAliases()
                }
            }

            mergedRevoked.forEach { revokedId ->
                dao.revokeBuildById(revokedId)
                dao.deleteRankingsForBuild(revokedId)
            }

            dao.setCatalogState(
                CatalogStateEntity(
                    version = payload.catalogVersion,
                    patchId = payload.patchId,
                    patchLabel = payload.patchLabel,
                    updatedAt = payload.updatedAt,
                ),
            )
        }

        stateStore.updateSnapshot(
            status = if (markAsSeeded) CatalogSyncStatus.SEEDED else CatalogSyncStatus.UPDATED,
            catalogVersion = payload.catalogVersion,
            attemptEpochMs = now,
            successEpochMs = now,
            errorCode = null,
        )
    }

    suspend fun syncFromRemote(): CatalogSyncOutcome {
        val manifestUrl = config.manifestUrl.trim()
        val currentVersion = dao.getCatalogVersion() ?: 0
        val now = clock.nowEpochMs()

        if (manifestUrl.isEmpty()) {
            stateStore.updateSnapshot(
                status = CatalogSyncStatus.UNCONFIGURED,
                catalogVersion = currentVersion,
                attemptEpochMs = now,
                errorCode = null,
            )
            return CatalogSyncOutcome.Unconfigured
        }

        if (!manifestUrl.startsWith("https://")) {
            stateStore.updateSnapshot(
                status = CatalogSyncStatus.FAILED,
                catalogVersion = currentVersion,
                attemptEpochMs = now,
                errorCode = "INSECURE_URL",
            )
            return CatalogSyncOutcome.SecurityOrSchemaFailure("Manifest URL must use HTTPS")
        }

        val manifestResponse = try {
            transport.fetchManifest(manifestUrl, stateStore.getEtag())
        } catch (io: IOException) {
            stateStore.updateSnapshot(
                status = CatalogSyncStatus.OFFLINE,
                catalogVersion = currentVersion,
                attemptEpochMs = now,
                errorCode = "NETWORK_IO",
            )
            return CatalogSyncOutcome.TransientFailure(io.message ?: "Network error")
        } catch (ex: Exception) {
            stateStore.updateSnapshot(
                status = CatalogSyncStatus.FAILED,
                catalogVersion = currentVersion,
                attemptEpochMs = now,
                errorCode = "FETCH_ERROR",
            )
            return CatalogSyncOutcome.TransientFailure(ex.message ?: "Manifest fetch failed")
        }

        val (manifestJson, nextEtag) = when (manifestResponse) {
            ManifestFetchResponse.NotModified -> {
                stateStore.updateSnapshot(
                    status = CatalogSyncStatus.UP_TO_DATE,
                    catalogVersion = currentVersion,
                    attemptEpochMs = now,
                    successEpochMs = now,
                    errorCode = null,
                )
                return CatalogSyncOutcome.UpToDate(currentVersion)
            }
            is ManifestFetchResponse.HttpError -> {
                stateStore.updateSnapshot(
                    status = CatalogSyncStatus.OFFLINE,
                    catalogVersion = currentVersion,
                    attemptEpochMs = now,
                    errorCode = "HTTP_${manifestResponse.code}",
                )
                return CatalogSyncOutcome.TransientFailure("HTTP ${manifestResponse.code}")
            }
            is ManifestFetchResponse.Success -> manifestResponse.body to manifestResponse.etag
        }

        val manifest = try {
            parser.parseManifest(manifestJson)
        } catch (ex: Exception) {
            stateStore.updateSnapshot(
                status = CatalogSyncStatus.FAILED,
                catalogVersion = currentVersion,
                attemptEpochMs = now,
                errorCode = "MANIFEST_INVALID",
            )
            return CatalogSyncOutcome.SecurityOrSchemaFailure(ex.message ?: "Invalid manifest")
        }

        if (!verifier.verifyManifestSignature(manifest)) {
            stateStore.updateSnapshot(
                status = CatalogSyncStatus.FAILED,
                catalogVersion = currentVersion,
                attemptEpochMs = now,
                errorCode = "BAD_SIGNATURE",
            )
            return CatalogSyncOutcome.SecurityOrSchemaFailure("Manifest signature verification failed")
        }

        if (manifest.minAppVersionCode > config.appVersionCode) {
            stateStore.updateSnapshot(
                status = CatalogSyncStatus.FAILED,
                catalogVersion = currentVersion,
                attemptEpochMs = now,
                errorCode = "APP_UPDATE_REQUIRED",
            )
            return CatalogSyncOutcome.SecurityOrSchemaFailure("Manifest requires newer app versionCode=${manifest.minAppVersionCode}")
        }

        if (manifest.catalogVersion <= currentVersion) {
            stateStore.saveEtag(nextEtag)
            stateStore.updateSnapshot(
                status = CatalogSyncStatus.UP_TO_DATE,
                catalogVersion = currentVersion,
                attemptEpochMs = now,
                successEpochMs = now,
                errorCode = null,
            )
            return CatalogSyncOutcome.UpToDate(currentVersion)
        }

        val catalogBytes = try {
            transport.fetchBytes(manifest.catalogUrl)
        } catch (io: IOException) {
            stateStore.updateSnapshot(
                status = CatalogSyncStatus.OFFLINE,
                catalogVersion = currentVersion,
                attemptEpochMs = now,
                errorCode = "CATALOG_IO",
            )
            return CatalogSyncOutcome.TransientFailure(io.message ?: "Catalog download failed")
        } catch (ex: Exception) {
            stateStore.updateSnapshot(
                status = CatalogSyncStatus.FAILED,
                catalogVersion = currentVersion,
                attemptEpochMs = now,
                errorCode = "CATALOG_FETCH",
            )
            return CatalogSyncOutcome.TransientFailure(ex.message ?: "Catalog download failed")
        }

        if (!verifier.verifyCatalogDigest(catalogBytes, manifest.catalogSha256)) {
            stateStore.updateSnapshot(
                status = CatalogSyncStatus.FAILED,
                catalogVersion = currentVersion,
                attemptEpochMs = now,
                errorCode = "BAD_DIGEST",
            )
            return CatalogSyncOutcome.SecurityOrSchemaFailure("Catalog SHA-256 mismatch")
        }

        val payload = try {
            parser.parseAndValidateCatalog(catalogBytes)
        } catch (ex: Exception) {
            stateStore.updateSnapshot(
                status = CatalogSyncStatus.FAILED,
                catalogVersion = currentVersion,
                attemptEpochMs = now,
                errorCode = "CATALOG_INVALID",
            )
            return CatalogSyncOutcome.SecurityOrSchemaFailure(ex.message ?: "Invalid catalog payload")
        }

        if (payload.catalogVersion != manifest.catalogVersion || payload.patchId != manifest.patchId) {
            stateStore.updateSnapshot(
                status = CatalogSyncStatus.FAILED,
                catalogVersion = currentVersion,
                attemptEpochMs = now,
                errorCode = "MANIFEST_MISMATCH",
            )
            return CatalogSyncOutcome.SecurityOrSchemaFailure("Manifest and catalog metadata do not match")
        }

        importParsedPayload(
            payload = payload,
            markAsSeeded = false,
            allowSameVersion = false,
            revokedIdsOverride = manifest.revokedBuildIds,
        )
        stateStore.saveEtag(nextEtag)
        return CatalogSyncOutcome.Updated(
            catalogVersion = payload.catalogVersion,
            patchId = payload.patchId,
        )
    }

    private suspend fun resolveAspectRatio(mapId: String, modeId: String): Double {
        val aspect = mapGeometryRepository.loadGeometry(mapId, modeId)?.calibration?.aspectRatio
        return if (aspect != null && aspect.isFinite() && aspect > 0.0) aspect else 1.0
    }
}
