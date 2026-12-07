package com.zonepulse.app.data

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.json.JSONObject

@RunWith(AndroidJUnit4::class)
class ZonePulseDatabaseMigrationTest {
    @Test
    fun versionOneDataSurvivesCatalogMigration() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        context.deleteDatabase(TEST_DB)
        try {
            VersionOneDatabase(context).writableDatabase.apply {
                execSQL("INSERT INTO content_sources VALUES ('official', 'https://example.test/patch', 'Official', '2026-12-05')")
                execSQL("INSERT INTO catalog_state VALUES ('official_catalog', 1)")
                execSQL("INSERT INTO game_maps VALUES ('map-a', 'Map A', 'BATTLE_ROYALE', 'Verified map', 'official', 1)")
                execSQL("INSERT INTO apex_attachments VALUES ('apex-a', 'Apex A', 'Weapon A', 'Effect', 'LIVE', '', 'official', 1)")
                execSQL("INSERT INTO meta_score_measurements VALUES ('legacy-build', 'br', 1.0, 2.0, 3.0, 4.0, 5.0, 'HIGH', 3, 'official', '2026-12-05')")
                close()
            }

            val database = Room.databaseBuilder(context, ZonePulseDatabase::class.java, TEST_DB).build()
            try {
                val migrated = database.openHelper.writableDatabase
                assertCount(migrated, "content_sources", "id = 'official'", 1)
                assertCount(migrated, "catalog_state", "id = 'official_catalog' AND version = 1", 1)
                assertCount(migrated, "game_maps", "id = 'map-a'", 1)
                assertCount(migrated, "apex_attachments", "id = 'apex-a'", 1)
                assertCount(migrated, "meta_score_measurements", "buildId = 'legacy-build' AND sampleCount = 3", 1)
                migrated.query("SELECT count(*) FROM sqlite_master WHERE type = 'table' AND name IN ('weapons', 'weapon_builds', 'weapon_attachments', 'weapon_attachment_compatibility', 'weapon_build_attachments', 'patch_changes')").use {
                    assertTrue(it.moveToFirst())
                    assertEquals(6, it.getInt(0))
                }
                    migrated.query("PRAGMA table_info(weapon_attachments)").use { columns ->
                        var foundBlockedSlots = false
                        while (columns.moveToNext()) {
                            if (columns.getString(columns.getColumnIndexOrThrow("name")) == "blockedSlots") {
                                foundBlockedSlots = columns.getString(columns.getColumnIndexOrThrow("dflt_value")) == "''"
                            }
                        }
                        assertTrue(foundBlockedSlots)
                    }
            } finally {
                database.close()
            }
        } finally {
            context.deleteDatabase(TEST_DB)
        }
    }

    @Test
    fun versionTwoWeaponDataSurvivesApexSlotMigration() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val testAssetsContext = InstrumentationRegistry.getInstrumentation().context
        context.deleteDatabase(TEST_DB_V2)
        try {
            VersionTwoDatabase(context, testAssetsContext).writableDatabase.apply {
                execSQL("INSERT INTO weapons VALUES ('rifle', 'Rifle', 'AR', NULL, NULL, 1)")
                execSQL("INSERT INTO weapon_attachments VALUES ('apex', 'Apex Kit', 'APEX', 'Conversion', 'LIVE', NULL, 2)")
                execSQL("INSERT INTO weapon_attachment_compatibility VALUES ('rifle', 'apex', NULL)")
                execSQL("INSERT INTO weapon_builds VALUES ('build', 'rifle', 'BATTLE_ROYALE', 'LONG_RANGE', 'patch-a', 'Build', 'EDITORIAL', 'APPROVED', NULL, NULL, 2)")
                execSQL("INSERT INTO weapon_build_attachments VALUES ('build', 'APEX', 'apex', 0)")
                close()
            }

            val database = Room.databaseBuilder(context, ZonePulseDatabase::class.java, TEST_DB_V2).build()
            try {
                val dao = database.catalogDao()
                runBlocking {
                    assertEquals("", dao.observeWeaponAttachments().first().single().blockedSlots)
                    assertEquals("apex", dao.observeCompatibility("rifle").first().single().attachmentId)
                    assertEquals("apex", dao.observeAttachmentsForBuild("build").first().single().attachmentId)
                }
            } finally {
                database.close()
            }
        } finally {
            context.deleteDatabase(TEST_DB_V2)
        }
    }

    @Test
    fun versionThreeDataSurvivesPatchChangesMigration() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val testAssetsContext = InstrumentationRegistry.getInstrumentation().context
        context.deleteDatabase(TEST_DB_V3)
        try {
            SchemaAssetDatabase(context, testAssetsContext, 3, SCHEMA_V3_ASSET).writableDatabase.apply {
                execSQL("INSERT INTO content_sources VALUES ('s1r', 'https://example.test/s1r', 'Call of Duty', '2026-12-05')")
                execSQL("INSERT INTO weapons VALUES ('axion', 'Axion', 'AR', NULL, 's1r', 2)")
                execSQL("INSERT INTO weapon_attachments VALUES ('jak-barrage', 'JAK Barrage', 'APEX', 'Explosive', 'IN_SEASON_LOCKED', 's1r', 2, 'LASER')")
                close()
            }

            val database = Room.databaseBuilder(context, ZonePulseDatabase::class.java, TEST_DB_V3).build()
            try {
                val dao = database.catalogDao()
                runBlocking {
                    assertEquals("Axion", dao.observeWeapons().first().single().name)
                    assertEquals("LASER", dao.observeWeaponAttachments().first().single().blockedSlots)
                    assertEquals(0, dao.observePatchChanges().first().size)
                }
            } finally {
                database.close()
            }
        } finally {
            context.deleteDatabase(TEST_DB_V3)
        }
    }

    @Test
    fun versionFourDataSurvivesRankingsAndBuildTierMigration() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val testAssetsContext = InstrumentationRegistry.getInstrumentation().context
        context.deleteDatabase(TEST_DB_V4)
        try {
            SchemaAssetDatabase(context, testAssetsContext, 4, SCHEMA_V4_ASSET, TEST_DB_V4).writableDatabase.apply {
                execSQL("INSERT INTO content_sources VALUES ('s1r', 'https://example.test/s1r', 'Call of Duty', '2026-12-05')")
                execSQL("INSERT INTO catalog_state VALUES ('official_catalog', 3)")
                execSQL("INSERT INTO weapons VALUES ('axion', 'Axion', 'AR', NULL, 's1r', 3)")
                execSQL("INSERT INTO weapon_builds VALUES ('custom-axion', 'axion', 'BATTLE_ROYALE', 'LONG_RANGE', 'season-1-reloaded', 'My Axion', 'USER_CUSTOM', 'APPROVED', NULL, '2026-12-05', 3)")
                close()
            }

            val database = Room.databaseBuilder(context, ZonePulseDatabase::class.java, TEST_DB_V4).build()
            try {
                val dao = database.catalogDao()
                runBlocking {
                    val state = dao.observeCatalogState().first()
                    assertEquals(3, state?.version)
                    assertEquals("season-1-reloaded", state?.patchId)
                    assertEquals("Season 1 Reloaded", state?.patchLabel)

                    val build = dao.observeBuilds("BATTLE_ROYALE", "season-1-reloaded").first().single()
                    assertEquals("My Axion", build.label)
                    assertEquals("EDITORIAL", build.recommendationTier)
                    assertEquals("", build.focusLabel)
                    assertEquals("", build.rationale)
                    assertEquals(0, dao.observeRankings("BATTLE_ROYALE", "season-1-reloaded").first().size)
                }
            } finally {
                database.close()
            }
        } finally {
            context.deleteDatabase(TEST_DB_V4)
        }
    }

    @Test
    fun versionFiveDataSurvivesKnowledgeEngineMigration() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val testAssetsContext = InstrumentationRegistry.getInstrumentation().context
        context.deleteDatabase(TEST_DB_V5)
        try {
            SchemaAssetDatabase(context, testAssetsContext, 5, SCHEMA_V5_ASSET, TEST_DB_V5).writableDatabase.apply {
                execSQL("INSERT INTO content_sources VALUES ('s1r', 'https://example.test/s1r', 'Call of Duty', '2026-12-05')")
                execSQL("INSERT INTO catalog_state VALUES ('official_catalog', 4, 'season-1-reloaded', 'Season 1 Reloaded', '2026-12-05')")
                execSQL("INSERT INTO game_maps VALUES ('area-99', 'Area 99', 'RESURGENCE', 'Verified map', 's1r', 4)")
                execSQL("INSERT INTO weapons VALUES ('axion', 'Axion', 'AR', NULL, 's1r', 4)")
                execSQL("INSERT INTO weapon_builds VALUES ('custom-axion', 'axion', 'RESURGENCE', 'LONG_RANGE', 'season-1-reloaded', 'My Axion', 'USER_CUSTOM', 'APPROVED', NULL, '2026-12-05', 4, 'EDITORIAL', 'Custom', 'Kept across migration')")
                execSQL("INSERT INTO meta_rankings VALUES ('RESURGENCE', 'ALL', 1, 'axion', 'custom-axion', 'season-1-reloaded', 'TOP', 'S', 's1r', '2026-12-05', 'APPROVED', 4)")
                execSQL("INSERT INTO patch_changes VALUES ('pc-1', 'axion', 'ALL', 'season-1-reloaded', 'Season 1 Reloaded', '2026-12-05', 'BUFF', 'Damage range up', 's1r', 'APPROVED', 4)")
                close()
            }

            val database = Room.databaseBuilder(context, ZonePulseDatabase::class.java, TEST_DB_V5).build()
            try {
                val migrated = database.openHelper.writableDatabase
                migrated.query("SELECT count(*) FROM sqlite_master WHERE type = 'table' AND name IN ('pois', 'bunker_intel', 'recognition_aliases')").use {
                    assertTrue(it.moveToFirst())
                    assertEquals(3, it.getInt(0))
                }
                assertCount(migrated, "pois", "1 = 1", 0)
                assertCount(migrated, "bunker_intel", "1 = 1", 0)
                assertCount(migrated, "recognition_aliases", "1 = 1", 0)

                val dao = database.catalogDao()
                val knowledgeDao = database.knowledgeDao()
                runBlocking {
                    val state = dao.observeCatalogState().first()
                    assertEquals(4, state?.version)
                    assertEquals("season-1-reloaded", state?.patchId)
                    assertEquals("Area 99", dao.observeMaps().first().single().name)
                    assertEquals("My Axion", dao.observeBuilds("RESURGENCE", "season-1-reloaded").first().single().label)
                    assertEquals(1, dao.observeRankings("RESURGENCE", "season-1-reloaded").first().size)
                    assertEquals(1, dao.observePatchChanges().first().size)
                    assertEquals(0, knowledgeDao.observePoisForMapAndMode("area-99", "RESURGENCE").first().size)
                }
            } finally {
                database.close()
            }
        } finally {
            context.deleteDatabase(TEST_DB_V5)
        }
    }

    private fun assertCount(
        database: androidx.sqlite.db.SupportSQLiteDatabase,
        table: String,
        whereClause: String,
        expected: Int,
    ) {
        database.query("SELECT count(*) FROM $table WHERE $whereClause").use {
            assertTrue(it.moveToFirst())
            assertEquals(expected, it.getInt(0))
        }
    }

    @Test
    fun versionSixDataSurvivesMapZoneAndAvailabilityMigration() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val testAssetsContext = InstrumentationRegistry.getInstrumentation().context
        context.deleteDatabase(TEST_DB_V6)
        try {
            SchemaAssetDatabase(context, testAssetsContext, 6, SCHEMA_V6_ASSET, TEST_DB_V6).writableDatabase.apply {
                execSQL("INSERT INTO content_sources VALUES ('s1r', 'https://example.test/s1r', 'Call of Duty', '2026-12-05')")
                execSQL("INSERT INTO catalog_state VALUES ('official_catalog', 5, 'season-1-reloaded', 'Season 1 Reloaded', '2026-12-05')")
                execSQL("INSERT INTO game_maps VALUES ('hajin-dmz', 'Hajin', 'DMZ', 'DMZ Map', 's1r', 5)")
                execSQL("INSERT INTO weapons VALUES ('axion', 'Axion', 'AR', NULL, 's1r', 5)")
                execSQL("INSERT INTO weapon_builds VALUES ('custom-axion', 'axion', 'DMZ', 'LONG_RANGE', 'season-1-reloaded', 'My Axion', 'USER_CUSTOM', 'APPROVED', NULL, '2026-12-05', 5, 'EDITORIAL', 'Custom', 'Kept across migration')")
                execSQL("INSERT INTO pois VALUES ('poi-bunker-1', 'hajin-dmz', 'DMZ', 'Bunker 1', 'BUNKER', 'D4', 0.42, 0.51, 's1r', 'VERIFIED', 'OFFICIAL', 'season-1-reloaded', 5)")
                execSQL("INSERT INTO bunker_intel VALUES ('intel-1', 'poi-bunker-1', 'STATIC_CODE', '1234', 'Use keypad', 'season-1-reloaded', 'STATIC', 's1r', 'A', 'VERIFIED', 'OFFICIAL', '2026-12-05', 5)")
                execSQL("INSERT INTO recognition_aliases VALUES ('alias-1', 'Bunker 1', 'B1', 'poi-bunker-1', 'POI', 'OCR_TEXT', 'all', 'OFFICIAL', 'VERIFIED', 's1r', 5)")
                close()
            }

            val database = Room.databaseBuilder(context, ZonePulseDatabase::class.java, TEST_DB_V6).build()
            try {
                val migrated = database.openHelper.writableDatabase
                migrated.query("SELECT count(*) FROM sqlite_master WHERE type = 'table' AND name = 'map_zones'").use {
                    assertTrue(it.moveToFirst())
                    assertEquals(1, it.getInt(0))
                }
                assertCount(migrated, "map_zones", "1 = 1", 0)
                assertCount(migrated, "game_maps", "id = 'hajin-dmz' AND availabilityStatus = 'ACTIVE'", 1)
                assertCount(migrated, "pois", "id = 'poi-bunker-1' AND layerId = 'surface' AND subCategory = '' AND notes = '' AND updatedAt = ''", 1)
                assertCount(migrated, "bunker_intel", "id = 'intel-1'", 1)
                assertCount(migrated, "recognition_aliases", "id = 'alias-1'", 1)
                assertCount(migrated, "weapon_builds", "id = 'custom-axion'", 1)

                val catalogDao = database.catalogDao()
                val knowledgeDao = database.knowledgeDao()
                runBlocking {
                    assertEquals("ACTIVE", catalogDao.getMapById("hajin-dmz")?.availabilityStatus)
                    assertEquals(1, catalogDao.observeMaps().first().size)
                    val poi = knowledgeDao.getPoiById("poi-bunker-1")!!
                    assertEquals("surface", poi.layerId)

                    knowledgeDao.upsertMapZone(
                        MapZoneEntity(
                            id = "zone-migrated",
                            mapId = "hajin-dmz",
                            modeId = "DMZ",
                            layerId = "surface",
                            name = "Radiation Zone",
                            zoneType = "GAS_RADIATION",
                            shapeType = "CIRCLE",
                            geometryJson = """{"cx":0.5,"cy":0.5,"radius":0.15}""",
                            centerX = 0.5,
                            centerY = 0.5,
                            radius = 0.15,
                            colorToken = "amber",
                            notes = "",
                            sourceId = "s1r",
                            verificationStatus = "VERIFIED",
                            dataOrigin = "OFFICIAL",
                            patchId = "season-1-reloaded",
                            updatedAt = "2026-12-05",
                            dataVersion = 6,
                        ),
                    )
                    assertEquals(1, knowledgeDao.observeMapZonesForMapAndMode("hajin-dmz", "DMZ").first().size)
                }
            } finally {
                database.close()
            }
        } finally {
            context.deleteDatabase(TEST_DB_V6)
        }
    }

    private class VersionOneDatabase(context: Context) : SQLiteOpenHelper(context, TEST_DB, null, 1) {
        override fun onCreate(db: SQLiteDatabase) {
            db.execSQL("CREATE TABLE content_sources (id TEXT NOT NULL, url TEXT NOT NULL, publisher TEXT NOT NULL, checkedAt TEXT NOT NULL, PRIMARY KEY(id))")
            db.execSQL("CREATE INDEX index_content_sources_url ON content_sources(url)")
            db.execSQL("CREATE TABLE catalog_state (id TEXT NOT NULL, version INTEGER NOT NULL, PRIMARY KEY(id))")
            db.execSQL("CREATE TABLE game_maps (id TEXT NOT NULL, name TEXT NOT NULL, modeId TEXT NOT NULL, description TEXT NOT NULL, sourceId TEXT NOT NULL, dataVersion INTEGER NOT NULL, PRIMARY KEY(id), FOREIGN KEY(sourceId) REFERENCES content_sources(id) ON UPDATE NO ACTION ON DELETE RESTRICT)")
            db.execSQL("CREATE INDEX index_game_maps_modeId ON game_maps(modeId)")
            db.execSQL("CREATE INDEX index_game_maps_sourceId ON game_maps(sourceId)")
            db.execSQL("CREATE TABLE apex_attachments (id TEXT NOT NULL, name TEXT NOT NULL, weapon TEXT NOT NULL, effect TEXT NOT NULL, availability TEXT NOT NULL, blockedSlots TEXT NOT NULL, sourceId TEXT NOT NULL, dataVersion INTEGER NOT NULL, PRIMARY KEY(id), FOREIGN KEY(sourceId) REFERENCES content_sources(id) ON UPDATE NO ACTION ON DELETE RESTRICT)")
            db.execSQL("CREATE INDEX index_apex_attachments_weapon ON apex_attachments(weapon)")
            db.execSQL("CREATE INDEX index_apex_attachments_sourceId ON apex_attachments(sourceId)")
            db.execSQL("CREATE TABLE meta_score_measurements (buildId TEXT NOT NULL, scenarioId TEXT NOT NULL, damagePressure REAL, control REAL, handling REAL, magazineUptime REAL, roleFit REAL, confidence TEXT, sampleCount INTEGER NOT NULL, sourceId TEXT, measuredAt TEXT, PRIMARY KEY(buildId, scenarioId))")
        }

        override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) =
            error("The test fixture only creates schema version 1")
    }

    private class VersionTwoDatabase(
        context: Context,
        testAssetsContext: Context,
    ) : SchemaAssetDatabase(context, testAssetsContext, 2, SCHEMA_V2_ASSET)

    private open class SchemaAssetDatabase(
        context: Context,
        private val testAssetsContext: Context,
        version: Int,
        private val schemaAsset: String,
        dbName: String = if (version == 2) TEST_DB_V2 else TEST_DB_V3,
    ) : SQLiteOpenHelper(context, dbName, null, version) {
        override fun onCreate(db: SQLiteDatabase) {
            val schema = testAssetsContext.assets.open(schemaAsset).bufferedReader().use { it.readText() }
            val database = JSONObject(schema).getJSONObject("database")
            val entities = database.getJSONArray("entities")
            for (index in 0 until entities.length()) {
                val entity = entities.getJSONObject(index)
                val tableName = entity.getString("tableName")
                db.execSQL(entity.getString("createSql").replace("\${TABLE_NAME}", tableName))
                val indices = entity.optJSONArray("indices")
                if (indices != null) {
                    for (indexInEntity in 0 until indices.length()) {
                        db.execSQL(indices.getJSONObject(indexInEntity).getString("createSql").replace("\${TABLE_NAME}", tableName))
                    }
                }
            }
            val setupQueries = database.getJSONArray("setupQueries")
            for (index in 0 until setupQueries.length()) {
                db.execSQL(setupQueries.getString(index))
            }
        }

        override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) =
            error("The test fixture only creates a single historical schema version")
    }

    private companion object {
        const val TEST_DB = "zonepulse-migration-test"
        const val TEST_DB_V2 = "zonepulse-migration-v2-test"
        const val TEST_DB_V3 = "zonepulse-migration-v3-test"
        const val TEST_DB_V4 = "zonepulse-migration-v4-test"
        const val TEST_DB_V5 = "zonepulse-migration-v5-test"
        const val TEST_DB_V6 = "zonepulse-migration-v6-test"
        const val SCHEMA_V2_ASSET = "com.zonepulse.app.data.ZonePulseDatabase/2.json"
        const val SCHEMA_V3_ASSET = "com.zonepulse.app.data.ZonePulseDatabase/3.json"
        const val SCHEMA_V4_ASSET = "com.zonepulse.app.data.ZonePulseDatabase/4.json"
        const val SCHEMA_V5_ASSET = "com.zonepulse.app.data.ZonePulseDatabase/5.json"
        const val SCHEMA_V6_ASSET = "com.zonepulse.app.data.ZonePulseDatabase/6.json"
    }
}
