package com.zonepulse.app.data

import android.content.Context
import android.database.sqlite.SQLiteConstraintException
import androidx.room.Room
import androidx.room.withTransaction
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.zonepulse.app.data.account.PublicCatalogTable
import com.zonepulse.app.data.sync.CatalogBootstrapState
import com.zonepulse.app.data.sync.CatalogPayloadParser
import com.zonepulse.app.data.sync.CatalogSignatureVerifier
import com.zonepulse.app.data.sync.CatalogSyncConfig
import com.zonepulse.app.data.sync.CatalogSyncOutcome
import com.zonepulse.app.data.sync.CatalogSyncPreferences
import com.zonepulse.app.data.sync.CatalogSyncRepository
import com.zonepulse.app.data.sync.CatalogSyncSnapshot
import com.zonepulse.app.data.sync.CatalogSyncStateStore
import com.zonepulse.app.data.sync.CatalogSyncStatus
import com.zonepulse.app.data.sync.CatalogTransport
import com.zonepulse.app.data.sync.ClockProvider
import com.zonepulse.app.data.sync.ManifestFetchResponse
import com.zonepulse.app.data.sync.PublicCatalogRowMapper
import com.zonepulse.app.data.sync.PublicCatalogSyncStore
import com.zonepulse.app.data.sync.SupabaseCatalogSyncRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.security.KeyPairGenerator
import java.security.MessageDigest
import java.security.Signature
import java.security.spec.ECGenParameterSpec
import java.util.Base64

@RunWith(AndroidJUnit4::class)
class WeaponCatalogDaoTest {
    @Test
    fun buildHasOneAttachmentPerSlotAndOptionalSourcesRemainNull() {
        runBlocking {
            val context = InstrumentationRegistry.getInstrumentation().targetContext
            val database = Room.inMemoryDatabaseBuilder(context, ZonePulseDatabase::class.java)
                .allowMainThreadQueries()
                .build()
            try {
            val dao = database.catalogDao()
            dao.upsertWeapons(listOf(WeaponEntity("rifle", "Rifle", "AR", null, null, 1)))
            dao.upsertWeaponAttachments(
                listOf(
                    WeaponAttachmentEntity("muzzle", "Muzzle", "MUZZLE", "Control", "LIVE", null, 1),
                    WeaponAttachmentEntity("apex", "Apex Kit", "APEX", "Conversion", "LIVE", null, 1)
                        .copy(blockedSlots = "LASER"),
                ),
            )
            dao.upsertAttachmentCompatibility(
                listOf(WeaponAttachmentCompatibilityEntity("rifle", "apex", null)),
            )
            dao.upsertBuilds(
                listOf(
                    WeaponBuildEntity("build", "rifle", "BATTLE_ROYALE", "LONG_RANGE", "patch-a", "Test Build", "MEASURED", "APPROVED", null, null, 1),
                    WeaponBuildEntity("draft", "rifle", "BATTLE_ROYALE", "LONG_RANGE", "patch-a", "Draft Build", "EDITORIAL", "DRAFT", null, null, 1),
                    WeaponBuildEntity("revoked", "rifle", "BATTLE_ROYALE", "LONG_RANGE", "patch-a", "Revoked Build", "COMMUNITY", "REVOKED", null, null, 1),
                    WeaponBuildEntity("stale", "rifle", "BATTLE_ROYALE", "LONG_RANGE", "patch-a", "Stale Build", "MEASURED", "STALE", null, null, 1),
                ),
            )
            dao.insertBuildAttachments(
                listOf(
                    WeaponBuildAttachmentEntity("build", "MUZZLE", "muzzle", 0),
                    WeaponBuildAttachmentEntity("build", "APEX", "apex", 1),
                ),
            )

            assertEquals(listOf("MUZZLE", "APEX"), dao.observeAttachmentsForBuild("build").first().map { it.slotId })
            assertEquals(listOf("apex"), dao.observeCompatibility("rifle").first().map { it.attachmentId })
            assertEquals("LASER", dao.observeWeaponAttachments().first().single { it.id == "apex" }.blockedSlots)
            assertNull(dao.observeWeapons().first().single().imageAssetRef)
            assertEquals(
                listOf("stale", "build"),
                dao.observeBuilds("BATTLE_ROYALE", "patch-a").first().map { it.id },
            )

            assertThrows(SQLiteConstraintException::class.java) {
                runBlocking {
                    dao.insertBuildAttachments(
                        listOf(
                            WeaponBuildAttachmentEntity("build", "MUZZLE", "muzzle", 0),
                            WeaponBuildAttachmentEntity("build", "MUZZLE", "apex", 0),
                        ),
                    )
                }
            }
            } finally {
                database.close()
            }
        }
    }

