package com.zonepulse.app.data.knowledge

import android.content.Context
import android.database.sqlite.SQLiteConstraintException
import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.zonepulse.app.data.BunkerIntelEntity
import com.zonepulse.app.data.ContentSourceEntity
import com.zonepulse.app.data.GameMapEntity
import com.zonepulse.app.data.MapZoneEntity
import com.zonepulse.app.data.OfficialCatalogSeeder
import com.zonepulse.app.data.PoiEntity
import com.zonepulse.app.data.RecognitionAliasEntity
import com.zonepulse.app.data.ZonePulseDatabase
import com.zonepulse.app.data.sync.CatalogManifest
import com.zonepulse.app.data.sync.CatalogPayloadParser
import com.zonepulse.app.data.sync.CatalogSignatureVerifier
import com.zonepulse.app.data.sync.CatalogSyncConfig
import com.zonepulse.app.data.sync.CatalogSyncOutcome
import com.zonepulse.app.data.sync.CatalogSyncRepository
import com.zonepulse.app.data.sync.CatalogSyncSnapshot
import com.zonepulse.app.data.sync.CatalogSyncStateStore
import com.zonepulse.app.data.sync.CatalogSyncStatus
import com.zonepulse.app.data.sync.CatalogTransport
import com.zonepulse.app.data.sync.ClockProvider
import com.zonepulse.app.data.sync.ManifestFetchResponse
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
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
class KnowledgeEngineInstrumentationTest {

    @Test
    fun poisAreStoredFilteredByMapAndModeAndPreserveNullCoordinates() {
        runBlocking {
            val context = InstrumentationRegistry.getInstrumentation().targetContext
            val db = createInMemoryDb(context)
            try {
                val catalogDao = db.catalogDao()
                val knowledgeDao = db.knowledgeDao()
                val repo = RoomKnowledgeRepository(knowledgeDao, catalogDao)

                catalogDao.upsertSources(listOf(ContentSourceEntity("src-1", "https://example.test/src", "Official", "2026-12-05")))
                catalogDao.insertMaps(
                    listOf(
                        GameMapEntity("urzikstan", "Urzikstan", "BATTLE_ROYALE", "BR Map", "src-1", 6),
                        GameMapEntity("al-mazrah-dmz", "Al Mazrah", "DMZ", "DMZ Map", "src-1", 6),
                    ),
                )

                knowledgeDao.upsertPois(
                    listOf(
                        PoiEntity("poi-br-1", "urzikstan", "BATTLE_ROYALE", "Test Bunker 01", "BUNKER", "C2", 0.35, 0.48, "src-1", "VERIFIED", "OFFICIAL", "season-1-reloaded", 6),
                        PoiEntity("poi-br-2", "urzikstan", "BATTLE_ROYALE", "Unplaced Secret Room", "SECRET_ROOM", "F6", null, null, "src-1", "VERIFIED", "OFFICIAL", "season-1-reloaded", 6),
                        PoiEntity("poi-dmz-1", "al-mazrah-dmz", "DMZ", "DMZ Locked Space", "KEYCARD_DOOR", "D5", null, null, "src-1", "VERIFIED", "OFFICIAL", "season-1-reloaded", 6),
                    ),
                )

                val brPois = repo.observePois("urzikstan", "BATTLE_ROYALE").first()
                assertEquals(2, brPois.size)
                assertTrue(brPois.all { it.modeId == "BATTLE_ROYALE" && it.isOfficialVerified })
                val placed = brPois.single { it.id == "poi-br-1" }
                assertTrue(placed.hasCoordinates)
                assertEquals(0.35, placed.normalizedX!!, 0.0001)
                assertEquals("Official", placed.sourcePublisher)

                val unplaced = brPois.single { it.id == "poi-br-2" }
                assertFalse(unplaced.hasCoordinates)
                assertNull(unplaced.normalizedX)
                assertNull(unplaced.normalizedY)

                val dmzPois = repo.observePois("al-mazrah-dmz", "DMZ").first()
                assertEquals(listOf("poi-dmz-1"), dmzPois.map { it.id })
            } finally {
                db.close()
            }
        }
    }

    @Test
    fun bunkerIntelLinksToPoiAndEnforcesForeignKey() {
        runBlocking {
            val context = InstrumentationRegistry.getInstrumentation().targetContext
            val db = createInMemoryDb(context)
            try {
                val catalogDao = db.catalogDao()
                val knowledgeDao = db.knowledgeDao()
                val repo = RoomKnowledgeRepository(knowledgeDao, catalogDao)

                catalogDao.upsertSources(listOf(ContentSourceEntity("src-1", "https://example.test/src", "Official", "2026-12-05")))
                catalogDao.insertMaps(listOf(GameMapEntity("urzikstan", "Urzikstan", "BATTLE_ROYALE", "BR Map", "src-1", 6)))
                knowledgeDao.upsertPois(
                    listOf(
                        PoiEntity("poi-bunker", "urzikstan", "BATTLE_ROYALE", "Bunker North", "BUNKER", "D2", 0.5, 0.2, "src-1", "VERIFIED", "OFFICIAL", "season-1-reloaded", 6),
                        PoiEntity("poi-landmark", "urzikstan", "BATTLE_ROYALE", "Tower", "LANDMARK", "E4", 0.6, 0.5, "src-1", "VERIFIED", "OFFICIAL", "season-1-reloaded", 6),
                    ),
                )
                knowledgeDao.upsertBunkerIntel(
                    listOf(
                        BunkerIntelEntity("intel-1", "poi-bunker", "STATIC_CODE", "1111", "Keypad left of gate", "season-1-reloaded", "STATIC", "src-1", "A", "VERIFIED", "OFFICIAL", "2026-12-05", 6),
                    ),
                )

                val mapBunkers = repo.observeBunkerIntelForMap("urzikstan", "BATTLE_ROYALE", "season-1-reloaded").first()
                assertEquals(1, mapBunkers.size)
                assertEquals("poi-bunker", mapBunkers.single().poi.id)
                assertEquals("1111", mapBunkers.single().intel.officialVerified.single().accessCode)

                assertThrows(SQLiteConstraintException::class.java) {
                    runBlocking {
                        knowledgeDao.upsertSingleBunkerIntel(
                            BunkerIntelEntity("orphan", "missing-poi", "STATIC_CODE", "9999", "Bad", "season-1-reloaded", "STATIC", null, "A", "VERIFIED", "OFFICIAL", "2026-12-05", 6),
                        )
                    }
                }
            } finally {
                db.close()
            }
        }
    }

