package com.zonepulse.app.data.sync

import android.util.Log
import androidx.room.withTransaction
import com.zonepulse.app.data.BunkerIntelEntity
import com.zonepulse.app.data.CatalogStateEntity
import com.zonepulse.app.data.GameCatalogDao
import com.zonepulse.app.data.GameMapEntity
import com.zonepulse.app.data.PoiEntity
import com.zonepulse.app.data.WeaponAttachmentEntity
import com.zonepulse.app.data.WeaponBuildAttachmentEntity
import com.zonepulse.app.data.WeaponBuildEntity
import com.zonepulse.app.data.WeaponEntity
import com.zonepulse.app.data.ZonePulseDatabase
import com.zonepulse.app.data.account.OperatorAccountRepository
import com.zonepulse.app.data.account.PublicCatalogTable
import com.zonepulse.app.data.knowledge.KnowledgeDao
import kotlinx.coroutines.CancellationException
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import javax.inject.Inject
import javax.inject.Singleton

data class PublicCatalogSyncResult(
    val mapPoisImported: Int = 0,
    val metaLoadoutsImported: Int = 0,
    val mapPoisSkipped: Int = 0,
    val metaLoadoutsSkipped: Int = 0,
    val skippedDetails: List<String> = emptyList(),
)

internal interface PublicCatalogSyncStore {
    val isConfigured: Boolean
    suspend fun loadPublicCatalogRows(table: PublicCatalogTable): List<JsonObject>
    suspend fun <T> withTransaction(block: suspend () -> T): T
    suspend fun getAllMaps(): List<GameMapEntity>
    suspend fun getCatalogState(): CatalogStateEntity?
    suspend fun getCatalogVersion(): Int?
    suspend fun getLocalObservationPoiIds(): List<String>
    suspend fun getCommunityCuratedPoiIds(): List<String>
    suspend fun upsertPois(pois: List<PoiEntity>)
    suspend fun upsertBunkerIntel(intel: List<BunkerIntelEntity>)
    suspend fun getBuild(buildId: String): WeaponBuildEntity?
    suspend fun getWeaponById(weaponId: String): WeaponEntity?
    suspend fun getWeaponAttachmentById(attachmentId: String): WeaponAttachmentEntity?
    suspend fun getWeaponAttachmentByNameAndSlot(name: String, slotId: String): WeaponAttachmentEntity?
    suspend fun getWeaponAttachmentByName(name: String): WeaponAttachmentEntity?
    suspend fun upsertBuilds(builds: List<WeaponBuildEntity>)
    suspend fun clearBuildAttachments(buildId: String)
    suspend fun upsertBuildAttachments(attachments: List<WeaponBuildAttachmentEntity>)
}

private data class BatchRowOutcome(
    val imported: Int = 0,
    val skipped: Int = 0,
    val skippedDetails: List<String> = emptyList(),
)

private data class ResolvedMetaLoadout(
    val build: WeaponBuildEntity,
    val attachments: List<WeaponBuildAttachmentEntity>?,
)