    @Test
    fun updatingSourceKeepsExistingRowsAndForeignKeyReferences() {
        runBlocking {
            val context = InstrumentationRegistry.getInstrumentation().targetContext
            val database = Room.inMemoryDatabaseBuilder(context, ZonePulseDatabase::class.java)
                .allowMainThreadQueries()
                .build()
            try {
                val dao = database.catalogDao()
                dao.upsertSources(listOf(ContentSourceEntity("source", "https://example.test/1", "Publisher", "old")))
                dao.insertMaps(listOf(GameMapEntity("map", "Map", "BR", "Map data", "source", 1)))

                dao.upsertSources(listOf(ContentSourceEntity("source", "https://example.test/2", "Publisher", "new")))

                assertEquals("new", dao.observeSources().first().single().checkedAt)
                assertEquals("source", dao.observeMaps().first().single().sourceId)
            } finally {
                database.close()
            }
        }
    }

    @Test
    fun replacingBuildAttachmentsValidatesSlotsAndKeepsTheOldBuildOnFailure() {
        runBlocking {
            val context = InstrumentationRegistry.getInstrumentation().targetContext
            val database = Room.inMemoryDatabaseBuilder(context, ZonePulseDatabase::class.java)
                .allowMainThreadQueries()
                .build()
            try {
                val dao = database.catalogDao()
                val repository = CatalogRepository(database, dao)
                dao.upsertWeapons(listOf(WeaponEntity("rifle", "Rifle", "AR", null, null, 1)))
                dao.upsertWeaponAttachments(
                    listOf(
                        WeaponAttachmentEntity("muzzle", "Muzzle", "MUZZLE", "Control", "LIVE", null, 1),
                        WeaponAttachmentEntity("barrel", "Barrel", "BARREL", "Range", "LIVE", null, 1),
                    ),
                )
                dao.upsertAttachmentCompatibility(
                    listOf(
                        WeaponAttachmentCompatibilityEntity("rifle", "muzzle", null),
                        WeaponAttachmentCompatibilityEntity("rifle", "barrel", null),
                    ),
                )
                dao.upsertBuilds(
                    listOf(WeaponBuildEntity("build", "rifle", "BATTLE_ROYALE", "LONG_RANGE", "patch-a", "Build", "EDITORIAL", "APPROVED", null, null, 1)),
                )
                dao.insertBuildAttachments(listOf(WeaponBuildAttachmentEntity("build", "MUZZLE", "muzzle", 0)))

                assertThrows(IllegalArgumentException::class.java) {
                    runBlocking {
                        repository.replaceBuildAttachments(
                            "build",
                            listOf(WeaponBuildAttachmentEntity("other-build", "MUZZLE", "muzzle", 0)),
                        )
                    }
                }
                assertThrows(IllegalArgumentException::class.java) {
                    runBlocking {
                        repository.replaceBuildAttachments(
                            "build",
                            listOf(WeaponBuildAttachmentEntity("build", "MUZZLE", "barrel", 0)),
                        )
                    }
                }
                assertEquals("muzzle", dao.observeAttachmentsForBuild("build").first().single().attachmentId)

                repository.replaceBuildAttachments(
                    "build",
                    listOf(WeaponBuildAttachmentEntity("build", "BARREL", "barrel", 0)),
                )
                assertEquals("barrel", dao.observeAttachmentsForBuild("build").first().single().attachmentId)
            } finally {
                database.close()
            }
        }
    }