    @Test
    fun validityScopesDistinguishStaticSeasonalAndDynamicCodes() {
        runBlocking {
            val context = InstrumentationRegistry.getInstrumentation().targetContext
            val db = createInMemoryDb(context)
            try {
                val catalogDao = db.catalogDao()
                val knowledgeDao = db.knowledgeDao()
                val repo = RoomKnowledgeRepository(knowledgeDao, catalogDao)

                catalogDao.upsertSources(listOf(ContentSourceEntity("src-1", "https://example.test/src", "Official", "2026-12-05")))
                catalogDao.insertMaps(listOf(GameMapEntity("urzikstan", "Urzikstan", "BATTLE_ROYALE", "BR Map", "src-1", 6)))
                knowledgeDao.upsertPois(
                    listOf(
                        PoiEntity("poi-1", "urzikstan", "BATTLE_ROYALE", "Bunker Test", "BUNKER", "C3", null, null, "src-1", "VERIFIED", "OFFICIAL", "season-1-reloaded", 6),
                    ),
                )
                knowledgeDao.upsertBunkerIntel(
                    listOf(
                        BunkerIntelEntity("intel-static", "poi-1", "STATIC_CODE", "1234", "Static keypad", "season-1-reloaded", "STATIC", "src-1", "A", "VERIFIED", "OFFICIAL", "2026-12-05", 6),
                        BunkerIntelEntity("intel-seasonal", "poi-1", "SEASONAL_CODE", "5678", "Seasonal code", "season-1-reloaded", "SEASONAL", "src-1", "B", "VERIFIED", "OFFICIAL", "2026-12-05", 6),
                        BunkerIntelEntity("intel-dynamic", "poi-1", "DYNAMIC_MATCH_CODE", "", "Match laptop spawns random code", "season-1-reloaded", "DYNAMIC", "src-1", "A", "VERIFIED", "OFFICIAL", "2026-12-05", 6),
                    ),
                )

                // Same patch: static + seasonal are CURRENT, only static is permanent, dynamic is never permanent
                val samePatch = repo.observeBunkerIntelForPoi("poi-1", activePatchId = "season-1-reloaded").first().officialVerified
                val staticSame = samePatch.single { it.id == "intel-static" }
                val seasonalSame = samePatch.single { it.id == "intel-seasonal" }
                val dynamicSame = samePatch.single { it.id == "intel-dynamic" }

                assertTrue(staticSame.isPermanent)
                assertEquals(KnowledgeFreshnessStatus.CURRENT, staticSame.freshness)

                assertFalse(seasonalSame.isPermanent)
                assertEquals(KnowledgeFreshnessStatus.CURRENT, seasonalSame.freshness)

                assertFalse(dynamicSame.isPermanent)
                assertTrue(dynamicSame.isDynamicPerMatch)
                assertEquals(KnowledgeFreshnessStatus.DYNAMIC_PER_MATCH, dynamicSame.freshness)

                // New patch: strict 003D/003E rule requires activePatchId match even for STATIC
                val nextPatchStatic = repo.evaluateIntelStatus("intel-static", activePatchId = "season-2")!!
                val noActivePatchStatic = repo.evaluateIntelStatus("intel-static", activePatchId = null)!!
                val nextPatchSeasonal = repo.evaluateIntelStatus("intel-seasonal", activePatchId = "season-2")!!
                val nextPatchDynamic = repo.evaluateIntelStatus("intel-dynamic", activePatchId = "season-2")!!

                assertFalse(nextPatchStatic.isCurrentForPatch)
                assertFalse(nextPatchStatic.isPermanent)
                assertEquals(KnowledgeFreshnessStatus.STALE_PATCH, nextPatchStatic.freshness)

                assertFalse(noActivePatchStatic.isCurrentForPatch)
                assertFalse(noActivePatchStatic.isPermanent)
                assertEquals(KnowledgeFreshnessStatus.STALE_PATCH, noActivePatchStatic.freshness)

                assertFalse(nextPatchSeasonal.isCurrentForPatch)
                assertFalse(nextPatchSeasonal.isPermanent)
                assertEquals(KnowledgeFreshnessStatus.STALE_PATCH, nextPatchSeasonal.freshness)

                assertFalse(nextPatchDynamic.isCurrentForPatch)
                assertFalse(nextPatchDynamic.isPermanent)
                assertEquals(KnowledgeFreshnessStatus.DYNAMIC_PER_MATCH, nextPatchDynamic.freshness)
            } finally {
                db.close()
            }
        }
    }

    @Test
    fun aliasResolutionAndUnifiedSearchFindPoisBunkersAndCatalogItems() {
        runBlocking {
            val context = InstrumentationRegistry.getInstrumentation().targetContext
            val db = createInMemoryDb(context)
            try {
                val catalogDao = db.catalogDao()
                val knowledgeDao = db.knowledgeDao()
                val repo = RoomKnowledgeRepository(knowledgeDao, catalogDao)

                catalogDao.upsertSources(listOf(ContentSourceEntity("src-1", "https://example.test/src", "Official", "2026-12-05")))
                catalogDao.insertMaps(listOf(GameMapEntity("rebirth", "Rebirth Island", "RESURGENCE", "Island", "src-1", 6)))
                knowledgeDao.upsertPois(
                    listOf(
                        PoiEntity("poi-bioweapon", "rebirth", "RESURGENCE", "Bioweapons Secret Shower", "SECRET_ROOM", "B4", 0.2, 0.3, "src-1", "VERIFIED", "OFFICIAL", "season-1-reloaded", 6),
                    ),
                )
                knowledgeDao.upsertBunkerIntel(
                    listOf(
                        BunkerIntelEntity("intel-bio", "poi-bioweapon", "KEYCARD", "", "Use biometric scanner", "season-1-reloaded", "STATIC", "src-1", "A", "VERIFIED", "OFFICIAL", "2026-12-05", 6),
                    ),
                )
                knowledgeDao.upsertAliases(
                    listOf(
                        RecognitionAliasEntity("alias-de", "Biolabor Geheimraum", "Bioweapons Shower|Bioweapons Keycard", "poi-bioweapon", "POI", "OCR_TEXT", "de", "OFFICIAL", "VERIFIED", "src-1", 6),
                        RecognitionAliasEntity("alias-en-only", "Bio Keypad", "English Only Bio", "intel-bio", "BUNKER_INTEL", "OCR_CODE_CONTEXT", "en", "OFFICIAL", "VERIFIED", "src-1", 6),
                        RecognitionAliasEntity("alias-revoked", "Revoked Alias", "Shower", "poi-bioweapon", "POI", "OCR_TEXT", "all", "OFFICIAL", "REVOKED", "src-1", 6),
                    ),
                )

                val deResolutions = repo.resolveAliases("OCR: Bioweapons Keycard Scanner", languageCode = "de")
                assertEquals(listOf("alias-de"), deResolutions.map { it.aliasId })
                assertEquals("Bioweapons Keycard", deResolutions.single().matchedToken)

                val enResolutions = repo.resolveAliases("English Only Bio 42", languageCode = "en")
                assertEquals(listOf("alias-en-only"), enResolutions.map { it.aliasId })

                val searchHits = repo.searchKnowledge("Bioweapons Keycard", modeId = "RESURGENCE", languageCode = "de")
                assertTrue(searchHits.any { it.targetId == "poi-bioweapon" && it.targetType == RecognitionTargetType.POI })
                assertTrue(searchHits.any { it.matchedBy.startsWith("alias:") })
            } finally {
                db.close()
            }
        }
    }