@Singleton
class SupabaseCatalogSyncRepository internal constructor(
    private val store: PublicCatalogSyncStore,
    private val mapper: PublicCatalogRowMapper,
    private val logInfo: (String) -> Unit,
    private val logWarn: (String, Throwable?) -> Unit,
) {
    @Inject
    constructor(
        accountRepository: OperatorAccountRepository,
        database: ZonePulseDatabase,
        catalogDao: GameCatalogDao,
        knowledgeDao: KnowledgeDao,
        mapper: PublicCatalogRowMapper,
    ) : this(
        store = RoomPublicCatalogSyncStore(
            accountRepository = accountRepository,
            database = database,
            catalogDao = catalogDao,
            knowledgeDao = knowledgeDao,
        ),
        mapper = mapper,
        logInfo = { message -> Log.i(TAG, message) },
        logWarn = { message, error ->
            if (error != null) Log.w(TAG, message, error) else Log.w(TAG, message)
        },
    )

    suspend fun syncPublicTables(): PublicCatalogSyncResult {
        if (!store.isConfigured) {
            logInfo("Supabase public catalog sync skipped: client is not configured.")
            return PublicCatalogSyncResult()
        }

        val poiRows = loadRows(PublicCatalogTable.MAP_POIS)
        val loadoutRows = loadRows(PublicCatalogTable.META_LOADOUTS)
        var poiOutcome = BatchRowOutcome()
        var loadoutOutcome = BatchRowOutcome()

        if (poiRows != null) {
            try {
                poiOutcome = importMapPois(poiRows)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                logWarn("Could not merge Supabase map_pois; keeping the local cache.", error)
            }
        }
        if (loadoutRows != null) {
            try {
                loadoutOutcome = importMetaLoadouts(loadoutRows)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                logWarn("Could not merge Supabase meta_loadouts; keeping the local cache.", error)
            }
        }
        logInfo(
            "Merged ${poiOutcome.imported} public map POIs (skipped ${poiOutcome.skipped}) " +
                "and ${loadoutOutcome.imported} public meta loadouts (skipped ${loadoutOutcome.skipped}).",
        )
        return PublicCatalogSyncResult(
            mapPoisImported = poiOutcome.imported,
            metaLoadoutsImported = loadoutOutcome.imported,
            mapPoisSkipped = poiOutcome.skipped,
            metaLoadoutsSkipped = loadoutOutcome.skipped,
            skippedDetails = poiOutcome.skippedDetails + loadoutOutcome.skippedDetails,
        )
    }

    private suspend fun loadRows(table: PublicCatalogTable): List<JsonObject>? =
        try {
            store.loadPublicCatalogRows(table)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            logWarn("Could not load Supabase ${table.tableName}; keeping the local cache.", error)
            null
        }

    private suspend fun importMapPois(rows: List<JsonObject>): BatchRowOutcome = store.withTransaction {
        val maps = store.getAllMaps().associateBy { it.id }
        val patchId = store.getCatalogState()?.patchId ?: "season-1-reloaded"
        val protectedPoiIds = (
            store.getLocalObservationPoiIds() +
                store.getCommunityCuratedPoiIds()
            ).toSet()

        val accepted = mutableListOf<LiveMapPoi>()
        val skippedDetails = mutableListOf<String>()

        for ((index, row) in rows.withIndex()) {
            val rowHint = extractRowHint(row, index, "id", "poi_id")
            try {
                val mapped = mapper.mapPoi(row, maps, patchId)
                if (mapped.poi.id in protectedPoiIds) {
                    val reason = "map_pois[$rowHint]: protected local/community POI"
                    logWarn("Skipping $reason", null)
                    skippedDetails += reason
                } else {
                    accepted += mapped
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Throwable) {
                val reason = "map_pois[$rowHint]: ${error.message ?: error::class.simpleName}"
                logWarn("Skipping invalid public POI row ($reason)", null)
                skippedDetails += reason
            }
        }

        val deduplicated = accepted.associateBy { it.poi.id }.values.toList()
        if (deduplicated.isNotEmpty()) {
            store.upsertPois(deduplicated.map { it.poi })
            val intel = deduplicated.mapNotNull { it.bunkerIntel }
            if (intel.isNotEmpty()) {
                store.upsertBunkerIntel(intel)
            }
        }

        BatchRowOutcome(
            imported = deduplicated.size,
            skipped = skippedDetails.size,
            skippedDetails = skippedDetails,
        )
    }

    private suspend fun importMetaLoadouts(rows: List<JsonObject>): BatchRowOutcome = store.withTransaction {
        val patchId = store.getCatalogState()?.patchId ?: "season-1-reloaded"
        val version = store.getCatalogVersion() ?: 0

        val accepted = mutableListOf<ResolvedMetaLoadout>()
        val skippedDetails = mutableListOf<String>()

        for ((index, row) in rows.withIndex()) {
            val rowHint = extractRowHint(row, index, "id", "loadout_id", "build_id")
            try {
                val loadout = mapper.mapMetaLoadout(row)
                val existing = store.getBuild(loadout.id)
                if (existing?.evidenceType == "USER_CUSTOM") {
                    val reason = "meta_loadouts[${loadout.id}]: conflicts with USER_CUSTOM loadout"
                    logWarn("Ignoring cloud loadout ($reason)", null)
                    skippedDetails += reason
                    continue
                }
                val weaponId = existing?.weaponId ?: loadout.weaponId
                val knownWeapon = if (weaponId == null) null else store.getWeaponById(weaponId)
                val build = loadout.merge(existing, knownWeapon, version).let {
                    if (loadout.patchId == null && existing == null) it.copy(patchId = patchId) else it
                }
                val attachments = loadout.attachments?.map { reference ->
                    val catalogAttachment = store.getWeaponAttachmentById(reference.attachmentId)
                        ?: reference.slotId?.let {
                            store.getWeaponAttachmentByNameAndSlot(reference.attachmentId, it)
                        }
                        ?: store.getWeaponAttachmentByName(reference.attachmentId)
                        ?: error(
                            "Meta loadout ${loadout.id} references unknown attachment " +
                                reference.attachmentId,
                        )
                    val slotId = reference.slotId ?: catalogAttachment.slotId
                    require(catalogAttachment.slotId == slotId) {
                        "Meta loadout ${loadout.id} attachment ${catalogAttachment.name} " +
                            "does not match slot $slotId"
                    }
                    WeaponBuildAttachmentEntity(
                        buildId = build.id,
                        slotId = slotId,
                        attachmentId = catalogAttachment.id,
                        slotOrder = reference.slotOrder,
                    )
                }
                accepted += ResolvedMetaLoadout(build = build, attachments = attachments)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Throwable) {
                val reason = "meta_loadouts[$rowHint]: ${error.message ?: error::class.simpleName}"
                logWarn("Skipping invalid public meta loadout row ($reason)", null)
                skippedDetails += reason
            }
        }

        val deduplicated = accepted.associateBy { it.build.id }.values.toList()
        if (deduplicated.isNotEmpty()) {
            store.upsertBuilds(deduplicated.map { it.build })
            deduplicated.forEach { resolved ->
                val attachments = resolved.attachments
                if (attachments != null) {
                    store.clearBuildAttachments(resolved.build.id)
                    if (attachments.isNotEmpty()) {
                        store.upsertBuildAttachments(attachments)
                    }
                }
            }
        }

        BatchRowOutcome(
            imported = deduplicated.size,
            skipped = skippedDetails.size,
            skippedDetails = skippedDetails,
        )
    }

    private fun extractRowHint(row: JsonObject, index: Int, vararg keys: String): String {
        val raw = keys.firstNotNullOfOrNull { key ->
            (row[key] as? JsonPrimitive)?.contentOrNull?.takeIf { it.isNotBlank() }
        }
        return raw ?: "row#$index"
    }

    private class RoomPublicCatalogSyncStore(
        private val accountRepository: OperatorAccountRepository,
        private val database: ZonePulseDatabase,
        private val catalogDao: GameCatalogDao,
        private val knowledgeDao: KnowledgeDao,
    ) : PublicCatalogSyncStore {
        override val isConfigured: Boolean
            get() = accountRepository.isConfigured

        override suspend fun loadPublicCatalogRows(table: PublicCatalogTable): List<JsonObject> =
            accountRepository.loadPublicCatalogRows(table)

        override suspend fun <T> withTransaction(block: suspend () -> T): T =
            database.withTransaction { block() }

        override suspend fun getAllMaps(): List<GameMapEntity> = catalogDao.getAllMaps()

        override suspend fun getCatalogState(): CatalogStateEntity? = catalogDao.getCatalogState()

        override suspend fun getCatalogVersion(): Int? = catalogDao.getCatalogVersion()

        override suspend fun getLocalObservationPoiIds(): List<String> =
            knowledgeDao.getLocalObservationPoiIds()

        override suspend fun getCommunityCuratedPoiIds(): List<String> =
            knowledgeDao.getCommunityCuratedPoiIds()

        override suspend fun upsertPois(pois: List<PoiEntity>) = knowledgeDao.upsertPois(pois)

        override suspend fun upsertBunkerIntel(intel: List<BunkerIntelEntity>) =
            knowledgeDao.upsertBunkerIntel(intel)

        override suspend fun getBuild(buildId: String): WeaponBuildEntity? = catalogDao.getBuild(buildId)

        override suspend fun getWeaponById(weaponId: String): WeaponEntity? =
            catalogDao.getWeaponById(weaponId)

        override suspend fun getWeaponAttachmentById(attachmentId: String): WeaponAttachmentEntity? =
            catalogDao.getWeaponAttachmentById(attachmentId)

        override suspend fun getWeaponAttachmentByNameAndSlot(
            name: String,
            slotId: String,
        ): WeaponAttachmentEntity? = catalogDao.getWeaponAttachmentByNameAndSlot(name, slotId)

        override suspend fun getWeaponAttachmentByName(name: String): WeaponAttachmentEntity? =
            catalogDao.getWeaponAttachmentByName(name)

        override suspend fun upsertBuilds(builds: List<WeaponBuildEntity>) =
            catalogDao.upsertBuilds(builds)

        override suspend fun clearBuildAttachments(buildId: String) =
            catalogDao.clearBuildAttachments(buildId)

        override suspend fun upsertBuildAttachments(attachments: List<WeaponBuildAttachmentEntity>) =
            catalogDao.upsertBuildAttachments(attachments)
    }

    private companion object {
        const val TAG = "SupabaseCatalogSync"
    }
}
