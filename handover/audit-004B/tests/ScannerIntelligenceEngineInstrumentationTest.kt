package com.zonepulse.app.scanner

import android.content.Context
import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.zonepulse.app.data.BunkerIntelEntity
import com.zonepulse.app.data.CatalogRepository
import com.zonepulse.app.data.CatalogStateEntity
import com.zonepulse.app.data.ContentSourceEntity
import com.zonepulse.app.data.GameMapEntity
import com.zonepulse.app.data.GameMode
import com.zonepulse.app.data.MapZoneEntity
import com.zonepulse.app.data.OfficialCatalogSeeder
import com.zonepulse.app.data.PoiEntity
import com.zonepulse.app.data.RecognitionAliasEntity
import com.zonepulse.app.data.ZonePulseDatabase
import com.zonepulse.app.data.knowledge.RoomKnowledgeRepository
import com.zonepulse.app.data.sync.CatalogPayloadParser
import com.zonepulse.app.data.sync.CatalogSignatureVerifier
import com.zonepulse.app.data.sync.CatalogSyncConfig
import com.zonepulse.app.data.sync.CatalogSyncRepository
import com.zonepulse.app.data.sync.CatalogSyncSnapshot
import com.zonepulse.app.data.sync.CatalogSyncStateStore
import com.zonepulse.app.data.sync.CatalogSyncStatus
import com.zonepulse.app.data.sync.CatalogTransport
import com.zonepulse.app.data.sync.ClockProvider
import com.zonepulse.app.data.sync.ManifestFetchResponse
import com.zonepulse.app.ui.state.OcrCandidateState
import com.zonepulse.app.ui.state.OcrReadoutLatch
import com.zonepulse.app.ui.state.OcrTextStabilizer
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ScannerIntelligenceEngineInstrumentationTest {

    @Test
    fun recognizedBunkerAndAliasLinksToVerifiedPoiAndCorroboratesCode() {
        runBlocking {
            val context = InstrumentationRegistry.getInstrumentation().targetContext
            val db = createInMemoryDb(context)
            try {
                seedBaseState(db, patchId = "season-1-reloaded")
                db.knowledgeDao().upsertPois(
                    listOf(
                        PoiEntity(
                            id = "poi-bunker-04",
                            mapId = "urzikstan",
                            modeId = "BATTLE_ROYALE",
                            name = "Bunker 04",
                            category = "BUNKER",
                            sector = "D2",
                            normalizedX = 0.42,
                            normalizedY = 0.29,
                            sourceId = "src-official",
                            verificationStatus = "VERIFIED",
                            dataOrigin = "OFFICIAL",
                            patchId = "season-1-reloaded",
                            dataVersion = 6,
                        ),
                    ),
                )
                db.knowledgeDao().upsertBunkerIntel(
                    listOf(
                        BunkerIntelEntity(
                            id = "intel-bunker-04",
                            poiId = "poi-bunker-04",
                            accessType = "STATIC_CODE",
                            accessCode = "87624851",
                            instructions = "Keypad links neben dem Bunkertor",
                            patchId = "season-1-reloaded",
                            validityType = "STATIC",
                            sourceId = "src-official",
                            confidence = "A",
                            verificationStatus = "VERIFIED",
                            dataOrigin = "OFFICIAL",
                            verifiedAt = "2026-12-05",
                            dataVersion = 6,
                        ),
                    ),
                )
                db.knowledgeDao().upsertAliases(
                    listOf(
                        RecognitionAliasEntity(
                            id = "alias-bunker-04",
                            canonicalTerm = "Bunker 04",
                            alternativeSpellings = "Bunker 4|Redacted Bunker 04",
                            targetId = "poi-bunker-04",
                            targetType = "POI",
                            recognitionType = "BUNKER_NAME",
                            languageCode = "de",
                            dataOrigin = "OFFICIAL",
                            verificationStatus = "VERIFIED",
                            sourceId = "src-official",
                            dataVersion = 6,
                        ),
                    ),
                )

                val engine = createEngine(db)
                val result = engine.analyze(
                    rawText = "Bunker 4 Keypad\n8762-4851",
                    activeMapId = "urzikstan",
                    activeMode = GameMode.BattleRoyale,
                    languageCode = "de",
                )

                assertEquals(ScannerReadQuality.GOOD, result.readQuality)
                assertEquals(ScannerTrustStatus.VERIFIED, result.trustStatus)
                assertTrue(ScannerObjectCategory.BUNKER in result.detectedCategories)
                assertTrue(ScannerObjectCategory.KEYPAD in result.detectedCategories)
                assertTrue(ScannerObjectCategory.CODE_SEQUENCE in result.detectedCategories)
                assertEquals(1, result.extractedCodes.size)
                assertEquals("87624851", result.extractedCodes.single().normalizedDigits)
                assertTrue(result.extractedCodes.single().matchesVerifiedRecord)
                assertEquals("poi-bunker-04", result.matches.single().poi?.id)
                assertFalse(result.matches.single().isOtherMap)
                assertFalse(result.matches.single().hasContradiction)
            } finally {
                db.close()
            }
        }
    }

    @Test
    fun unknownTextWithoutDatabaseMatchRemainsUnknownAndNeverFabricatesFacts() {
        runBlocking {
            val context = InstrumentationRegistry.getInstrumentation().targetContext
            val db = createInMemoryDb(context)
            try {
                seedBaseState(db, patchId = "season-1-reloaded")
                val engine = createEngine(db)

                val result = engine.analyze(
                    rawText = "Keypad 918273\nUnbekannte Tür",
                    activeMapId = "urzikstan",
                    activeMode = GameMode.BattleRoyale,
                    languageCode = "de",
                )

                assertEquals(ScannerTrustStatus.UNKNOWN, result.trustStatus)
                assertTrue(result.matches.isEmpty())
                assertTrue(ScannerAnalysisIssue.NO_DATABASE_MATCH in result.issues)
                assertEquals(listOf("918273"), result.extractedCodes.map { it.normalizedDigits })
                assertFalse(result.extractedCodes.single().matchesVerifiedRecord)
                assertTrue(ScannerObjectCategory.KEYPAD in result.detectedCategories)
                assertTrue(ScannerObjectCategory.CODE_SEQUENCE in result.detectedCategories)
            } finally {
                db.close()
            }
        }
    }

    @Test
    fun trustClassificationSeparatesObservationAiUnverifiedAndStalePatch() {
        runBlocking {
            val context = InstrumentationRegistry.getInstrumentation().targetContext
            val db = createInMemoryDb(context)
            try {
                seedBaseState(db, patchId = "season-1-reloaded")
                db.knowledgeDao().upsertPois(
                    listOf(
                        PoiEntity(
                            id = "poi-obs",
                            mapId = "urzikstan",
                            modeId = "BATTLE_ROYALE",
                            name = "Depot Lock",
                            category = "ACCESS_SYSTEM",
                            sector = "B3",
                            normalizedX = null,
                            normalizedY = null,
                            sourceId = null,
                            verificationStatus = "USER_OBSERVED",
                            dataOrigin = "USER_OBSERVATION",
                            patchId = "season-1-reloaded",
                            dataVersion = 0,
                        ),
                        PoiEntity(
                            id = "poi-ai",
                            mapId = "urzikstan",
                            modeId = "BATTLE_ROYALE",
                            name = "Silo Hint",
                            category = "SECRET_ROOM",
                            sector = "C4",
                            normalizedX = null,
                            normalizedY = null,
                            sourceId = null,
                            verificationStatus = "UNVERIFIED",
                            dataOrigin = "AI_UNVERIFIED",
                            patchId = "season-1-reloaded",
                            dataVersion = 0,
                        ),
                        PoiEntity(
                            id = "poi-stale",
                            mapId = "urzikstan",
                            modeId = "BATTLE_ROYALE",
                            name = "Seasonal Gate",
                            category = "BUNKER",
                            sector = "E1",
                            normalizedX = 0.5,
                            normalizedY = 0.1,
                            sourceId = "src-official",
                            verificationStatus = "VERIFIED",
                            dataOrigin = "OFFICIAL",
                            patchId = "season-0",
                            dataVersion = 5,
                        ),
                    ),
                )
                db.knowledgeDao().upsertBunkerIntel(
                    listOf(
                        BunkerIntelEntity(
                            id = "intel-obs",
                            poiId = "poi-obs",
                            accessType = "STATIC_CODE",
                            accessCode = "4455",
                            instructions = "Lokale Beobachtung",
                            patchId = "season-1-reloaded",
                            validityType = "STATIC",
                            sourceId = null,
                            confidence = "B",
                            verificationStatus = "USER_OBSERVED",
                            dataOrigin = "USER_OBSERVATION",
                            verifiedAt = "2026-12-05",
                            dataVersion = 0,
                        ),
                        BunkerIntelEntity(
                            id = "intel-ai",
                            poiId = "poi-ai",
                            accessType = "SEASONAL_CODE",
                            accessCode = "7788",
                            instructions = "Unbestätigte KI-Hypothese",
                            patchId = "season-1-reloaded",
                            validityType = "SEASONAL",
                            sourceId = null,
                            confidence = "C",
                            verificationStatus = "UNVERIFIED",
                            dataOrigin = "AI_UNVERIFIED",
                            verifiedAt = "2026-12-05",
                            dataVersion = 0,
                        ),
                        BunkerIntelEntity(
                            id = "intel-stale",
                            poiId = "poi-stale",
                            accessType = "SEASONAL_CODE",
                            accessCode = "3344",
                            instructions = "Alter Saison-Code",
                            patchId = "season-0",
                            validityType = "SEASONAL",
                            sourceId = "src-official",
                            confidence = "A",
                            verificationStatus = "VERIFIED",
                            dataOrigin = "OFFICIAL",
                            verifiedAt = "2026-10-01",
                            dataVersion = 5,
                        ),
                    ),
                )

                val engine = createEngine(db)

                val obsResult = engine.analyze("Depot Lock\n4455", "urzikstan", GameMode.BattleRoyale)
                assertEquals(ScannerTrustStatus.OBSERVATION, obsResult.trustStatus)
                assertFalse(obsResult.extractedCodes.single().matchesVerifiedRecord)
                assertTrue(ScannerAnalysisIssue.UNVERIFIED_ONLY in obsResult.issues)

                val aiResult = engine.analyze("Silo Hint\n7788", "urzikstan", GameMode.BattleRoyale)
                assertEquals(ScannerTrustStatus.UNVERIFIED, aiResult.trustStatus)
                assertFalse(aiResult.extractedCodes.single().matchesVerifiedRecord)

                val staleResult = engine.analyze("Seasonal Gate\n3344", "urzikstan", GameMode.BattleRoyale)
                assertTrue(ScannerAnalysisIssue.STALE_PATCH_WARNING in staleResult.issues)
                assertEquals(
                    ScannerTrustStatus.UNVERIFIED,
                    staleResult.matches.single().intelEntries.single().trustStatus,
                )
                assertFalse(staleResult.extractedCodes.single().matchesVerifiedRecord)
            } finally {
                db.close()
            }
        }
    }

    @Test
    fun dynamicPerMatchCodeWarnsAndNeverConfirmsStaticCode() {
        runBlocking {
            val context = InstrumentationRegistry.getInstrumentation().targetContext
            val db = createInMemoryDb(context)
            try {
                seedBaseState(db, patchId = "season-1-reloaded")
                db.knowledgeDao().upsertPois(
                    listOf(
                        PoiEntity(
                            id = "poi-bunker-07",
                            mapId = "urzikstan",
                            modeId = "BATTLE_ROYALE",
                            name = "Bunker 07",
                            category = "BUNKER",
                            sector = "F5",
                            normalizedX = 0.72,
                            normalizedY = 0.61,
                            sourceId = "src-official",
                            verificationStatus = "VERIFIED",
                            dataOrigin = "OFFICIAL",
                            patchId = "season-1-reloaded",
                            dataVersion = 6,
                        ),
                    ),
                )
                db.knowledgeDao().upsertBunkerIntel(
                    listOf(
                        BunkerIntelEntity(
                            id = "intel-bunker-07",
                            poiId = "poi-bunker-07",
                            accessType = "DYNAMIC_MATCH_CODE",
                            accessCode = "5511",
                            instructions = "Code ändert sich in jedem Match anhand der Zifferntafeln",
                            patchId = "season-1-reloaded",
                            validityType = "DYNAMIC",
                            sourceId = "src-official",
                            confidence = "A",
                            verificationStatus = "VERIFIED",
                            dataOrigin = "OFFICIAL",
                            verifiedAt = "2026-12-05",
                            dataVersion = 6,
                        ),
                    ),
                )

                val engine = createEngine(db)
                val result = engine.analyze("Bunker 07\nKeypad 5511", "urzikstan", GameMode.BattleRoyale)

                assertTrue(ScannerAnalysisIssue.DYNAMIC_CODE_WARNING in result.issues)
                assertFalse(result.extractedCodes.single().matchesVerifiedRecord)
                assertTrue(result.matches.single().intelEntries.single().intel.isDynamicPerMatch)
            } finally {
                db.close()
            }
        }
    }

    @Test
    fun conflictingCodesTriggerContradictionAndDowngradeTrust() {
        runBlocking {
            val context = InstrumentationRegistry.getInstrumentation().targetContext
            val db = createInMemoryDb(context)
            try {
                seedBaseState(db, patchId = "season-1-reloaded")
                db.knowledgeDao().upsertPois(
                    listOf(
                        PoiEntity(
                            id = "poi-bunker-conflict",
                            mapId = "urzikstan",
                            modeId = "BATTLE_ROYALE",
                            name = "Bunker Alpha",
                            category = "BUNKER",
                            sector = "A1",
                            normalizedX = 0.15,
                            normalizedY = 0.18,
                            sourceId = "src-official",
                            verificationStatus = "VERIFIED",
                            dataOrigin = "OFFICIAL",
                            patchId = "season-1-reloaded",
                            dataVersion = 6,
                        ),
                    ),
                )
                db.knowledgeDao().upsertBunkerIntel(
                    listOf(
                        BunkerIntelEntity(
                            id = "intel-alpha-1",
                            poiId = "poi-bunker-conflict",
                            accessType = "STATIC_CODE",
                            accessCode = "112233",
                            instructions = "Offizieller Code",
                            patchId = "season-1-reloaded",
                            validityType = "STATIC",
                            sourceId = "src-official",
                            confidence = "A",
                            verificationStatus = "VERIFIED",
                            dataOrigin = "OFFICIAL",
                            verifiedAt = "2026-12-05",
                            dataVersion = 6,
                        ),
                    ),
                )

                val engine = createEngine(db)
                val scannedMismatch = engine.analyze(
                    rawText = "Bunker Alpha\n998877",
                    activeMapId = "urzikstan",
                    activeMode = GameMode.BattleRoyale,
                )
                assertTrue(ScannerAnalysisIssue.CONFLICTING_INTEL in scannedMismatch.issues)
                assertTrue(scannedMismatch.matches.single().hasContradiction)
                assertEquals(ScannerTrustStatus.UNVERIFIED, scannedMismatch.trustStatus)
                assertFalse(scannedMismatch.extractedCodes.single().matchesVerifiedRecord)

                db.knowledgeDao().upsertSingleBunkerIntel(
                    BunkerIntelEntity(
                        id = "intel-alpha-2",
                        poiId = "poi-bunker-conflict",
                        accessType = "STATIC_CODE",
                        accessCode = "445566",
                        instructions = "Zweiter abweichender offizieller Code",
                        patchId = "season-1-reloaded",
                        validityType = "STATIC",
                        sourceId = "src-official",
                        confidence = "A",
                        verificationStatus = "VERIFIED",
                        dataOrigin = "OFFICIAL",
                        verifiedAt = "2026-12-05",
                        dataVersion = 6,
                    ),
                )

                val internalConflict = engine.analyze(
                    rawText = "Bunker Alpha",
                    activeMapId = "urzikstan",
                    activeMode = GameMode.BattleRoyale,
                )
                assertTrue(ScannerAnalysisIssue.CONFLICTING_INTEL in internalConflict.issues)
                assertTrue(internalConflict.matches.single().hasContradiction)
                assertEquals(ScannerTrustStatus.UNVERIFIED, internalConflict.trustStatus)
            } finally {
                db.close()
            }
        }
    }

    @Test
    fun multipleMatchesMultipleCodesAndCrossMapFallbackAreDetectedCleanly() {
        runBlocking {
            val context = InstrumentationRegistry.getInstrumentation().targetContext
            val db = createInMemoryDb(context)
            try {
                seedBaseState(db, patchId = "season-1-reloaded")
                db.knowledgeDao().upsertPois(
                    listOf(
                        PoiEntity(
                            id = "poi-secret-n",
                            mapId = "urzikstan",
                            modeId = "BATTLE_ROYALE",
                            name = "Secret Room North",
                            category = "SECRET_ROOM",
                            sector = "D1",
                            normalizedX = 0.4,
                            normalizedY = 0.2,
                            sourceId = "src-official",
                            verificationStatus = "VERIFIED",
                            dataOrigin = "OFFICIAL",
                            patchId = "season-1-reloaded",
                            dataVersion = 6,
                        ),
                        PoiEntity(
                            id = "poi-secret-s",
                            mapId = "urzikstan",
                            modeId = "BATTLE_ROYALE",
                            name = "Secret Room South",
                            category = "SECRET_ROOM",
                            sector = "D8",
                            normalizedX = 0.4,
                            normalizedY = 0.8,
                            sourceId = "src-official",
                            verificationStatus = "VERIFIED",
                            dataOrigin = "OFFICIAL",
                            patchId = "season-1-reloaded",
                            dataVersion = 6,
                        ),
                        PoiEntity(
                            id = "poi-rebirth-bio",
                            mapId = "rebirth-island",
                            modeId = "RESURGENCE",
                            name = "Bioweapons Vault",
                            category = "SECRET_ROOM",
                            sector = "E2",
                            normalizedX = 0.55,
                            normalizedY = 0.25,
                            sourceId = "src-official",
                            verificationStatus = "VERIFIED",
                            dataOrigin = "OFFICIAL",
                            patchId = "season-1-reloaded",
                            dataVersion = 6,
                        ),
                    ),
                )

                val engine = createEngine(db)
                val multiResult = engine.analyze(
                    rawText = "Secret Room\n1234 / 5678",
                    activeMapId = "urzikstan",
                    activeMode = GameMode.BattleRoyale,
                )
                assertTrue(ScannerAnalysisIssue.MULTIPLE_CANDIDATES_MATCHED in multiResult.issues)
                assertTrue(ScannerAnalysisIssue.MULTIPLE_CODES_DETECTED in multiResult.issues)
                assertEquals(2, multiResult.matches.size)
                assertEquals(2, multiResult.extractedCodes.size)
                assertTrue(multiResult.extractedCodes.all { it.isUncertain })

                val crossMapResult = engine.analyze(
                    rawText = "Bioweapons Vault",
                    activeMapId = "urzikstan",
                    activeMode = GameMode.BattleRoyale,
                )
                assertEquals(1, crossMapResult.matches.size)
                assertTrue(crossMapResult.matches.single().isOtherMap)
                assertEquals("poi-rebirth-bio", crossMapResult.matches.single().poi?.id)
            } finally {
                db.close()
            }
        }
    }

    @Test
    fun handlesCameraErrorsBlurryReadsAndManualEditOverrides() {
        runBlocking {
            val context = InstrumentationRegistry.getInstrumentation().targetContext
            val db = createInMemoryDb(context)
            try {
                seedBaseState(db, patchId = "season-1-reloaded")
                db.knowledgeDao().upsertPois(
                    listOf(
                        PoiEntity(
                            id = "poi-bunker-04",
                            mapId = "urzikstan",
                            modeId = "BATTLE_ROYALE",
                            name = "Bunker 04",
                            category = "BUNKER",
                            sector = "D2",
                            normalizedX = 0.42,
                            normalizedY = 0.29,
                            sourceId = "src-official",
                            verificationStatus = "VERIFIED",
                            dataOrigin = "OFFICIAL",
                            patchId = "season-1-reloaded",
                            dataVersion = 6,
                        ),
                    ),
                )

                val engine = createEngine(db)

                val cameraError = engine.analyze(
                    rawText = "Bunker 04",
                    activeMapId = "urzikstan",
                    activeMode = GameMode.BattleRoyale,
                    hadCameraOrOcrError = true,
                    isEditedInput = false,
                )
                assertEquals(ScannerReadQuality.CAMERA_ERROR, cameraError.readQuality)
                assertEquals(ScannerTrustStatus.UNKNOWN, cameraError.trustStatus)
                assertTrue(ScannerAnalysisIssue.CAMERA_OR_OCR_ERROR in cameraError.issues)
                assertTrue(cameraError.matches.isEmpty())

                val editedOverride = engine.analyze(
                    rawText = "Bunker 04",
                    activeMapId = "urzikstan",
                    activeMode = GameMode.BattleRoyale,
                    hadCameraOrOcrError = true,
                    isEditedInput = true,
                )
                assertEquals(ScannerReadQuality.GOOD, editedOverride.readQuality)
                assertEquals(ScannerTrustStatus.VERIFIED, editedOverride.trustStatus)
                assertEquals("poi-bunker-04", editedOverride.matches.single().poi?.id)

                val blurryRead = engine.analyze(
                    rawText = "### ??? ///",
                    activeMapId = "urzikstan",
                    activeMode = GameMode.BattleRoyale,
                )
                assertEquals(ScannerReadQuality.UNREADABLE, blurryRead.readQuality)
                assertEquals(ScannerTrustStatus.UNKNOWN, blurryRead.trustStatus)
                assertTrue(ScannerAnalysisIssue.UNREADABLE_OR_BLURRY in blurryRead.issues)
                assertTrue(blurryRead.extractedCodes.isEmpty())
            } finally {
                db.close()
            }
        }
    }

    @Test
    fun endToEndStabilizerLatchAndSeededCatalogConnectToKnowledgeEngine() {
        runBlocking {
            val context = InstrumentationRegistry.getInstrumentation().targetContext
            val db = createInMemoryDb(context)
            try {
                val syncRepo = CatalogSyncRepository(
                    database = db,
                    dao = db.catalogDao(),
                    knowledgeDao = db.knowledgeDao(),
                    parser = CatalogPayloadParser(),
                    verifier = CatalogSignatureVerifier(),
                    transport = UnusedCatalogTransport(),
                    stateStore = NoOpSyncStateStore(),
                    clock = object : ClockProvider {
                        override fun nowEpochMs(): Long = 1_765_000_000_000L
                    },
                    config = CatalogSyncConfig("https://zonepulse.example.test/manifest.json", 1),
                )
                val seeder = OfficialCatalogSeeder(context, db.catalogDao(), syncRepo)
                seeder.seedIfOutdated()

                db.knowledgeDao().upsertPois(
                    listOf(
                        PoiEntity(
                            id = "poi-verdansk-bunker-11",
                            mapId = "verdansk-br",
                            modeId = "BATTLE_ROYALE",
                            name = "Bunker 11",
                            category = "BUNKER",
                            sector = "E1",
                            normalizedX = 0.48,
                            normalizedY = 0.14,
                            sourceId = "cod-season-1",
                            verificationStatus = "VERIFIED",
                            dataOrigin = "OFFICIAL",
                            patchId = OfficialCatalogSeeder.CURRENT_PATCH_ID,
                            dataVersion = 6,
                        ),
                    ),
                )
                db.knowledgeDao().upsertBunkerIntel(
                    listOf(
                        BunkerIntelEntity(
                            id = "intel-verdansk-bunker-11",
                            poiId = "poi-verdansk-bunker-11",
                            accessType = "KEYPAD_AND_PHONES",
                            accessCode = "7193",
                            instructions = "Zifferncode über die aktiven Feldtelefone ermitteln",
                            patchId = OfficialCatalogSeeder.CURRENT_PATCH_ID,
                            validityType = "SEASONAL",
                            sourceId = "cod-season-1",
                            confidence = "A",
                            verificationStatus = "VERIFIED",
                            dataOrigin = "OFFICIAL",
                            verifiedAt = "2026-12-05",
                            dataVersion = 6,
                        ),
                    ),
                )

                val stabilizer = OcrTextStabilizer(requiredMatches = 2)
                val firstFrame = stabilizer.accept("Bunker 11\nKeypad 7193", "12:00:01")
                assertTrue(firstFrame.isStabilizing)

                val confirmedFrame = stabilizer.accept("Bunker 11\nKeypad 7193", "12:00:02")
                assertFalse(confirmedFrame.isStabilizing)

                val latched = OcrReadoutLatch().toggle(confirmedFrame)
                assertTrue(latched.isFrozen)
                val displayed = latched.displayed(OcrCandidateState())

                val engine = createEngine(db)
                val result = engine.analyze(
                    rawText = displayed.literalText.orEmpty(),
                    activeMapId = "verdansk-br",
                    activeMode = GameMode.BattleRoyale,
                    languageCode = "de",
                )

                assertEquals(ScannerReadQuality.GOOD, result.readQuality)
                assertTrue(ScannerObjectCategory.BUNKER in result.detectedCategories)
                assertTrue(ScannerObjectCategory.KEYPAD in result.detectedCategories)
                assertEquals(listOf("7193"), result.extractedCodes.map { it.normalizedDigits })
                assertTrue(result.extractedCodes.single().matchesVerifiedRecord)
                assertEquals("poi-verdansk-bunker-11", result.matches.single().poi?.id)
                assertEquals(ScannerTrustStatus.VERIFIED, result.trustStatus)
            } finally {
                db.close()
            }
        }
    }

    @Test
    fun communityCuratedEntriesReturnCommunityTrustAndNeverVerified() {
        runBlocking {
            val context = InstrumentationRegistry.getInstrumentation().targetContext
            val db = createInMemoryDb(context)
            try {
                seedBaseState(db, patchId = "season-1-reloaded")
                db.knowledgeDao().upsertPois(
                    listOf(
                        PoiEntity(
                            id = "poi-comm-1",
                            mapId = "urzikstan",
                            modeId = "BATTLE_ROYALE",
                            name = "Community Bunker",
                            category = "BUNKER",
                            sector = "G3",
                            normalizedX = 0.65,
                            normalizedY = 0.41,
                            sourceId = null,
                            verificationStatus = "UNVERIFIED",
                            dataOrigin = "COMMUNITY_CURATED",
                            patchId = "season-1-reloaded",
                            dataVersion = 7,
                        ),
                    ),
                )
                db.knowledgeDao().upsertBunkerIntel(
                    listOf(
                        BunkerIntelEntity(
                            id = "intel-comm-1",
                            poiId = "poi-comm-1",
                            accessType = "STATIC_CODE",
                            accessCode = "6543",
                            instructions = "Community curated note",
                            patchId = "season-1-reloaded",
                            validityType = "STATIC",
                            sourceId = null,
                            confidence = "B",
                            verificationStatus = "UNVERIFIED",
                            dataOrigin = "COMMUNITY_CURATED",
                            verifiedAt = "2026-12-05",
                            dataVersion = 7,
                        ),
                    ),
                )
                db.knowledgeDao().upsertMapZone(
                    MapZoneEntity(
                        id = "zone-comm-1",
                        mapId = "urzikstan",
                        modeId = "BATTLE_ROYALE",
                        layerId = "surface",
                        name = "Community Gas Pocket",
                        zoneType = "GAS_RADIATION",
                        shapeType = "CIRCLE",
                        geometryJson = """{"cx":0.5,"cy":0.5,"radius":0.15}""",
                        centerX = 0.5,
                        centerY = 0.5,
                        radius = 0.15,
                        colorToken = "amber",
                        notes = "Community report",
                        sourceId = null,
                        verificationStatus = "UNVERIFIED",
                        dataOrigin = "COMMUNITY_CURATED",
                        patchId = "season-1-reloaded",
                        updatedAt = "2026-12-05",
                        dataVersion = 7,
                    ),
                )
                db.knowledgeDao().upsertAliases(
                    listOf(
                        RecognitionAliasEntity(
                            id = "alias-zone-comm",
                            canonicalTerm = "Community Gas Pocket",
                            alternativeSpellings = "Gas Pocket North",
                            targetId = "zone-comm-1",
                            targetType = "MAP_ZONE",
                            recognitionType = "OCR_TEXT",
                            languageCode = "all",
                            dataOrigin = "COMMUNITY_CURATED",
                            verificationStatus = "UNVERIFIED",
                            sourceId = null,
                            dataVersion = 7,
                        ),
                    ),
                )

                val engine = createEngine(db)
                val poiResult = engine.analyze(
                    rawText = "Community Bunker\n6543",
                    activeMapId = "urzikstan",
                    activeMode = GameMode.BattleRoyale,
                )
                assertEquals(ScannerTrustStatus.COMMUNITY, poiResult.trustStatus)
                assertTrue(ScannerAnalysisIssue.UNVERIFIED_ONLY in poiResult.issues)
                assertFalse(poiResult.extractedCodes.single().matchesVerifiedRecord)
                assertEquals(ScannerTrustStatus.COMMUNITY, poiResult.matches.single().trustStatus)

                val zoneResult = engine.analyze(
                    rawText = "Gas Pocket North",
                    activeMapId = "urzikstan",
                    activeMode = GameMode.BattleRoyale,
                )
                assertEquals(ScannerTrustStatus.COMMUNITY, zoneResult.trustStatus)
                assertEquals("MAP_ZONE:zone-comm-1", zoneResult.matches.single().id)
            } finally {
                db.close()
            }
        }
    }

    private suspend fun seedBaseState(db: ZonePulseDatabase, patchId: String) {
        db.catalogDao().upsertSources(
            listOf(
                ContentSourceEntity(
                    id = "src-official",
                    url = "https://zonepulse.example.test/official",
                    publisher = "Call of Duty Official",
                    checkedAt = "2026-12-05",
                ),
            ),
        )
        db.catalogDao().setCatalogState(
            CatalogStateEntity(
                version = 6,
                patchId = patchId,
                patchLabel = "Season 1 Reloaded",
                updatedAt = "2026-12-05",
            ),
        )
        db.catalogDao().insertMaps(
            listOf(
                GameMapEntity("urzikstan", "Urzikstan", "BATTLE_ROYALE", "Battle Royale", "src-official", 6),
                GameMapEntity("rebirth-island", "Rebirth Island", "RESURGENCE", "Resurgence", "src-official", 6),
            ),
        )
    }

    private fun createEngine(db: ZonePulseDatabase): ScannerIntelligenceEngine {
        val knowledgeRepository = RoomKnowledgeRepository(db.knowledgeDao(), db.catalogDao())
        val catalogRepository = CatalogRepository(db, db.catalogDao())
        return ScannerIntelligenceEngine(knowledgeRepository, catalogRepository)
    }

    private fun createInMemoryDb(context: Context): ZonePulseDatabase =
        Room.inMemoryDatabaseBuilder(context, ZonePulseDatabase::class.java)
            .allowMainThreadQueries()
            .build()

    private class NoOpSyncStateStore : CatalogSyncStateStore {
        private val _state = MutableStateFlow(
            CatalogSyncSnapshot(CatalogSyncStatus.SEEDED, 0, 0L, 0L, null),
        )
        override val syncState: StateFlow<CatalogSyncSnapshot> = _state
        override fun getEtag(): String? = null
        override fun saveEtag(etag: String?) = Unit
        override fun getLastAttemptEpochMs(): Long = 0L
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

    private class UnusedCatalogTransport : CatalogTransport {
        override fun fetchManifest(url: String, etag: String?): ManifestFetchResponse =
            error("Network transport must not be called during offline scanner tests")

        override fun fetchBytes(url: String): ByteArray =
            error("Network transport must not be called during offline scanner tests")
    }
}
