package com.zonepulse.app.data.sync

import com.zonepulse.app.data.BunkerIntelEntity
import com.zonepulse.app.data.CatalogStateEntity
import com.zonepulse.app.data.GameMapEntity
import com.zonepulse.app.data.PoiEntity
import com.zonepulse.app.data.WeaponAttachmentEntity
import com.zonepulse.app.data.WeaponBuildAttachmentEntity
import com.zonepulse.app.data.WeaponBuildEntity
import com.zonepulse.app.data.WeaponEntity
import com.zonepulse.app.data.account.PublicCatalogTable
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SupabaseCatalogSyncRepositoryTest {

    private class FakePublicCatalogSyncStore(
        override var isConfigured: Boolean = true,
    ) : PublicCatalogSyncStore {
        val maps = mutableMapOf<String, GameMapEntity>()
        val weapons = mutableMapOf<String, WeaponEntity>()
        val attachments = mutableMapOf<String, WeaponAttachmentEntity>()
        val builds = mutableMapOf<String, WeaponBuildEntity>()
        val buildAttachments = mutableMapOf<String, List<WeaponBuildAttachmentEntity>>()
        val pois = mutableMapOf<String, PoiEntity>()
        val bunkerIntel = mutableMapOf<String, BunkerIntelEntity>()
        val localObsPoiIds = mutableSetOf<String>()
        val communityPoiIds = mutableSetOf<String>()
        var catalogState: CatalogStateEntity? = CatalogStateEntity(
            version = 6,
            patchId = "season-1-reloaded",
            patchLabel = "Season 1 Reloaded",
            updatedAt = "2026-12-05",
        )

        var poiRowsToReturn: List<JsonObject> = emptyList()
        var loadoutRowsToReturn: List<JsonObject> = emptyList()
        var throwOnLoad: Exception? = null

        override suspend fun loadPublicCatalogRows(table: PublicCatalogTable): List<JsonObject> {
            throwOnLoad?.let { throw it }
            return when (table) {
                PublicCatalogTable.MAP_POIS -> poiRowsToReturn
                PublicCatalogTable.META_LOADOUTS -> loadoutRowsToReturn
            }
        }

        override suspend fun <T> withTransaction(block: suspend () -> T): T = block()
        override suspend fun getAllMaps(): List<GameMapEntity> = maps.values.toList()
        override suspend fun getCatalogState(): CatalogStateEntity? = catalogState
        override suspend fun getCatalogVersion(): Int? = catalogState?.version
        override suspend fun getLocalObservationPoiIds(): List<String> = localObsPoiIds.toList()
        override suspend fun getCommunityCuratedPoiIds(): List<String> = communityPoiIds.toList()
        override suspend fun upsertPois(pois: List<PoiEntity>) {
            pois.forEach { this.pois[it.id] = it }
        }
        override suspend fun upsertBunkerIntel(intel: List<BunkerIntelEntity>) {
            intel.forEach { bunkerIntel[it.id] = it }
        }
        override suspend fun getBuild(buildId: String): WeaponBuildEntity? = builds[buildId]
        override suspend fun getWeaponById(weaponId: String): WeaponEntity? = weapons[weaponId]
        override suspend fun getWeaponAttachmentById(attachmentId: String): WeaponAttachmentEntity? =
            attachments[attachmentId]
        override suspend fun getWeaponAttachmentByNameAndSlot(
            name: String,
            slotId: String,
        ): WeaponAttachmentEntity? = attachments.values.firstOrNull {
            it.name.equals(name, ignoreCase = true) && it.slotId == slotId
        }
        override suspend fun getWeaponAttachmentByName(name: String): WeaponAttachmentEntity? =
            attachments.values.firstOrNull { it.name.equals(name, ignoreCase = true) }
        override suspend fun upsertBuilds(builds: List<WeaponBuildEntity>) {
            builds.forEach { this.builds[it.id] = it }
        }
        override suspend fun clearBuildAttachments(buildId: String) {
            buildAttachments.remove(buildId)
        }
        override suspend fun upsertBuildAttachments(attachments: List<WeaponBuildAttachmentEntity>) {
            attachments.groupBy { it.buildId }.forEach { (id, list) ->
                buildAttachments[id] = list
            }
        }
    }

    @Test
    fun invalidMetaLoadoutRowDoesNotAbortValidRowsOrCorruptExistingCache() = runBlocking {
        val store = FakePublicCatalogSyncStore().apply {
            weapons["axion"] = WeaponEntity("axion", "Axion", "AR", null, null, 6)
            weapons["ppsh-41"] = WeaponEntity("ppsh-41", "PPSh-41", "SMG", null, null, 6)
            attachments["optic-1"] = WeaponAttachmentEntity(
                id = "optic-1",
                name = "Locus Optic",
                slotId = "OPTIC",
                effect = "Clear sight",
                availabilityStatus = "LIVE",
                sourceId = null,
                dataVersion = 6,
            )
            builds["existing-official"] = WeaponBuildEntity(
                id = "existing-official",
                weaponId = "axion",
                modeId = "BATTLE_ROYALE",
                roleId = "LONG_RANGE",
                patchId = "season-1-reloaded",
                label = "Existing Official",
                evidenceType = "OFFICIAL",
                status = "APPROVED",
                sourceId = null,
                lastVerifiedAt = null,
                dataVersion = 6,
            )
            builds["user-custom-1"] = WeaponBuildEntity(
                id = "user-custom-1",
                weaponId = "axion",
                modeId = "BATTLE_ROYALE",
                roleId = "LONG_RANGE",
                patchId = "season-1-reloaded",
                label = "My Custom Axion",
                evidenceType = "USER_CUSTOM",
                status = "APPROVED",
                sourceId = null,
                lastVerifiedAt = null,
                dataVersion = 6,
            )
            loadoutRowsToReturn = listOf(
                jsonObject(
                    """{
                        "id":"cloud-axion-1",
                        "weapon_id":"axion",
                        "mode_id":"BR",
                        "label":"Cloud Axion",
                        "attachments":{"OPTIC":"optic-1"}
                    }""",
                ),
                jsonObject(
                    """{
                        "id":"broken-loadout",
                        "weapon_id":"axion",
                        "mode_id":"BR",
                        "label":"Broken Loadout",
                        "attachments":{"OPTIC":"missing-attachment-id"}
                    }""",
                ),
                jsonObject(
                    """{
                        "id":"user-custom-1",
                        "weapon_id":"axion",
                        "mode_id":"BR",
                        "label":"Overwrite Attempt"
                    }""",
                ),
                jsonObject(
                    """{
                        "id":"cloud-ppsh-1",
                        "weapon_id":"ppsh-41",
                        "mode_id":"BATTLE_ROYALE",
                        "label":"Cloud PPSh"
                    }""",
                ),
            )
        }

        val warnings = mutableListOf<String>()
        val repo = SupabaseCatalogSyncRepository(
            store = store,
            mapper = PublicCatalogRowMapper(),
            logInfo = {},
            logWarn = { msg, _ -> warnings += msg },
        )

        val result = repo.syncPublicTables()

        assertEquals(2, result.metaLoadoutsImported)
        assertEquals(2, result.metaLoadoutsSkipped)
        assertEquals(2, result.skippedDetails.size)
        assertTrue(result.skippedDetails.any { it.contains("broken-loadout") })
        assertTrue(result.skippedDetails.any { it.contains("user-custom-1") })
        assertEquals(2, warnings.size)

        // Valid cloud builds imported
        assertEquals("Cloud Axion", store.builds["cloud-axion-1"]?.label)
        assertEquals("Cloud PPSh", store.builds["cloud-ppsh-1"]?.label)
        assertEquals(1, store.buildAttachments["cloud-axion-1"]?.size)

        // Existing official & USER_CUSTOM builds untouched
        assertEquals("Existing Official", store.builds["existing-official"]?.label)
        assertEquals("My Custom Axion", store.builds["user-custom-1"]?.label)
    }

    @Test
    fun invalidAndProtectedPoiRowsDoNotAbortValidPoiImport() = runBlocking {
        val store = FakePublicCatalogSyncStore().apply {
            maps["hajin-br"] = GameMapEntity("hajin-br", "Hajin", "BATTLE_ROYALE", "", "src", 6)
            localObsPoiIds += "user-pin-1"
            poiRowsToReturn = listOf(
                jsonObject(
                    """{
                        "id":"live-poi-1",
                        "map_id":"hajin-br",
                        "name":"North Bunker",
                        "normalized_x":0.4,
                        "normalized_y":0.5,
                        "bunker_code":"1234"
                    }""",
                ),
                jsonObject(
                    """{
                        "id":"invalid-poi",
                        "map_id":"unknown-map",
                        "name":"Bad Map POI"
                    }""",
                ),
                jsonObject(
                    """{
                        "id":"user-pin-1",
                        "map_id":"hajin-br",
                        "name":"User Protected Pin"
                    }""",
                ),
                jsonObject(
                    """{
                        "id":"live-poi-2",
                        "map_id":"hajin-br",
                        "name":"South Radar"
                    }""",
                ),
            )
        }

        val warnings = mutableListOf<String>()
        val repo = SupabaseCatalogSyncRepository(
            store = store,
            mapper = PublicCatalogRowMapper(),
            logInfo = {},
            logWarn = { msg, _ -> warnings += msg },
        )

        val result = repo.syncPublicTables()

        assertEquals(2, result.mapPoisImported)
        assertEquals(2, result.mapPoisSkipped)
        assertTrue(store.pois.containsKey("live-poi-1"))
        assertTrue(store.pois.containsKey("live-poi-2"))
        assertTrue(store.bunkerIntel.containsKey("live-poi-1-live-code"))
        assertEquals(2, warnings.size)
    }

    @Test
    fun unconfiguredClientSkipsSyncCleanly() = runBlocking {
        val store = FakePublicCatalogSyncStore(isConfigured = false)
        val repo = SupabaseCatalogSyncRepository(
            store = store,
            mapper = PublicCatalogRowMapper(),
            logInfo = {},
            logWarn = { _, _ -> },
        )

        val result = repo.syncPublicTables()

        assertEquals(PublicCatalogSyncResult(), result)
    }

    private fun jsonObject(raw: String): JsonObject =
        Json.parseToJsonElement(raw) as JsonObject
}