    @Test
    fun measurementsAreOnlyReturnedForApprovedOrStaleBuilds() {
        runBlocking {
            val context = InstrumentationRegistry.getInstrumentation().targetContext
            val database = Room.inMemoryDatabaseBuilder(context, ZonePulseDatabase::class.java)
                .allowMainThreadQueries()
                .build()
            try {
                val dao = database.catalogDao()
                dao.upsertWeapons(listOf(WeaponEntity("rifle", "Rifle", "AR", null, null, 1)))
                dao.upsertBuilds(
                    listOf(
                        WeaponBuildEntity("approved", "rifle", "BR", "LONG_RANGE", "patch-a", "Approved", "MEASURED", "APPROVED", null, null, 1),
                        WeaponBuildEntity("revoked", "rifle", "BR", "LONG_RANGE", "patch-a", "Revoked", "MEASURED", "REVOKED", null, null, 1),
                    ),
                )
                val db = database.openHelper.writableDatabase
                db.execSQL("INSERT INTO meta_score_measurements VALUES ('orphan', 'br', 1, 1, 1, 1, 1, 'HIGH', 3, NULL, '2026-12-05')")
                db.execSQL("INSERT INTO meta_score_measurements VALUES ('revoked', 'br', 1, 1, 1, 1, 1, 'HIGH', 3, NULL, '2026-12-05')")
                db.execSQL("INSERT INTO meta_score_measurements VALUES ('approved', 'br', 1, 1, 1, 1, 1, 'HIGH', 3, NULL, '2026-12-05')")

                assertNull(dao.getMeasurements("orphan", "br"))
                assertNull(dao.getMeasurements("revoked", "br"))
                assertEquals("approved", dao.getMeasurements("approved", "br")?.buildId)
            } finally {
                database.close()
            }
        }
    }

    @Test
    fun officialCatalogSeederPopulatesCatalogSeedWithRankingsAndDmzIsolation() {
        runBlocking {
            val context = InstrumentationRegistry.getInstrumentation().targetContext
            val database = Room.inMemoryDatabaseBuilder(context, ZonePulseDatabase::class.java)
                .allowMainThreadQueries()
                .build()
            try {
                val dao = database.catalogDao()
                val (seeder, _) = createSeederAndSync(context, database, dao)
                seeder.seedIfOutdated()
                seeder.seedIfOutdated()

                assertEquals(OfficialCatalogSeeder.VERSION, dao.getCatalogVersion())
                assertEquals(5, dao.observeSources().first().size)
                assertEquals(4, dao.observeMaps().first().size)
                assertEquals(9, dao.observeApexAttachments().first().size)
                assertEquals(14, dao.observeWeapons().first().size)
                assertEquals(37, dao.observeWeaponAttachments().first().size)
                assertEquals(listOf("jak-barrage"), dao.observeCompatibility("jak-12").first().map { it.attachmentId })
                assertEquals(listOf("csg-crossfire", "vlk-trimmer"), dao.observeCompatibility("csg-35").first().map { it.attachmentId })
                assertEquals(13, dao.observePatchChanges().first().size)
                assertEquals(
                    listOf("axion-s1r"),
                    dao.observePatchChangesForWeapon("axion").first().map { it.id },
                )

                val brBuilds = dao.observeBuilds("BATTLE_ROYALE", OfficialCatalogSeeder.CURRENT_PATCH_ID).first()
                val resBuilds = dao.observeBuilds("RESURGENCE", OfficialCatalogSeeder.CURRENT_PATCH_ID).first()
                val dmzBuilds = dao.observeBuilds("DMZ", OfficialCatalogSeeder.CURRENT_PATCH_ID).first()
                assertEquals(15, brBuilds.size)
                assertEquals(0, resBuilds.size)
                assertEquals(0, dmzBuilds.size)
                assertEquals(0, dao.observeMeasurementsForMode("BATTLE_ROYALE", OfficialCatalogSeeder.CURRENT_PATCH_ID).first().size)

                assertEquals(12, dao.observeRankings("BATTLE_ROYALE", OfficialCatalogSeeder.CURRENT_PATCH_ID).first().size)
                assertEquals(0, dao.observeRankings("RESURGENCE", OfficialCatalogSeeder.CURRENT_PATCH_ID).first().size)
                assertEquals(0, dao.observeRankings("DMZ", OfficialCatalogSeeder.CURRENT_PATCH_ID).first().size)
            } finally {
                database.close()
            }
        }
    }