    @Test
    fun officialAndUnverifiedObservationsRemainStrictlySeparated() {
        runBlocking {
            val context = InstrumentationRegistry.getInstrumentation().targetContext
            val db = createInMemoryDb(context)
            try {
                val catalogDao = db.catalogDao()
                val knowledgeDao = db.knowledgeDao()
                val repo = RoomKnowledgeRepository(knowledgeDao, catalogDao)

                catalogDao.upsertSources(listOf(ContentSourceEntity("src-1", "https://example.test/src", "Official", "2026-12-05")))
                catalogDao.insertMaps(listOf(GameMapEntity("urzikstan", "Urzikstan", "BATTLE_ROYALE", "BR Map", "src-1", 6)))
                knowledgeDao.upsertPois(
                    listOf(
                        PoiEntity("poi-official", "urzikstan", "BATTLE_ROYALE", "Official Bunker", "BUNKER", "A1", 0.1, 0.1, "src-1", "VERIFIED", "OFFICIAL", "season-1-reloaded", 6),
                    ),
                )
                knowledgeDao.upsertBunkerIntel(
                    listOf(
                        BunkerIntelEntity("intel-official", "poi-official", "STATIC_CODE", "1010", "Official code", "season-1-reloaded", "STATIC", "src-1", "A", "VERIFIED", "OFFICIAL", "2026-12-05", 6),
                    ),
                )

                // Record local user observation + unverified AI suggestion
                repo.saveUnverifiedPoiObservation(
                    id = "poi-user-1",
                    mapId = "urzikstan",
                    modeId = "BATTLE_ROYALE",
                    name = "Player Marked Keypad",
                    category = PoiCategory.ACCESS_SYSTEM,
                    sector = "B2",
                    isAiSuggestion = false,
                    patchId = "season-1-reloaded",
                )
                repo.saveUnverifiedPoiObservation(
                    id = "poi-ai-1",
                    mapId = "urzikstan",
                    modeId = "BATTLE_ROYALE",
                    name = "AI Detected Door",
                    category = PoiCategory.SECRET_ROOM,
                    sector = "B3",
                    isAiSuggestion = true,
                    patchId = "season-1-reloaded",
                )
                repo.saveUnverifiedBunkerObservation(
                    id = "intel-user-1",
                    poiId = "poi-official",
                    accessType = BunkerAccessType.STATIC_CODE,
                    accessCode = "9999",
                    instructions = "Player note",
                    patchId = "season-1-reloaded",
                    validityType = CodeValidityScope.STATIC,
                    observedAt = "2026-12-05T12:00:00Z",
                    isAiSuggestion = false,
                )
                repo.saveUnverifiedBunkerObservation(
                    id = "intel-ai-1",
                    poiId = "poi-official",
                    accessType = BunkerAccessType.SEASONAL_CODE,
                    accessCode = "8888",
                    instructions = "AI OCR guess",
                    patchId = "season-1-reloaded",
                    validityType = CodeValidityScope.SEASONAL,
                    observedAt = "2026-12-05T12:05:00Z",
                    isAiSuggestion = true,
                )

                // Default observePois excludes unverified data
                val officialOnly = repo.observePois("urzikstan", "BATTLE_ROYALE").first()
                assertEquals(listOf("poi-official"), officialOnly.map { it.id })

                // Separated flows clearly distinguish officialVerified vs unverifiedObservations
                val separatedPois = repo.observePoisSeparated("urzikstan", "BATTLE_ROYALE").first()
                assertEquals(listOf("poi-official"), separatedPois.officialVerified.map { it.id })
                assertEquals(setOf("poi-user-1", "poi-ai-1"), separatedPois.unverifiedObservations.map { it.id }.toSet())

                val separatedIntel = repo.observeBunkerIntelForPoi("poi-official", "season-1-reloaded").first()
                assertEquals(listOf("intel-official"), separatedIntel.officialVerified.map { it.id })
                assertEquals(setOf("intel-user-1", "intel-ai-1"), separatedIntel.unverifiedObservations.map { it.id }.toSet())

                // Even if user/AI observed a STATIC_CODE, it can NEVER report permanent or official or trusted
                separatedIntel.unverifiedObservations.forEach { obs ->
                    assertFalse(obs.isOfficialVerified)
                    assertFalse(obs.isPermanent)
                    assertEquals(KnowledgeTrustLevel.NONE, obs.confidence)
                    assertEquals(KnowledgeFreshnessStatus.UNVERIFIED, obs.freshness)
                    val assessment = repo.assessIntelStatus(obs, "season-1-reloaded")
                    assertFalse(assessment.isOfficial)
                    assertFalse(assessment.isVerified)
                    assertFalse(assessment.isPermanent)
                    assertEquals(KnowledgeTrustLevel.NONE, assessment.trustLevel)
                }
            } finally {
                db.close()
            }
        }
    }

