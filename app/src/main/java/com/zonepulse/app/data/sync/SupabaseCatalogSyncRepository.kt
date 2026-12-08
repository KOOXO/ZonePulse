package com.zonepulse.app.data.sync

import android.util.Log
import androidx.room.withTransaction
import com.zonepulse.app.data.GameCatalogDao
import com.zonepulse.app.data.WeaponBuildAttachmentEntity
import com.zonepulse.app.data.ZonePulseDatabase
import com.zonepulse.app.data.account.OperatorAccountRepository
import com.zonepulse.app.data.account.PublicCatalogTable
import com.zonepulse.app.data.knowledge.KnowledgeDao
import kotlinx.coroutines.CancellationException
import kotlinx.serialization.json.JsonObject
import javax.inject.Inject
import javax.inject.Singleton

data class PublicCatalogSyncResult(
    val mapPoisImported: Int = 0,
    val metaLoadoutsImported: Int = 0,
)

@Singleton
class SupabaseCatalogSyncRepository @Inject constructor(
    private val accountRepository: OperatorAccountRepository,
    private val database: ZonePulseDatabase,
    private val catalogDao: GameCatalogDao,
    private val knowledgeDao: KnowledgeDao,
    private val mapper: PublicCatalogRowMapper,
) {
    suspend fun syncPublicTables(): PublicCatalogSyncResult {
        if (!accountRepository.isConfigured) {
            Log.i(TAG, "Supabase public catalog sync skipped: client is not configured.")
            return PublicCatalogSyncResult()
        }

        val poiRows = loadRows(PublicCatalogTable.MAP_POIS)
        val loadoutRows = loadRows(PublicCatalogTable.META_LOADOUTS)
        var importedPois = 0
        var importedLoadouts = 0

        if (poiRows != null) {
            try {
                importedPois = importMapPois(poiRows)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                Log.w(TAG, "Could not merge Supabase map_pois; keeping the local cache.", error)
            }
        }
        if (loadoutRows != null) {
            try {
                importedLoadouts = importMetaLoadouts(loadoutRows)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                Log.w(TAG, "Could not merge Supabase meta_loadouts; keeping the local cache.", error)
            }
        }
        Log.i(
            TAG,
            "Merged $importedPois public map POIs and $importedLoadouts public meta loadouts.",
        )
        return PublicCatalogSyncResult(importedPois, importedLoadouts)
    }

    private suspend fun loadRows(table: PublicCatalogTable): List<JsonObject>? =
        try {
            accountRepository.loadPublicCatalogRows(table)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            Log.w(TAG, "Could not load Supabase ${table.tableName}; keeping the local cache.", error)
            null
        }

    private suspend fun importMapPois(rows: List<JsonObject>): Int = database.withTransaction {
        val maps = catalogDao.getAllMaps().associateBy { it.id }
        val patchId = catalogDao.getCatalogState()?.patchId ?: "season-1-reloaded"
        val mapped = rows.map { mapper.mapPoi(it, maps, patchId) }
        val protectedPoiIds = (
            knowledgeDao.getLocalObservationPoiIds() +
                knowledgeDao.getCommunityCuratedPoiIds()
            ).toSet()
        val accepted = mapped.filterNot { it.poi.id in protectedPoiIds }
        if (accepted.isNotEmpty()) {
            knowledgeDao.upsertPois(accepted.map { it.poi })
            knowledgeDao.upsertBunkerIntel(accepted.mapNotNull { it.bunkerIntel })
        }
        accepted.size
    }

    private suspend fun importMetaLoadouts(rows: List<JsonObject>): Int = database.withTransaction {
        val patchId = catalogDao.getCatalogState()?.patchId ?: "season-1-reloaded"
        val version = catalogDao.getCatalogVersion() ?: 0
        rows.map { row ->
            val loadout = mapper.mapMetaLoadout(row)
            val existing = catalogDao.getBuild(loadout.id)
            if (existing?.evidenceType == "USER_CUSTOM") {
                Log.w(TAG, "Ignoring cloud loadout ${loadout.id}: it conflicts with a user loadout.")
                return@map null
            }
            val weaponId = existing?.weaponId ?: loadout.weaponId
            val knownWeapon = if (weaponId == null) null else catalogDao.getWeaponById(weaponId)
            val build = loadout.merge(existing, knownWeapon, version).let {
                if (loadout.patchId == null && existing == null) it.copy(patchId = patchId) else it
            }
            val attachments = loadout.attachments?.map { reference ->
                val catalogAttachment = catalogDao.getWeaponAttachmentById(reference.attachmentId)
                    ?: reference.slotId?.let {
                        catalogDao.getWeaponAttachmentByNameAndSlot(reference.attachmentId, it)
                    }
                    ?: catalogDao.getWeaponAttachmentByName(reference.attachmentId)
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
            build to attachments
        }.filterNotNull().also { resolved ->
            catalogDao.upsertBuilds(resolved.map { it.first })
            resolved.forEach { (build, attachments) ->
                if (attachments != null) {
                    catalogDao.clearBuildAttachments(build.id)
                    if (attachments.isNotEmpty()) catalogDao.upsertBuildAttachments(attachments)
                }
            }
        }.size
    }

    private companion object {
        const val TAG = "SupabaseCatalogSync"
    }
}