    @Test
    fun customBuildSaveEditAndDeleteLifecycleWorksSafely() {
        runBlocking {
            val context = InstrumentationRegistry.getInstrumentation().targetContext
            val database = Room.inMemoryDatabaseBuilder(context, ZonePulseDatabase::class.java)
                .allowMainThreadQueries()
                .build()
            try {
                val dao = database.catalogDao()
                val (seeder, _) = createSeederAndSync(context, database, dao)
                seeder.seedIfOutdated()
                val repository = CatalogRepository(database, dao)

                repository.saveCustomBuild(
                    buildId = "custom-jak-1",
                    weaponId = "jak-12",
                    modeId = "BATTLE_ROYALE",
                    roleId = "CLOSE",
                    patchId = OfficialCatalogSeeder.CURRENT_PATCH_ID,
                    label = "Hajin Breacher",
                    updatedAt = "2026-12-05",
                    slots = listOf(
                        CatalogRepository.CustomBuildSlotInput("APEX", "JAK Barrage", "jak-barrage"),
                        CatalogRepository.CustomBuildSlotInput("MUZZLE", "Tactical Suppressor"),
                    ),
                    measurement = CatalogRepository.CustomBuildMeasurementInput(
                        scenarioId = "3-plates-warzone",
                        damagePressure = 82.0,
                        control = 70.0,
                        handling = 78.0,
                        magazineUptime = 65.0,
                        roleFit = 90.0,
                        confidence = "B",
                        sampleCount = 4,
                        measuredAt = "2026-12-05",
                    ),
                )

                val saved = dao.observeBuilds("BATTLE_ROYALE", OfficialCatalogSeeder.CURRENT_PATCH_ID).first()
                    .filter { it.evidenceType == "USER_CUSTOM" }
                assertEquals(1, saved.size)
                assertEquals("USER_CUSTOM", saved.single().evidenceType)
                assertEquals(2, dao.observeAttachmentsForBuild("custom-jak-1").first().size)
                assertEquals("B", dao.getMeasurements("custom-jak-1", "3-plates-warzone")?.confidence)

                // Edit and clear measurements -> score measurement row must be deleted
                repository.saveCustomBuild(
                    buildId = "custom-jak-1",
                    weaponId = "jak-12",
                    modeId = "BATTLE_ROYALE",
                    roleId = "CLOSE",
                    patchId = OfficialCatalogSeeder.CURRENT_PATCH_ID,
                    label = "Hajin Breacher v2",
                    updatedAt = "2026-12-05",
                    slots = listOf(
                        CatalogRepository.CustomBuildSlotInput("MUZZLE", "Compensator"),
                    ),
                    measurement = null,
                )

                val edited = dao.observeBuilds("BATTLE_ROYALE", OfficialCatalogSeeder.CURRENT_PATCH_ID).first()
                    .single { it.id == "custom-jak-1" }
                assertEquals("Hajin Breacher v2", edited.label)
                assertEquals(1, dao.observeAttachmentsForBuild("custom-jak-1").first().size)
                assertNull(dao.getMeasurements("custom-jak-1", "3-plates-warzone"))

                // Insert an editorial build and ensure deleteCustomBuild only deletes USER_CUSTOM
                dao.upsertBuilds(
                    listOf(
                        WeaponBuildEntity(
                            "editorial-1",
                            "axion",
                            "BATTLE_ROYALE",
                            "LONG_RANGE",
                            OfficialCatalogSeeder.CURRENT_PATCH_ID,
                            "Editorial",
                            "EDITORIAL",
                            "APPROVED",
                            null,
                            "2026-12-05",
                            1,
                        ),
                    ),
                )
                repository.deleteCustomBuild("editorial-1")
                repository.deleteCustomBuild("custom-jak-1")

                val remainingAfterDelete = dao.observeBuilds("BATTLE_ROYALE", OfficialCatalogSeeder.CURRENT_PATCH_ID).first()
                assertTrue(remainingAfterDelete.any { it.id == "editorial-1" })
                assertTrue(remainingAfterDelete.none { it.id == "custom-jak-1" })
            } finally {
                database.close()
            }
        }
    }