    @Test
    fun signedCatalogSyncPreservesKnowledgeWhenSectionsOmittedAndProtectsObservationsOnUpdateAndRollback() {
        runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val db = createInMemoryDb(context)
        try {
            val catalogDao = db.catalogDao()
            val knowledgeDao = db.knowledgeDao()
            val repo = RoomKnowledgeRepository(knowledgeDao, catalogDao)

            val kpg = KeyPairGenerator.getInstance("EC").apply {
                initialize(ECGenParameterSpec("secp256r1"))
            }
            val pair = kpg.generateKeyPair()
            val pubBase64 = Base64.getEncoder().encodeToString(pair.public.encoded)
            val verifier = CatalogSignatureVerifier(listOf(pubBase64))

            val seedBytes = context.assets.open(OfficialCatalogSeeder.SEED_ASSET_PATH).use { it.readBytes() }
            val seedJson = JSONObject(seedBytes.toString(Charsets.UTF_8))
            val firstMapId = seedJson.getJSONArray("maps").getJSONObject(0).getString("id")
            val firstMapMode = seedJson.getJSONArray("maps").getJSONObject(0).getString("modeId")
            val firstSourceId = seedJson.getJSONArray("sources").getJSONObject(0).getString("id")
            val patchId = seedJson.getString("patchId")

            val baseVersion = OfficialCatalogSeeder.VERSION
            val extVersion = baseVersion + 1
            val legacyVersion = baseVersion + 2
            val updatedVersion = baseVersion + 3
            val brokenVersion = baseVersion + 4

            // extVersion: Extended catalog with POIs, BunkerIntel, and Aliases
            val extBytes = JSONObject(seedJson.toString()).apply {
                put("catalogVersion", extVersion)
                put(
                    "pois",
                    JSONArray(
                        listOf(
                            JSONObject().apply {
                                put("id", "poi-sync-1")
                                put("mapId", firstMapId)
                                put("modeId", firstMapMode)
                                put("name", "Synced Bunker 1")
                                put("category", "BUNKER")
                                put("sector", "D4")
                                put("sourceId", firstSourceId)
                            },
                            JSONObject().apply {
                                put("id", "poi-sync-2")
                                put("mapId", firstMapId)
                                put("modeId", firstMapMode)
                                put("name", "Synced Bunker 2")
                                put("category", "BUNKER")
                                put("sector", "E2")
                                put("sourceId", firstSourceId)
                            },
                        ),
                    ),
                )
                put(
                    "bunkerIntel",
                    JSONArray(
                        listOf(
                            JSONObject().apply {
                                put("id", "intel-sync-1")
                                put("poiId", "poi-sync-1")
                                put("accessType", "DYNAMIC_MATCH_CODE")
                                put("accessCode", "")
                                put("instructions", "Dynamic test")
                                put("patchId", patchId)
                                put("validityType", "DYNAMIC")
                                put("sourceId", firstSourceId)
                                put("confidence", "A")
                            },
                        ),
                    ),
                )
                put(
                    "recognitionAliases",
                    JSONArray(
                        listOf(
                            JSONObject().apply {
                                put("id", "alias-sync-1")
                                put("canonicalTerm", "Synced Bunker 1")
                                put("alternativeSpellings", JSONArray(listOf("Sync B1")))
                                put("targetId", "poi-sync-1")
                                put("targetType", "POI")
                                put("recognitionType", "OCR_TEXT")
                                put("languageCode", "all")
                                put("sourceId", firstSourceId)
                            },
                        ),
                    ),
                )
            }.toString().toByteArray(Charsets.UTF_8)

            // legacyVersion: Legacy-style catalog WITHOUT pois / bunkerIntel / recognitionAliases sections
            val legacyBytes = JSONObject(seedJson.toString()).apply {
                put("catalogVersion", legacyVersion)
            }.toString().toByteArray(Charsets.UTF_8)

            // updatedVersion: Updated catalog updating poi-sync-1 and removing poi-sync-2
            val updatedBytes = JSONObject(seedJson.toString()).apply {
                put("catalogVersion", updatedVersion)
                put(
                    "pois",
                    JSONArray(
                        listOf(
                            JSONObject().apply {
                                put("id", "poi-sync-1")
                                put("mapId", firstMapId)
                                put("modeId", firstMapMode)
                                put("name", "Synced Bunker 1 Updated")
                                put("category", "BUNKER")
                                put("sector", "D4")
                                put("sourceId", firstSourceId)
                            },
                        ),
                    ),
                )
                put("bunkerIntel", JSONArray())
                put("recognitionAliases", JSONArray())
            }.toString().toByteArray(Charsets.UTF_8)

            var currentManifest = ""
            var currentCatalogBytes = ByteArray(0)
            val transport = object : CatalogTransport {
                override fun fetchManifest(url: String, etag: String?): ManifestFetchResponse =
                    ManifestFetchResponse.Success(currentManifest, null)

                override fun fetchBytes(url: String): ByteArray = currentCatalogBytes
            }
            val stateStore = InMemoryStateStore()
            val syncRepo = CatalogSyncRepository(
                database = db,
                dao = catalogDao,
                knowledgeDao = knowledgeDao,
                parser = CatalogPayloadParser(),
                verifier = verifier,
                transport = transport,
                stateStore = stateStore,
                clock = object : ClockProvider {
                    override fun nowEpochMs(): Long = 1_700_000_000_000L
                },
                config = CatalogSyncConfig("https://zonepulse.example.test/manifest.json", 1),
            )

            // 1. Seed baseline catalog version first
            val seeder = OfficialCatalogSeeder(context, catalogDao, syncRepo)
            seeder.seedIfOutdated()
            assertEquals(baseVersion, catalogDao.getCatalogVersion())

            // 2. Sync signed extVersion with Knowledge data
            currentCatalogBytes = extBytes
            currentManifest = signManifest(verifier, pair.private, extVersion, patchId, extBytes)
            assertEquals(CatalogSyncOutcome.Updated(extVersion, patchId), syncRepo.syncFromRemote())
            assertEquals(2, repo.observePois(firstMapId, firstMapMode).first().size)
            assertEquals(1, repo.observeBunkerIntelForPoi("poi-sync-1", patchId).first().officialVerified.size)
            assertEquals(1, repo.resolveAliases("Sync B1").size)

            // Add user observation attached to firstMapId & poi-sync-1
            repo.saveUnverifiedPoiObservation(
                id = "poi-user-keep",
                mapId = firstMapId,
                modeId = firstMapMode,
                name = "My Local Bunker Note",
                category = PoiCategory.BUNKER,
                sector = "A9",
            )
            repo.saveUnverifiedBunkerObservation(
                id = "intel-user-keep",
                poiId = "poi-sync-1",
                accessType = BunkerAccessType.STATIC_CODE,
                accessCode = "7777",
                instructions = "Local observation",
                patchId = patchId,
                validityType = CodeValidityScope.STATIC,
                observedAt = "2026-12-05",
            )

            // 3. Sync signed legacyVersion WITHOUT Knowledge sections -> must keep ALL official + local observations!
            currentCatalogBytes = legacyBytes
            currentManifest = signManifest(verifier, pair.private, legacyVersion, patchId, legacyBytes)
            assertEquals(CatalogSyncOutcome.Updated(legacyVersion, patchId), syncRepo.syncFromRemote())
            val afterLegacyPois = repo.observePoisSeparated(firstMapId, firstMapMode).first()
            assertEquals(setOf("poi-sync-1", "poi-sync-2"), afterLegacyPois.officialVerified.map { it.id }.toSet())
            assertEquals(listOf("poi-user-keep"), afterLegacyPois.unverifiedObservations.map { it.id })
            assertEquals(1, repo.observeBunkerIntelForPoi("poi-sync-1", patchId).first().officialVerified.size)
            assertEquals(1, repo.observeBunkerIntelForPoi("poi-sync-1", patchId).first().unverifiedObservations.size)

            // 4. Sync signed updatedVersion WITH Knowledge sections -> updates official, keeps local observations
            currentCatalogBytes = updatedBytes
            currentManifest = signManifest(verifier, pair.private, updatedVersion, patchId, updatedBytes)
            assertEquals(CatalogSyncOutcome.Updated(updatedVersion, patchId), syncRepo.syncFromRemote())
            val afterUpdatedPois = repo.observePoisSeparated(firstMapId, firstMapMode).first()
            assertEquals(listOf("poi-sync-1"), afterUpdatedPois.officialVerified.map { it.id })
            assertEquals("Synced Bunker 1 Updated", afterUpdatedPois.officialVerified.single().name)
            assertEquals(listOf("poi-user-keep"), afterUpdatedPois.unverifiedObservations.map { it.id })
            // Official bunkerIntel was explicitly sent as empty in updatedVersion, while user observation remains!
            val afterUpdatedIntel = repo.observeBunkerIntelForPoi("poi-sync-1", patchId).first()
            assertTrue(afterUpdatedIntel.officialVerified.isEmpty())
            assertEquals(listOf("intel-user-keep"), afterUpdatedIntel.unverifiedObservations.map { it.id })

            // 5. Invalid/incomplete brokenVersion payload referencing unknown poiId inside transaction must roll back completely
            val baseUpdatedParsed = CatalogPayloadParser().parseAndValidateCatalog(updatedBytes)
            val brokenPayload = baseUpdatedParsed.copy(
                catalogVersion = brokenVersion,
                hasPoisSection = false,
                pois = emptyList(),
                hasBunkerIntelSection = true,
                bunkerIntel = listOf(
                    BunkerIntelEntity(
                        id = "broken-intel",
                        poiId = "missing-poi-id",
                        accessType = "STATIC_CODE",
                        accessCode = "1234",
                        instructions = "Should fail",
                        patchId = patchId,
                        validityType = "STATIC",
                        sourceId = firstSourceId,
                        confidence = "A",
                        verificationStatus = "VERIFIED",
                        dataOrigin = "OFFICIAL",
                        verifiedAt = "2026-12-05",
                        dataVersion = brokenVersion,
                    ),
                ),
            )
            assertThrows(IllegalArgumentException::class.java) {
                runBlocking { syncRepo.importParsedPayload(brokenPayload) }
            }
            // DB remains at updatedVersion with updatedVersion data intact
            assertEquals(updatedVersion, catalogDao.getCatalogVersion())
            assertNotNull(knowledgeDao.getPoiById("poi-sync-1"))
            assertNotNull(knowledgeDao.getPoiById("poi-user-keep"))
            assertNull(knowledgeDao.getBunkerIntelById("broken-intel"))
        } finally {
            db.close()
        }
        }
    }

    @Test
    fun mapZonesEnforceForeignKeysLayerFilteringGeometryValidationAndCommunitySeparation() {
        runBlocking {
            val context = InstrumentationRegistry.getInstrumentation().targetContext
            val db = createInMemoryDb(context)
            try {
                val catalogDao = db.catalogDao()
                val knowledgeDao = db.knowledgeDao()
                val repo = RoomKnowledgeRepository(knowledgeDao, catalogDao)

                catalogDao.upsertSources(listOf(ContentSourceEntity("src-1", "https://example.test/src", "Official", "2026-12-05")))
                catalogDao.upsertMaps(listOf(GameMapEntity("hajin-dmz", "Hajin", "DMZ", "DMZ Map", "src-1", 7)))

                knowledgeDao.upsertPois(
                    listOf(
                        PoiEntity("poi-surface", "hajin-dmz", "DMZ", "Exfil Alpha", "EXFIL", "C3", 0.3, 0.3, "src-1", "VERIFIED", "OFFICIAL", "season-1-reloaded", 7, layerId = "surface"),
                        PoiEntity("poi-under", "hajin-dmz", "DMZ", "Underground Vault", "KEY_LOCATION", "D4", 0.4, 0.4, "src-1", "VERIFIED", "OFFICIAL", "season-1-reloaded", 7, layerId = "underground"),
                    ),
                )
                assertEquals(listOf("poi-surface"), repo.observePois("hajin-dmz", "DMZ", layerId = "surface").first().map { it.id })
                assertEquals(listOf("poi-under"), repo.observePois("hajin-dmz", "DMZ", layerId = "underground").first().map { it.id })

                knowledgeDao.upsertMapZone(
                    MapZoneEntity(
                        id = "zone-official-boss",
                        mapId = "hajin-dmz",
                        modeId = "DMZ",
                        layerId = "surface",
                        name = "Boss Territory",
                        zoneType = "BOSS_ZONE",
                        shapeType = "POLYGON",
                        geometryJson = """{"points":[{"x":0.1,"y":0.1},{"x":0.4,"y":0.1},{"x":0.4,"y":0.4},{"x":0.1,"y":0.4}]}""",
                        sourceId = "src-1",
                        verificationStatus = "VERIFIED",
                        dataOrigin = "OFFICIAL",
                        patchId = "season-1-reloaded",
                        dataVersion = 7,
                    ),
                )

                // COMMUNITY_CURATED and USER_OBSERVATION zones via repository
                repo.saveNonOfficialMapZone(
                    id = "zone-community-hazard",
                    mapId = "hajin-dmz",
                    modeId = "DMZ",
                    layerId = "underground",
                    name = "Community Toxic Tunnel",
                    zoneType = MapZoneType.HAZARD,
                    shapeType = GeometryShapeType.CIRCLE,
                    geometryJson = """{"cx":0.5,"cy":0.5,"radius":0.15}""",
                    centerX = 0.5,
                    centerY = 0.5,
                    radius = 0.15,
                    dataOrigin = KnowledgeDataOrigin.COMMUNITY_CURATED,
                    patchId = "season-1-reloaded",
                )
                repo.saveNonOfficialMapZone(
                    id = "zone-user-exfil",
                    mapId = "hajin-dmz",
                    modeId = "DMZ",
                    layerId = "surface",
                    name = "My Exfil Note",
                    zoneType = MapZoneType.EXTRACTION_ZONE,
                    shapeType = GeometryShapeType.POLYLINE,
                    geometryJson = "[[0.2,0.2],[0.6,0.6]]",
                    dataOrigin = KnowledgeDataOrigin.USER_OBSERVATION,
                    patchId = "season-1-reloaded",
                )

                // Reject OFFICIAL write through saveNonOfficialMapZone and reject invalid bowtie polygon
                assertThrows(IllegalArgumentException::class.java) {
                    runBlocking {
                        repo.saveNonOfficialMapZone(
                            id = "zone-bad-origin",
                            mapId = "hajin-dmz",
                            modeId = "DMZ",
                            name = "Bad",
                            zoneType = MapZoneType.HAZARD,
                            shapeType = GeometryShapeType.CIRCLE,
                            geometryJson = """{"cx":0.5,"cy":0.5,"radius":0.1}""",
                            centerX = 0.5,
                            centerY = 0.5,
                            radius = 0.1,
                            dataOrigin = KnowledgeDataOrigin.OFFICIAL,
                        )
                    }
                }
                assertThrows(IllegalArgumentException::class.java) {
                    runBlocking {
                        repo.saveNonOfficialMapZone(
                            id = "zone-bowtie",
                            mapId = "hajin-dmz",
                            modeId = "DMZ",
                            name = "Bowtie",
                            zoneType = MapZoneType.HAZARD,
                            shapeType = GeometryShapeType.POLYGON,
                            geometryJson = """{"points":[{"x":0.1,"y":0.1},{"x":0.5,"y":0.5},{"x":0.5,"y":0.1},{"x":0.1,"y":0.5}]}""",
                            dataOrigin = KnowledgeDataOrigin.USER_OBSERVATION,
                        )
                    }
                }

                // FK constraint on unknown mapId
                assertThrows(SQLiteConstraintException::class.java) {
                    runBlocking {
                        knowledgeDao.upsertMapZone(
                            MapZoneEntity(
                                id = "zone-orphan",
                                mapId = "missing-map",
                                modeId = "DMZ",
                                name = "Orphan",
                                zoneType = "HAZARD",
                                shapeType = "CIRCLE",
                                geometryJson = """{"cx":0.5,"cy":0.5,"radius":0.1}""",
                                centerX = 0.5,
                                centerY = 0.5,
                                radius = 0.1,
                            ),
                        )
                    }
                }

                // Separation and layer filtering
                val separatedAll = repo.observeMapZonesSeparated("hajin-dmz", "DMZ").first()
                assertEquals(listOf("zone-official-boss"), separatedAll.officialVerified.map { it.id })
                assertEquals(listOf("zone-community-hazard"), separatedAll.communityCurated.map { it.id })
                assertEquals(listOf("zone-user-exfil"), separatedAll.unverifiedObservations.map { it.id })
                assertFalse(separatedAll.communityCurated.single().isOfficialVerified)

                val undergroundZones = repo.observeMapZones("hajin-dmz", "DMZ", includeUnverified = true, layerId = "underground").first()
                assertEquals(listOf("zone-community-hazard"), undergroundZones.map { it.id })
            } finally {
                db.close()
            }
        }
    }

    @Test
    fun invalidMapZoneGeometryRollsBackSyncTransactionCompletely() {
        runBlocking {
            val context = InstrumentationRegistry.getInstrumentation().targetContext
            val db = createInMemoryDb(context)
            try {
                val syncRepo = createLocalSyncRepo(db)
                val seedBytes = context.assets.open(OfficialCatalogSeeder.SEED_ASSET_PATH).use { it.readBytes() }
                val basePayload = CatalogPayloadParser().parseAndValidateCatalog(seedBytes)
                syncRepo.importParsedPayload(basePayload, markAsSeeded = true, allowSameVersion = true)
                val baselineVersion = db.catalogDao().getCatalogVersion()!!
                val firstMap = basePayload.maps.first()

                val brokenPayload = basePayload.copy(
                    catalogVersion = baselineVersion + 1,
                    hasMapZonesSection = true,
                    mapZones = listOf(
                        MapZoneEntity(
                            id = "zone-invalid-sync",
                            mapId = firstMap.id,
                            modeId = firstMap.modeId,
                            layerId = "surface",
                            name = "Broken Bowtie",
                            zoneType = "HAZARD",
                            shapeType = "POLYGON",
                            geometryJson = """{"points":[{"x":0.1,"y":0.1},{"x":0.5,"y":0.5},{"x":0.5,"y":0.1},{"x":0.1,"y":0.5}]}""",
                            sourceId = basePayload.sources.first().id,
                            verificationStatus = "VERIFIED",
                            dataOrigin = "OFFICIAL",
                            patchId = basePayload.patchId,
                            dataVersion = baselineVersion + 1,
                        ),
                    ),
                )

                assertThrows(IllegalArgumentException::class.java) {
                    runBlocking { syncRepo.importParsedPayload(brokenPayload) }
                }
                assertEquals(baselineVersion, db.catalogDao().getCatalogVersion())
                assertNull(db.knowledgeDao().getMapZoneById("zone-invalid-sync"))
            } finally {
                db.close()
            }
        }
    }

    @Test
    fun mapRemovalProtectsIndirectNonOfficialBunkerIntelOnOfficialPoiAndReactivatesOnReturn() {
        runBlocking {
            val context = InstrumentationRegistry.getInstrumentation().targetContext
            val db = createInMemoryDb(context)
            try {
                val syncRepo = createLocalSyncRepo(db)
                val seedBytes = context.assets.open(OfficialCatalogSeeder.SEED_ASSET_PATH).use { it.readBytes() }
                val seedPayload = CatalogPayloadParser().parseAndValidateCatalog(seedBytes)
                val keptMap = seedPayload.maps.first()
                val removableMap = GameMapEntity(
                    id = "hajin-dmz-temp",
                    name = "Hajin Temp",
                    modeId = "DMZ",
                    description = "Temporary DMZ Map",
                    sourceId = seedPayload.sources.first().id,
                    dataVersion = 5,
                )
                val officialPoiOnMap = PoiEntity(
                    id = "poi-hajin-official",
                    mapId = removableMap.id,
                    modeId = removableMap.modeId,
                    name = "Hajin Bunker 01",
                    category = "BUNKER",
                    sector = "D4",
                    normalizedX = 0.4,
                    normalizedY = 0.5,
                    sourceId = seedPayload.sources.first().id,
                    verificationStatus = "VERIFIED",
                    dataOrigin = "OFFICIAL",
                    patchId = seedPayload.patchId,
                    dataVersion = 5,
                )

                val v5 = seedPayload.copy(
                    catalogVersion = 5,
                    maps = listOf(keptMap, removableMap),
                    hasPoisSection = true,
                    pois = listOf(officialPoiOnMap),
                )
                syncRepo.importParsedPayload(v5, allowSameVersion = true)

                // Add local USER_OBSERVATION BunkerIntel linked indirectly via official POI on removableMap
                val repo = RoomKnowledgeRepository(db.knowledgeDao(), db.catalogDao())
                repo.saveUnverifiedBunkerObservation(
                    id = "intel-user-indirect",
                    poiId = officialPoiOnMap.id,
                    accessType = BunkerAccessType.STATIC_CODE,
                    accessCode = "7391",
                    instructions = "Player note on official POI",
                    patchId = seedPayload.patchId,
                    validityType = CodeValidityScope.STATIC,
                    observedAt = "2026-12-05T12:00:00Z",
                    isAiSuggestion = false,
                )

                // v6 omits removableMap from maps (no pois section) -> must RETIRE instead of CASCADE deleting!
                val v6MapRemoved = seedPayload.copy(
                    catalogVersion = 6,
                    maps = listOf(keptMap),
                    hasPoisSection = false,
                    pois = emptyList(),
                )
                syncRepo.importParsedPayload(v6MapRemoved)

                val retiredMap = db.catalogDao().getMapById(removableMap.id)
                assertNotNull(retiredMap)
                assertEquals("RETIRED", retiredMap!!.availabilityStatus)
                assertFalse(db.catalogDao().observeMaps().first().any { it.id == removableMap.id })
                assertTrue(db.catalogDao().observeAllMapsIncludingRetired().first().any { it.id == removableMap.id })
                assertNotNull(db.knowledgeDao().getPoiById(officialPoiOnMap.id))
                assertNotNull(db.knowledgeDao().getBunkerIntelById("intel-user-indirect"))

                // v7 re-adds removableMap -> reactivates to ACTIVE without overwriting local observation!
                val v7MapReturned = seedPayload.copy(
                    catalogVersion = 7,
                    maps = listOf(keptMap, removableMap.copy(name = "Hajin Temp Restored", dataVersion = 7)),
                    hasPoisSection = true,
                    pois = listOf(officialPoiOnMap.copy(name = "Hajin Bunker 01 Restored", dataVersion = 7)),
                )
                syncRepo.importParsedPayload(v7MapReturned)

                val reactivatedMap = db.catalogDao().getMapById(removableMap.id)
                assertNotNull(reactivatedMap)
                assertEquals("ACTIVE", reactivatedMap!!.availabilityStatus)
                assertEquals("Hajin Temp Restored", reactivatedMap.name)
                assertTrue(db.catalogDao().observeMaps().first().any { it.id == removableMap.id })
                val preservedIntel = db.knowledgeDao().getBunkerIntelById("intel-user-indirect")
                assertNotNull(preservedIntel)
                assertEquals("7391", preservedIntel!!.accessCode)
                assertEquals("USER_OBSERVATION", preservedIntel.dataOrigin)
            } finally {
                db.close()
            }
        }
    }

    @Test
    fun poiSectionSyncPreservesOfficialParentPoiWhenNonOfficialBunkerIntelOrAliasDependsOnIt() {
        runBlocking {
            val context = InstrumentationRegistry.getInstrumentation().targetContext
            val db = createInMemoryDb(context)
            try {
                val syncRepo = createLocalSyncRepo(db)
                val seedBytes = context.assets.open(OfficialCatalogSeeder.SEED_ASSET_PATH).use { it.readBytes() }
                val seedPayload = CatalogPayloadParser().parseAndValidateCatalog(seedBytes)
                val firstMap = seedPayload.maps.first()
                val sourceId = seedPayload.sources.first().id

                val poiWithCommIntel = PoiEntity("poi-prot-comm-intel", firstMap.id, firstMap.modeId, "Protected By Community Intel", "BUNKER", "A1", 0.2, 0.2, sourceId, "VERIFIED", "OFFICIAL", seedPayload.patchId, 5)
                val poiWithUserAlias = PoiEntity("poi-prot-user-alias", firstMap.id, firstMap.modeId, "Protected By User Alias", "BUNKER", "A2", 0.3, 0.2, sourceId, "VERIFIED", "OFFICIAL", seedPayload.patchId, 5)
                val poiWithAiIntelAlias = PoiEntity("poi-prot-ai-intel-alias", firstMap.id, firstMap.modeId, "Protected By AI Intel Alias", "BUNKER", "A3", 0.4, 0.2, sourceId, "VERIFIED", "OFFICIAL", seedPayload.patchId, 5)
                val poiUnprotected = PoiEntity("poi-free-delete", firstMap.id, firstMap.modeId, "Unprotected Official POI", "BUNKER", "A4", 0.5, 0.2, sourceId, "VERIFIED", "OFFICIAL", seedPayload.patchId, 5)
                val poiKept = PoiEntity("poi-kept", firstMap.id, firstMap.modeId, "Kept Official POI", "BUNKER", "A5", 0.6, 0.2, sourceId, "VERIFIED", "OFFICIAL", seedPayload.patchId, 5)

                val v5 = seedPayload.copy(
                    catalogVersion = 5,
                    maps = listOf(firstMap),
                    hasPoisSection = true,
                    pois = listOf(poiWithCommIntel, poiWithUserAlias, poiWithAiIntelAlias, poiUnprotected, poiKept),
                    hasBunkerIntelSection = true,
                    bunkerIntel = listOf(
                        BunkerIntelEntity("intel-comm-child", poiWithCommIntel.id, "STATIC_CODE", "1122", "Community code", seedPayload.patchId, "STATIC", sourceId, "NONE", "UNVERIFIED", "COMMUNITY_CURATED", "2026-12-05", 5),
                        BunkerIntelEntity("intel-off-child", poiWithAiIntelAlias.id, "STATIC_CODE", "3344", "Official code", seedPayload.patchId, "STATIC", sourceId, "A", "VERIFIED", "OFFICIAL", "2026-12-05", 5),
                    ),
                    hasRecognitionAliasesSection = true,
                    recognitionAliases = listOf(
                        RecognitionAliasEntity("alias-off-free", "Unprotected Official POI", "", poiUnprotected.id, "POI", "OCR_TEXT", "all", "OFFICIAL", "VERIFIED", sourceId, 5),
                        RecognitionAliasEntity("alias-off-kept", "Kept Official POI", "", poiKept.id, "POI", "OCR_TEXT", "all", "OFFICIAL", "VERIFIED", sourceId, 5),
                    ),
                )
                syncRepo.importParsedPayload(v5, allowSameVersion = true)

                // Add local USER_OBSERVATION & AI_UNVERIFIED aliases (not sent in remote catalog)
                db.knowledgeDao().upsertAliases(
                    listOf(
                        RecognitionAliasEntity("alias-user-poi", "My Bunker Nickname", "", poiWithUserAlias.id, "POI", "OCR_TEXT", "all", "USER_OBSERVATION", "USER_OBSERVED", null, 0),
                        RecognitionAliasEntity("alias-ai-intel", "AI Keypad Guess", "", "intel-off-child", "BUNKER_INTEL", "OCR_TEXT", "all", "AI_UNVERIFIED", "AI_SUGGESTED", null, 0),
                    ),
                )

                // v6 pois section keeps ONLY poiKept (omits hasBunkerIntelSection & hasRecognitionAliasesSection)
                val v6 = seedPayload.copy(
                    catalogVersion = 6,
                    maps = listOf(firstMap),
                    hasPoisSection = true,
                    pois = listOf(poiKept.copy(dataVersion = 6)),
                    hasBunkerIntelSection = false,
                    bunkerIntel = emptyList(),
                    hasRecognitionAliasesSection = false,
                    recognitionAliases = emptyList(),
                )
                syncRepo.importParsedPayload(v6)

                // Protected official parent POIs are marked STALE instead of deleted!
                assertEquals("STALE", db.knowledgeDao().getPoiById(poiWithCommIntel.id)?.verificationStatus)
                assertEquals("STALE", db.knowledgeDao().getPoiById(poiWithUserAlias.id)?.verificationStatus)
                assertEquals("STALE", db.knowledgeDao().getPoiById(poiWithAiIntelAlias.id)?.verificationStatus)

                // Dependent non-official intel & aliases survive intact
                assertNotNull(db.knowledgeDao().getBunkerIntelById("intel-comm-child"))
                assertNotNull(db.knowledgeDao().getBunkerIntelById("intel-off-child"))
                val activeAliases = db.knowledgeDao().getAllActiveAliases().map { it.id }.toSet()
                assertTrue("alias-user-poi" in activeAliases)
                assertTrue("alias-ai-intel" in activeAliases)
                assertTrue("alias-off-kept" in activeAliases)

                // Unreferenced official POI and its orphaned official alias are deleted cleanly
                assertNull(db.knowledgeDao().getPoiById(poiUnprotected.id))
                assertFalse("alias-off-free" in activeAliases)
                assertEquals("VERIFIED", db.knowledgeDao().getPoiById(poiKept.id)?.verificationStatus)
            } finally {
                db.close()
            }
        }
    }

    @Test
    fun mapRemovalProtectsMapReferencedByNonOfficialRecognitionAlias() {
        runBlocking {
            val context = InstrumentationRegistry.getInstrumentation().targetContext
            val db = createInMemoryDb(context)
            try {
                val syncRepo = createLocalSyncRepo(db)
                val seedBytes = context.assets.open(OfficialCatalogSeeder.SEED_ASSET_PATH).use { it.readBytes() }
                val seedPayload = CatalogPayloadParser().parseAndValidateCatalog(seedBytes)
                val keptMap = seedPayload.maps.first()
                val aliasedMap = GameMapEntity(
                    id = "aliased-only-map",
                    name = "Aliased Map",
                    modeId = "DMZ",
                    description = "No POIs or zones, only non-official MAP alias",
                    sourceId = seedPayload.sources.first().id,
                    dataVersion = 5,
                )

                val v5 = seedPayload.copy(
                    catalogVersion = 5,
                    maps = listOf(keptMap, aliasedMap),
                    hasRecognitionAliasesSection = true,
                    recognitionAliases = listOf(
                        RecognitionAliasEntity(
                            id = "alias-comm-map",
                            canonicalTerm = "Aliased Map",
                            alternativeSpellings = "Sector Hajin",
                            targetId = aliasedMap.id,
                            targetType = "MAP",
                            recognitionType = "OCR_TEXT",
                            languageCode = "all",
                            dataOrigin = "COMMUNITY_CURATED",
                            verificationStatus = "UNVERIFIED",
                            sourceId = seedPayload.sources.first().id,
                            dataVersion = 5,
                        ),
                    ),
                )
                syncRepo.importParsedPayload(v5, allowSameVersion = true)

                // v6 drops aliasedMap from payload.maps -> must RETIRE instead of deleting!
                val v6 = seedPayload.copy(
                    catalogVersion = 6,
                    maps = listOf(keptMap),
                )
                syncRepo.importParsedPayload(v6)

                val retired = db.catalogDao().getMapById(aliasedMap.id)
                assertNotNull(retired)
                assertEquals("RETIRED", retired!!.availabilityStatus)
                assertTrue(
                    db.knowledgeDao().getAliasesForTarget("MAP", aliasedMap.id)
                        .any { it.id == "alias-comm-map" },
                )

                // Returning in v7 reactivates to ACTIVE
                val v7 = seedPayload.copy(
                    catalogVersion = 7,
                    maps = listOf(keptMap, aliasedMap.copy(dataVersion = 7)),
                )
                syncRepo.importParsedPayload(v7)
                assertEquals("ACTIVE", db.catalogDao().getMapById(aliasedMap.id)?.availabilityStatus)
            } finally {
                db.close()
            }
        }
    }

    @Test
    fun mapRemovalPhysicallyDeletesMapOnlyWhenNoProtectedDataExistsAndCleansOfficialAliases() {
        runBlocking {
            val context = InstrumentationRegistry.getInstrumentation().targetContext
            val db = createInMemoryDb(context)
            try {
                val syncRepo = createLocalSyncRepo(db)
                val seedBytes = context.assets.open(OfficialCatalogSeeder.SEED_ASSET_PATH).use { it.readBytes() }
                val seedPayload = CatalogPayloadParser().parseAndValidateCatalog(seedBytes)
                val keptMap = seedPayload.maps.first()
                val sourceId = seedPayload.sources.first().id
                val cleanRemovableMap = GameMapEntity(
                    id = "clean-official-map",
                    name = "Clean Official Map",
                    modeId = "BATTLE_ROYALE",
                    description = "Official only, no non-official dependents",
                    sourceId = sourceId,
                    dataVersion = 5,
                )

                val v5 = seedPayload.copy(
                    catalogVersion = 5,
                    maps = listOf(keptMap, cleanRemovableMap),
                    hasPoisSection = true,
                    pois = listOf(
                        PoiEntity("poi-clean-map", cleanRemovableMap.id, cleanRemovableMap.modeId, "Clean POI", "BUNKER", "B1", 0.2, 0.2, sourceId, "VERIFIED", "OFFICIAL", seedPayload.patchId, 5),
                    ),
                    hasMapZonesSection = true,
                    mapZones = listOf(
                        MapZoneEntity("zone-clean-map", cleanRemovableMap.id, cleanRemovableMap.modeId, "surface", "Clean Zone", "HAZARD", "CIRCLE", """{"cx":0.5,"cy":0.5,"radius":0.1}""", 0.5, 0.5, 0.1, "amber", "", sourceId, "VERIFIED", "OFFICIAL", seedPayload.patchId, "2026-12-05", 5),
                    ),
                    hasBunkerIntelSection = true,
                    bunkerIntel = listOf(
                        BunkerIntelEntity("intel-clean-map", "poi-clean-map", "STATIC_CODE", "1234", "Official", seedPayload.patchId, "STATIC", sourceId, "A", "VERIFIED", "OFFICIAL", "2026-12-05", 5),
                    ),
                    hasRecognitionAliasesSection = true,
                    recognitionAliases = listOf(
                        RecognitionAliasEntity("alias-clean-map", "Clean Official Map", "", cleanRemovableMap.id, "MAP", "OCR_TEXT", "all", "OFFICIAL", "VERIFIED", sourceId, 5),
                        RecognitionAliasEntity("alias-clean-poi", "Clean POI", "", "poi-clean-map", "POI", "OCR_TEXT", "all", "OFFICIAL", "VERIFIED", sourceId, 5),
                        RecognitionAliasEntity("alias-clean-zone", "Clean Zone", "", "zone-clean-map", "MAP_ZONE", "OCR_TEXT", "all", "OFFICIAL", "VERIFIED", sourceId, 5),
                        RecognitionAliasEntity("alias-clean-intel", "Clean Intel", "", "intel-clean-map", "BUNKER_INTEL", "OCR_TEXT", "all", "OFFICIAL", "VERIFIED", sourceId, 5),
                        RecognitionAliasEntity("alias-kept-map", keptMap.name, "", keptMap.id, "MAP", "OCR_TEXT", "all", "OFFICIAL", "VERIFIED", sourceId, 5),
                    ),
                )
                syncRepo.importParsedPayload(v5, allowSameVersion = true)

                // v6 removes cleanRemovableMap (with knowledge sections omitted) -> physical delete + official alias cleanup!
                val v6 = seedPayload.copy(
                    catalogVersion = 6,
                    maps = listOf(keptMap),
                    hasPoisSection = false,
                    hasMapZonesSection = false,
                    hasBunkerIntelSection = false,
                    hasRecognitionAliasesSection = false,
                )
                syncRepo.importParsedPayload(v6)

                assertNull(db.catalogDao().getMapById(cleanRemovableMap.id))
                assertNull(db.knowledgeDao().getPoiById("poi-clean-map"))
                assertNull(db.knowledgeDao().getMapZoneById("zone-clean-map"))
                assertNull(db.knowledgeDao().getBunkerIntelById("intel-clean-map"))

                val remainingAliasIds = db.knowledgeDao().getAllActiveAliases().map { it.id }.toSet()
                assertFalse("alias-clean-map" in remainingAliasIds)
                assertFalse("alias-clean-poi" in remainingAliasIds)
                assertFalse("alias-clean-zone" in remainingAliasIds)
                assertFalse("alias-clean-intel" in remainingAliasIds)
                assertTrue("alias-kept-map" in remainingAliasIds)
            } finally {
                db.close()
            }
        }
    }

    @Test
    fun safeDeleteUserObservationsProtectsOfficialAndCommunityRecordsAgainstCascade() {
        runBlocking {
            val context = InstrumentationRegistry.getInstrumentation().targetContext
            val db = createInMemoryDb(context)
            try {
                val catalogDao = db.catalogDao()
                val knowledgeDao = db.knowledgeDao()
                val repo = RoomKnowledgeRepository(knowledgeDao, catalogDao)

                catalogDao.upsertSources(listOf(ContentSourceEntity("src-1", "https://example.test/src", "Official", "2026-12-05")))
                catalogDao.insertMaps(listOf(GameMapEntity("rebirth-res", "Rebirth Island", "RESURGENCE", "Resurgence", "src-1", 7)))

                knowledgeDao.upsertPois(
                    listOf(
                        PoiEntity("poi-official", "rebirth-res", "RESURGENCE", "Official Bunker", "BUNKER", "A1", 0.2, 0.2, "src-1", "VERIFIED", "OFFICIAL", "season-1-reloaded", 7),
                        PoiEntity("poi-community", "rebirth-res", "RESURGENCE", "Community Tunnel", "SECRET_ROOM", "B2", 0.3, 0.3, "src-1", "UNVERIFIED", "COMMUNITY_CURATED", "season-1-reloaded", 7),
                        PoiEntity("poi-user-clean", "rebirth-res", "RESURGENCE", "My Clean Pin", "BUNKER", "C3", 0.4, 0.4, null, "USER_OBSERVED", "USER_OBSERVATION", "season-1-reloaded", 0),
                        PoiEntity("poi-user-protected-child", "rebirth-res", "RESURGENCE", "Pin With Official Child", "BUNKER", "D4", 0.5, 0.5, null, "USER_OBSERVED", "USER_OBSERVATION", "season-1-reloaded", 0),
                        PoiEntity("poi-user-protected-alias", "rebirth-res", "RESURGENCE", "Pin With Official Alias", "BUNKER", "E5", 0.6, 0.6, null, "USER_OBSERVED", "USER_OBSERVATION", "season-1-reloaded", 0),
                    ),
                )
                knowledgeDao.upsertBunkerIntel(
                    listOf(
                        BunkerIntelEntity("intel-official-on-official", "poi-official", "STATIC_CODE", "1111", "Official", "season-1-reloaded", "STATIC", "src-1", "A", "VERIFIED", "OFFICIAL", "2026-12-05", 7),
                        BunkerIntelEntity("intel-user-on-clean", "poi-user-clean", "SEASONAL_CODE", "2222", "Own note", "season-1-reloaded", "SEASONAL", null, "NONE", "USER_OBSERVED", "USER_OBSERVATION", "2026-12-05", 0),
                        BunkerIntelEntity("intel-user-removable-note", "poi-official", "SEASONAL_CODE", "3333", "Own note on official POI", "season-1-reloaded", "SEASONAL", null, "NONE", "USER_OBSERVED", "USER_OBSERVATION", "2026-12-05", 0),
                        BunkerIntelEntity("intel-official-under-user-poi", "poi-user-protected-child", "STATIC_CODE", "4444", "Protected official child", "season-1-reloaded", "STATIC", "src-1", "A", "VERIFIED", "OFFICIAL", "2026-12-05", 7),
                    ),
                )
                knowledgeDao.upsertAliases(
                    listOf(
                        RecognitionAliasEntity("alias-user-clean", "My Clean Pin", "Clean", "poi-user-clean", "POI", "OCR_TEXT", "en", "USER_OBSERVATION", "USER_OBSERVED", null, 0),
                        RecognitionAliasEntity("alias-official-on-user-poi", "Protected Alias", "Prot", "poi-user-protected-alias", "POI", "OCR_TEXT", "en", "OFFICIAL", "VERIFIED", "src-1", 7),
                    ),
                )

                // 1. Official & Community POIs can NEVER be deleted
                assertEquals(ObservationDeleteResult.FORBIDDEN_ORIGIN, repo.deleteUserPoiObservation("poi-official"))
                assertEquals(ObservationDeleteResult.FORBIDDEN_ORIGIN, repo.deleteUserPoiObservation("poi-community"))
                assertNotNull(knowledgeDao.getPoiById("poi-official"))
                assertNotNull(knowledgeDao.getPoiById("poi-community"))

                // 2. Official BunkerIntel can NEVER be deleted
                assertEquals(ObservationDeleteResult.FORBIDDEN_ORIGIN, repo.deleteUserBunkerObservation("intel-official-on-official"))
                assertNotNull(knowledgeDao.getBunkerIntelById("intel-official-on-official"))

                // 3. USER_OBSERVATION POI with dependent OFFICIAL BunkerIntel MUST ABORT (no cascade!)
                assertEquals(
                    ObservationDeleteResult.BLOCKED_BY_PROTECTED_DEPENDENCY,
                    repo.deleteUserPoiObservation("poi-user-protected-child"),
                )
                assertNotNull(knowledgeDao.getPoiById("poi-user-protected-child"))
                assertNotNull(knowledgeDao.getBunkerIntelById("intel-official-under-user-poi"))

                // 4. USER_OBSERVATION POI with dependent OFFICIAL RecognitionAlias MUST ABORT
                assertEquals(
                    ObservationDeleteResult.BLOCKED_BY_PROTECTED_DEPENDENCY,
                    repo.deleteUserPoiObservation("poi-user-protected-alias"),
                )
                assertNotNull(knowledgeDao.getPoiById("poi-user-protected-alias"))

                // 5. Own USER_OBSERVATION note on an OFFICIAL POI can be deleted separately without touching POI
                assertEquals(ObservationDeleteResult.DELETED, repo.deleteUserBunkerObservation("intel-user-removable-note"))
                assertNull(knowledgeDao.getBunkerIntelById("intel-user-removable-note"))
                assertNotNull(knowledgeDao.getPoiById("poi-official"))

                // 6. Clean USER_OBSERVATION POI + its USER_OBSERVATION note & alias are deleted together cleanly
                assertEquals(ObservationDeleteResult.DELETED, repo.deleteUserPoiObservation("poi-user-clean"))
                assertNull(knowledgeDao.getPoiById("poi-user-clean"))
                assertNull(knowledgeDao.getBunkerIntelById("intel-user-on-clean"))
                assertEquals(ObservationDeleteResult.NOT_FOUND, repo.deleteUserPoiObservation("poi-user-clean"))
            } finally {
                db.close()
            }
        }
    }

    private fun createLocalSyncRepo(db: ZonePulseDatabase): CatalogSyncRepository =
        CatalogSyncRepository(
            database = db,
            dao = db.catalogDao(),
            knowledgeDao = db.knowledgeDao(),
            parser = CatalogPayloadParser(),
            verifier = CatalogSignatureVerifier(),
            transport = object : CatalogTransport {
                override fun fetchManifest(url: String, etag: String?): ManifestFetchResponse =
                    error("Unused in local payload sync test")

                override fun fetchBytes(url: String): ByteArray =
                    error("Unused in local payload sync test")
            },
            stateStore = InMemoryStateStore(),
            clock = object : ClockProvider {
                override fun nowEpochMs(): Long = 1_765_000_000_000L
            },
            config = CatalogSyncConfig("https://zonepulse.example.test/manifest.json", 1),
        )

    private fun createInMemoryDb(context: Context): ZonePulseDatabase =
        Room.inMemoryDatabaseBuilder(context, ZonePulseDatabase::class.java)
            .allowMainThreadQueries()
            .build()

    private fun signManifest(
        verifier: CatalogSignatureVerifier,
        privateKey: java.security.PrivateKey,
        catalogVersion: Int,
        patchId: String,
        catalogBytes: ByteArray,
    ): String {
        val sha256Hex = MessageDigest.getInstance("SHA-256")
            .digest(catalogBytes)
            .joinToString("") { "%02x".format(it) }
        val manifestBase = CatalogManifest(
            schemaVersion = 1,
            catalogVersion = catalogVersion,
            patchId = patchId,
            patchLabel = "Season 1 Reloaded",
            publishedAtUtc = "2026-12-06T10:00:00Z",
            minAppVersionCode = 1,
            catalogUrl = "https://zonepulse.example.test/catalog-v$catalogVersion.json",
            catalogSha256 = sha256Hex,
            signatureAlg = CatalogSignatureVerifier.SIGNATURE_ALG,
            signature = "",
            revokedBuildIds = emptyList(),
        )
        val sig = Signature.getInstance(CatalogSignatureVerifier.SIGNATURE_ALG).apply {
            initSign(privateKey)
            update(verifier.canonicalManifestPayload(manifestBase))
        }
        val signatureBase64 = Base64.getEncoder().encodeToString(sig.sign())
        return JSONObject().apply {
            put("schemaVersion", 1)
            put("catalogVersion", catalogVersion)
            put("patchId", patchId)
            put("patchLabel", "Season 1 Reloaded")
            put("publishedAtUtc", "2026-12-06T10:00:00Z")
            put("minAppVersionCode", 1)
            put("catalogUrl", "https://zonepulse.example.test/catalog-v$catalogVersion.json")
            put("catalogSha256", sha256Hex)
            put("signatureAlg", CatalogSignatureVerifier.SIGNATURE_ALG)
            put("signature", signatureBase64)
            put("revokedBuildIds", JSONArray())
        }.toString()
    }

    private class InMemoryStateStore : CatalogSyncStateStore {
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
}