    @Test
    fun remoteCatalogSyncPreservesUserCustomBuildsAndAppliesRevocations() {
        runBlocking {
            val context = InstrumentationRegistry.getInstrumentation().targetContext
            val database = Room.inMemoryDatabaseBuilder(context, ZonePulseDatabase::class.java)
                .allowMainThreadQueries()
                .build()
            try {
                val dao = database.catalogDao()
                val kpg = KeyPairGenerator.getInstance("EC").apply {
                    initialize(ECGenParameterSpec("secp256r1"))
                }
                val pair = kpg.generateKeyPair()
                val pubBase64 = Base64.getEncoder().encodeToString(pair.public.encoded)
                val verifier = CatalogSignatureVerifier(listOf(pubBase64))

                val nextVersion = OfficialCatalogSeeder.VERSION + 1
                val seedBytes = context.assets.open(OfficialCatalogSeeder.SEED_ASSET_PATH).use { it.readBytes() }
                val nextCatalogJson = JSONObject(seedBytes.toString(Charsets.UTF_8)).apply {
                    put("catalogVersion", nextVersion)
                    put("updatedAt", "2026-12-06")
                    put("revokedBuildIds", JSONArray(listOf("patriot-xmr-br-official")))
                }.toString().toByteArray(Charsets.UTF_8)

                val sha256Hex = MessageDigest.getInstance("SHA-256")
                    .digest(nextCatalogJson)
                    .joinToString("") { "%02x".format(it) }

                val manifestBase = com.zonepulse.app.data.sync.CatalogManifest(
                    schemaVersion = 1,
                    catalogVersion = nextVersion,
                    patchId = OfficialCatalogSeeder.CURRENT_PATCH_ID,
                    patchLabel = "Season 1 Reloaded",
                    publishedAtUtc = "2026-12-06T10:00:00Z",
                    minAppVersionCode = 1,
                    catalogUrl = "https://zonepulse.example.test/catalog-v$nextVersion.json",
                    catalogSha256 = sha256Hex,
                    signatureAlg = CatalogSignatureVerifier.SIGNATURE_ALG,
                    signature = "",
                    revokedBuildIds = listOf("patriot-xmr-br-official"),
                )
                val sig = Signature.getInstance(CatalogSignatureVerifier.SIGNATURE_ALG).apply {
                    initSign(pair.private)
                    update(verifier.canonicalManifestPayload(manifestBase))
                }
                val signatureBase64 = Base64.getEncoder().encodeToString(sig.sign())
                val manifestJson = JSONObject().apply {
                    put("schemaVersion", 1)
                    put("catalogVersion", nextVersion)
                    put("patchId", OfficialCatalogSeeder.CURRENT_PATCH_ID)
                    put("patchLabel", "Season 1 Reloaded")
                    put("publishedAtUtc", "2026-12-06T10:00:00Z")
                    put("minAppVersionCode", 1)
                    put("catalogUrl", "https://zonepulse.example.test/catalog-v$nextVersion.json")
                    put("catalogSha256", sha256Hex)
                    put("signatureAlg", CatalogSignatureVerifier.SIGNATURE_ALG)
                    put("signature", signatureBase64)
                    put("revokedBuildIds", JSONArray(listOf("patriot-xmr-br-official")))
                }.toString()

                val fakeTransport = object : CatalogTransport {
                    override fun fetchManifest(url: String, etag: String?): ManifestFetchResponse =
                        ManifestFetchResponse.Success(body = manifestJson, etag = "\"v$nextVersion\"")

                    override fun fetchBytes(url: String): ByteArray = nextCatalogJson
                }

                val (seeder, syncRepository) = createSeederAndSync(
                    context = context,
                    database = database,
                    dao = dao,
                    verifier = verifier,
                    transport = fakeTransport,
                    manifestUrl = "https://zonepulse.example.test/manifest.json",
                )
                seeder.seedIfOutdated()

                val repository = CatalogRepository(database, dao)
                repository.saveCustomBuild(
                    buildId = "custom-patriot-keep",
                    weaponId = "patriot-xmr",
                    modeId = "BATTLE_ROYALE",
                    roleId = "LONG_RANGE",
                    patchId = OfficialCatalogSeeder.CURRENT_PATCH_ID,
                    label = "User Custom Patriot",
                    updatedAt = "2026-12-05",
                    slots = listOf(
                        CatalogRepository.CustomBuildSlotInput("OPTIC", "VLK Trimmer", "vlk-trimmer"),
                        CatalogRepository.CustomBuildSlotInput("REAR_GRIP", "User Custom Grip"),
                    ),
                    measurement = CatalogRepository.CustomBuildMeasurementInput(
                        scenarioId = "3-plates-warzone",
                        damagePressure = 84.0,
                        control = 81.0,
                        handling = 74.0,
                        magazineUptime = 79.0,
                        roleFit = 88.0,
                        confidence = "B",
                        sampleCount = 4,
                        measuredAt = "2026-12-05",
                    ),
                )

                val outcome = syncRepository.syncFromRemote()
                assertEquals(CatalogSyncOutcome.Updated(nextVersion, OfficialCatalogSeeder.CURRENT_PATCH_ID), outcome)
                assertEquals(nextVersion, dao.getCatalogVersion())

                val brBuilds = dao.observeBuilds("BATTLE_ROYALE", OfficialCatalogSeeder.CURRENT_PATCH_ID).first()
                assertTrue(brBuilds.any { it.id == "custom-patriot-keep" && it.evidenceType == "USER_CUSTOM" })
                assertEquals(2, dao.observeAttachmentsForBuild("custom-patriot-keep").first().size)
                assertEquals("B", dao.getMeasurements("custom-patriot-keep", "3-plates-warzone")?.confidence)

                // Revoked build and its ranking link must be hidden/removed
                assertTrue(brBuilds.none { it.id == "patriot-xmr-br-official" })
                val brRankings = dao.observeRankings("BATTLE_ROYALE", OfficialCatalogSeeder.CURRENT_PATCH_ID).first()
                assertTrue(brRankings.none { it.primaryBuildId == "patriot-xmr-br-official" })
            } finally {
                database.close()
            }
        }
    }

    @Test
    fun patchChangesOnlyExposeApprovedOrStaleRows() {
        runBlocking {
            val context = InstrumentationRegistry.getInstrumentation().targetContext
            val database = Room.inMemoryDatabaseBuilder(context, ZonePulseDatabase::class.java)
                .allowMainThreadQueries()
                .build()
            try {
                val dao = database.catalogDao()
                dao.upsertWeapons(listOf(WeaponEntity("axion", "Axion", "AR", null, null, 1)))
                dao.upsertPatchChanges(
                    listOf(
                        PatchChangeEntryEntity("approved", "axion", "ALL", "p1", "Patch 1", "2026-12-02", "BUFF", "Range up", null, "APPROVED", 1),
                        PatchChangeEntryEntity("stale", "axion", "ALL", "p0", "Patch 0", "2026-11-20", "ADJUSTMENT", "Old", null, "STALE", 1),
                        PatchChangeEntryEntity("draft", "axion", "ALL", "p2", "Patch 2", "2026-12-05", "NERF", "Draft", null, "DRAFT", 1),
                        PatchChangeEntryEntity("revoked", "axion", "ALL", "p1", "Patch 1", "2026-12-02", "NERF", "Revoked", null, "REVOKED", 1),
                    ),
                )

                assertEquals(
                    listOf("approved", "stale"),
                    dao.observePatchChanges().first().map { it.id },
                )
            } finally {
                database.close()
            }
        }
    }

    @Test
    fun catalogSyncPreferencesStartsNotSeededAndSeederRepairsEmptyWeaponCatalog() {
        runBlocking {
            val context = InstrumentationRegistry.getInstrumentation().targetContext
            context.getSharedPreferences("zonepulse_catalog_sync", Context.MODE_PRIVATE)
                .edit()
                .clear()
                .commit()

            val preferences = CatalogSyncPreferences(context)
            assertEquals(CatalogSyncStatus.NOT_SEEDED, preferences.syncState.value.status)

            val database = Room.inMemoryDatabaseBuilder(context, ZonePulseDatabase::class.java)
                .allowMainThreadQueries()
                .build()
            try {
                val dao = database.catalogDao()
                // Simulate corrupted/incomplete state: catalog_state has current version, but 0 weapons.
                dao.setCatalogState(
                    CatalogStateEntity(
                        version = OfficialCatalogSeeder.VERSION,
                        patchId = OfficialCatalogSeeder.CURRENT_PATCH_ID,
                        patchLabel = "Season 1 Reloaded",
                        updatedAt = "2026-12-05",
                    ),
                )
                assertEquals(0, dao.getWeaponCount())

                val (seeder, _) = createSeederAndSync(context, database, dao)
                val bootstrapState = seeder.seedWithAutoRetry()

                assertTrue(bootstrapState is CatalogBootstrapState.Ready)
                assertEquals(14, dao.getWeaponCount())
                assertEquals(OfficialCatalogSeeder.VERSION, dao.getCatalogVersion())
            } finally {
                database.close()
            }
        }
    }

    @Test
    fun supabaseCatalogSyncRepositoryIsolatesBadRowsAgainstRealRoomDatabase() {
        runBlocking {
            val context = InstrumentationRegistry.getInstrumentation().targetContext
            val database = Room.inMemoryDatabaseBuilder(context, ZonePulseDatabase::class.java)
                .allowMainThreadQueries()
                .build()
            try {
                val dao = database.catalogDao()
                val knowledgeDao = database.knowledgeDao()
                val (seeder, _) = createSeederAndSync(context, database, dao)
                val initialState = seeder.seedWithAutoRetry()
                assertTrue(initialState is CatalogBootstrapState.Ready)

                val repository = CatalogRepository(database, dao)
                repository.saveCustomBuild(
                    buildId = "custom-axion-keep",
                    weaponId = "axion",
                    modeId = "BATTLE_ROYALE",
                    roleId = "LONG_RANGE",
                    patchId = OfficialCatalogSeeder.CURRENT_PATCH_ID,
                    label = "User Custom Axion",
                    updatedAt = "2026-12-05",
                    slots = listOf(CatalogRepository.CustomBuildSlotInput("MUZZLE", "Tactical Suppressor")),
                    measurement = null,
                )

                val roomStore = object : PublicCatalogSyncStore {
                    override val isConfigured: Boolean = true
                    override suspend fun loadPublicCatalogRows(table: PublicCatalogTable) =
                        when (table) {
                            PublicCatalogTable.MAP_POIS -> emptyList()
                            PublicCatalogTable.META_LOADOUTS -> listOf(
                                Json.parseToJsonElement(
                                    """{"id":"cloud-valid-1","weapon_id":"axion","mode_id":"BR","label":"Cloud Axion Valid"}""",
                                ) as kotlinx.serialization.json.JsonObject,
                                Json.parseToJsonElement(
                                    """{"id":"cloud-invalid-1","weapon_id":"axion","mode_id":"RESURGENCE","label":"Rejected Resurgence"}""",
                                ) as kotlinx.serialization.json.JsonObject,
                                Json.parseToJsonElement(
                                    """{"id":"custom-axion-keep","weapon_id":"axion","mode_id":"BR","label":"Overwrite Attempt"}""",
                                ) as kotlinx.serialization.json.JsonObject,
                                Json.parseToJsonElement(
                                    """{"id":"cloud-valid-2","weapon_id":"ppsh-41","mode_id":"DMZ","label":"Cloud DMZ Valid"}""",
                                ) as kotlinx.serialization.json.JsonObject,
                            )
                        }
                    override suspend fun <T> withTransaction(block: suspend () -> T): T =
                        database.withTransaction { block() }
                    override suspend fun getAllMaps(): List<GameMapEntity> = dao.getAllMaps()
                    override suspend fun getCatalogState(): CatalogStateEntity? = dao.getCatalogState()
                    override suspend fun getCatalogVersion(): Int? = dao.getCatalogVersion()
                    override suspend fun getLocalObservationPoiIds(): List<String> =
                        knowledgeDao.getLocalObservationPoiIds()
                    override suspend fun getCommunityCuratedPoiIds(): List<String> =
                        knowledgeDao.getCommunityCuratedPoiIds()
                    override suspend fun upsertPois(pois: List<PoiEntity>) = knowledgeDao.upsertPois(pois)
                    override suspend fun upsertBunkerIntel(intel: List<BunkerIntelEntity>) =
                        knowledgeDao.upsertBunkerIntel(intel)
                    override suspend fun getBuild(buildId: String): WeaponBuildEntity? = dao.getBuild(buildId)
                    override suspend fun getWeaponById(weaponId: String): WeaponEntity? =
                        dao.getWeaponById(weaponId)
                    override suspend fun getWeaponAttachmentById(attachmentId: String): WeaponAttachmentEntity? =
                        dao.getWeaponAttachmentById(attachmentId)
                    override suspend fun getWeaponAttachmentByNameAndSlot(
                        name: String,
                        slotId: String,
                    ): WeaponAttachmentEntity? = dao.getWeaponAttachmentByNameAndSlot(name, slotId)
                    override suspend fun getWeaponAttachmentByName(name: String): WeaponAttachmentEntity? =
                        dao.getWeaponAttachmentByName(name)
                    override suspend fun upsertBuilds(builds: List<WeaponBuildEntity>) =
                        dao.upsertBuilds(builds)
                    override suspend fun clearBuildAttachments(buildId: String) =
                        dao.clearBuildAttachments(buildId)
                    override suspend fun upsertBuildAttachments(attachments: List<WeaponBuildAttachmentEntity>) =
                        dao.upsertBuildAttachments(attachments)
                }

                val syncRepo = SupabaseCatalogSyncRepository(
                    store = roomStore,
                    mapper = PublicCatalogRowMapper(),
                    logInfo = {},
                    logWarn = { _, _ -> },
                )
                val outcome = syncRepo.syncPublicTables()

                assertEquals(2, outcome.metaLoadoutsImported)
                assertEquals(2, outcome.metaLoadoutsSkipped)
                assertEquals("Cloud Axion Valid", dao.getBuild("cloud-valid-1")?.label)
                assertEquals("Cloud DMZ Valid", dao.getBuild("cloud-valid-2")?.label)
                assertNull(dao.getBuild("cloud-invalid-1"))
                assertEquals("User Custom Axion", dao.getBuild("custom-axion-keep")?.label)
                assertEquals("USER_CUSTOM", dao.getBuild("custom-axion-keep")?.evidenceType)
            } finally {
                database.close()
            }
        }
    }

    private fun createSeederAndSync(
        context: Context,
        database: ZonePulseDatabase,
        dao: GameCatalogDao,
        verifier: CatalogSignatureVerifier = CatalogSignatureVerifier(),
        transport: CatalogTransport = object : CatalogTransport {
            override fun fetchManifest(url: String, etag: String?): ManifestFetchResponse =
                ManifestFetchResponse.HttpError(404)

            override fun fetchBytes(url: String): ByteArray = ByteArray(0)
        },
        manifestUrl: String = "",
    ): Pair<OfficialCatalogSeeder, CatalogSyncRepository> {
        val stateStore = object : CatalogSyncStateStore {
            private var etag: String? = null
            private val _state = MutableStateFlow(
                CatalogSyncSnapshot(CatalogSyncStatus.SEEDED, 0, 0L, 0L, null),
            )
            override val syncState: StateFlow<CatalogSyncSnapshot> = _state
            override fun getEtag(): String? = etag
            override fun saveEtag(etag: String?) {
                this.etag = etag
            }
            override fun getLastAttemptEpochMs(): Long = _state.value.lastAttemptEpochMs
            override fun updateSnapshot(
                status: CatalogSyncStatus,
                catalogVersion: Int,
                attemptEpochMs: Long,
                successEpochMs: Long?,
                errorCode: String?,
            ) {
                _state.value = CatalogSyncSnapshot(
                    status = status,
                    catalogVersion = if (catalogVersion > 0) catalogVersion else _state.value.catalogVersion,
                    lastAttemptEpochMs = attemptEpochMs,
                    lastSuccessEpochMs = successEpochMs ?: _state.value.lastSuccessEpochMs,
                    errorCode = errorCode,
                )
            }
        }
        val syncRepository = CatalogSyncRepository(
            database = database,
            dao = dao,
            parser = CatalogPayloadParser(),
            verifier = verifier,
            transport = transport,
            stateStore = stateStore,
            clock = object : ClockProvider {
                override fun nowEpochMs(): Long = 1_700_000_000_000L
            },
            config = CatalogSyncConfig(manifestUrl = manifestUrl, appVersionCode = 1),
        )
        return OfficialCatalogSeeder(context, dao, syncRepository) to syncRepository
    }
}
