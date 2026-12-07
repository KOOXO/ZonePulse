package com.zonepulse.app.scanner

import android.content.Context
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.zonepulse.app.data.CatalogRepository
import com.zonepulse.app.data.CatalogStateEntity
import com.zonepulse.app.data.ContentSourceEntity
import com.zonepulse.app.data.GameMapEntity
import com.zonepulse.app.data.GameMode
import com.zonepulse.app.data.ZonePulseDatabase
import com.zonepulse.app.data.knowledge.BunkerAccessType
import com.zonepulse.app.data.knowledge.CodeValidityScope
import com.zonepulse.app.data.knowledge.ObservationDeleteResult
import com.zonepulse.app.data.knowledge.PoiCategory
import com.zonepulse.app.data.knowledge.RoomKnowledgeRepository
import com.zonepulse.app.data.map.AssetMapGeometryRepository
import com.zonepulse.app.data.map.MapGeometryJsonParser
import com.zonepulse.app.data.prefs.DataStoreUserStateRepository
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
import com.zonepulse.app.ui.scanner.buildHistoricalScanSnapshot
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

@RunWith(AndroidJUnit4::class)
class ScannerAndMapIntegrationInstrumentationTest {

    private lateinit var context: Context
    private lateinit var db: ZonePulseDatabase
    private lateinit var knowledgeRepo: RoomKnowledgeRepository
    private lateinit var syncRepo: CatalogSyncRepository
    private lateinit var engine: ScannerIntelligenceEngine
    private lateinit var reevaluator: HistoricalScanReevaluator
    private lateinit var mapGeometryRepo: AssetMapGeometryRepository
    private lateinit var dataStoreScope: CoroutineScope
    private lateinit var userStateRepo: DataStoreUserStateRepository
    private lateinit var tempPrefsFile: File

    @Before
    fun setup() {
        context = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(context, ZonePulseDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        knowledgeRepo = RoomKnowledgeRepository(db.knowledgeDao(), db.catalogDao())
        syncRepo = CatalogSyncRepository(
            database = db,
            dao = db.catalogDao(),
            parser = CatalogPayloadParser(),
            verifier = CatalogSignatureVerifier(),
            transport = UnusedCatalogTransport(),
            stateStore = NoOpSyncStateStore(),
            clock = object : ClockProvider {
                override fun nowEpochMs(): Long = 1_700_000_000_000L
            },
            config = CatalogSyncConfig(),
        )
        engine = ScannerIntelligenceEngine(knowledgeRepo, CatalogRepository(db, db.catalogDao()))
        reevaluator = HistoricalScanReevaluator(knowledgeRepo, engine)
        mapGeometryRepo = AssetMapGeometryRepository(context, MapGeometryJsonParser())
        dataStoreScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        tempPrefsFile = File(context.filesDir, "test_m3_${System.nanoTime()}.preferences_pb")
        val dataStore = PreferenceDataStoreFactory.create(
            scope = dataStoreScope,
            produceFile = { tempPrefsFile },
        )
        userStateRepo = DataStoreUserStateRepository(dataStore)
    }

    @After
    fun teardown() {
        dataStoreScope.cancel()
        tempPrefsFile.delete()
        db.close()
    }

    @Test
    fun scannerSnapshotPersistsInDataStoreAndReevaluatesPatchMismatchWithoutPromotion() = runBlocking {
        val payloadJson = """
            {
              "schemaVersion": 1,
              "catalogVersion": 1,
              "patchId": "s1-live",
              "patchLabel": "Season 1",
              "updatedAt": "2026-12-01",
              "sources": [
                { "id": "src-comm", "title": "Comm Guide", "publisher": "Community", "url": "https://example.org", "checkedAt": "2026-12-01" }
              ],
              "maps": [
                { "id": "hajin-dmz", "modeId": "DMZ", "name": "Hajin", "description": "DMZ", "sourceId": "src-comm" }
              ],
              "apexAttachments": [],
              "weapons": [],
              "weaponAttachments": [],
              "compatibility": [],
              "builds": [],
              "pois": [
                { "id": "poi-comm", "mapId": "hajin-dmz", "modeId": "DMZ", "name": "Bunker 09", "category": "BUNKER", "sector": "E5", "layerId": "surface", "dataOrigin": "COMMUNITY_CURATED", "verificationStatus": "UNVERIFIED", "patchId": "s1-live", "sourceId": "src-comm" }
              ],
              "bunkerIntel": [
                { "id": "intel-comm", "poiId": "poi-comm", "accessType": "SEASONAL_CODE", "accessCode": "8841", "instructions": "Keypad", "patchId": "s1-live", "validityType": "SEASONAL", "confidence": "B", "verificationStatus": "UNVERIFIED", "dataOrigin": "COMMUNITY_CURATED", "verifiedAt": "2026-12-01", "sourceId": "src-comm" }
              ]
            }
        """.trimIndent()
        syncRepo.importFromCatalogBytes(payloadJson.toByteArray(Charsets.UTF_8))

        val scanResult = engine.analyze(
            rawText = "Bunker 09 8841",
            activeMapId = "hajin-dmz",
            activeMode = GameMode.Dmz,
            languageCode = "en",
        )
        assertEquals(ScannerTrustStatus.COMMUNITY, scanResult.trustStatus)

        val snapshot = buildHistoricalScanSnapshot(
            rawText = "Bunker 09 8841",
            activeMapId = "hajin-dmz",
            activeMode = GameMode.Dmz,
            patchIdAtScan = "s1-live",
            intelResult = scanResult,
        )
        userStateRepo.appendScanSnapshot(snapshot)

        val saved = userStateRepo.userState.first().scanHistory
        assertEquals(1, saved.size)
        assertEquals("COMMUNITY", saved.first().trustStatusAtScan)

        // Simulate active patch advancing to s2-live
        db.catalogDao().setCatalogState(
            CatalogStateEntity(
                version = 2,
                patchId = "s2-live",
                patchLabel = "Season 2",
                updatedAt = "2026-12-10",
            ),
        )
        val reevaluated = reevaluator.reevaluate(saved.first(), activePatchId = "s2-live", languageCode = "en")
        assertTrue(reevaluated.isPatchMismatch)
        assertFalse(reevaluated.liveTrustStatus == ScannerTrustStatus.VERIFIED)
        assertEquals(ScannerTrustStatus.UNVERIFIED, reevaluated.liveTrustStatus)
    }

    @Test
    fun interactiveMapPinPlacementAndGuardedDeletionRespectOriginAndGridProvenance() = runBlocking {
        db.catalogDao().upsertSources(
            listOf(
                ContentSourceEntity(
                    id = "src-comm",
                    url = "https://example.org",
                    publisher = "Community",
                    checkedAt = "2026-12-01",
                ),
            ),
        )
        db.catalogDao().insertMaps(
            listOf(
                GameMapEntity(
                    id = "hajin-dmz",
                    name = "Hajin",
                    modeId = "DMZ",
                    description = "DMZ",
                    sourceId = "src-comm",
                    dataVersion = 1,
                ),
            ),
        )

        val pkg = mapGeometryRepo.getRenderableGeometry("hajin-dmz", "DMZ")
        assertNotNull(pkg)
        assertTrue(pkg!!.isGridOnlyFallback)
        assertTrue(pkg.vectorLayers.isEmpty())

        knowledgeRepo.saveUnverifiedPoiObservation(
            id = "user-pin-map-1",
            mapId = "hajin-dmz",
            modeId = "DMZ",
            name = "My Grid Bunker",
            category = PoiCategory.BUNKER,
            sector = "C4",
            normalizedX = 0.25,
            normalizedY = 0.35,
            isAiSuggestion = false,
            patchId = "s1-live",
            layerId = "underground",
            notes = "Sublevel door",
        )
        knowledgeRepo.saveUnverifiedBunkerObservation(
            id = "user-note-map-1",
            poiId = "user-pin-map-1",
            accessType = BunkerAccessType.DYNAMIC_MATCH_CODE,
            accessCode = "1920",
            instructions = "Per-match terminal",
            patchId = "s1-live",
            validityType = CodeValidityScope.DYNAMIC,
            observedAt = "2026-12-05",
            isAiSuggestion = false,
        )

        val undergroundPois = knowledgeRepo.observePoisSeparated("hajin-dmz", "DMZ", "underground").first()
        assertTrue(undergroundPois.officialVerified.isEmpty())
        assertEquals(1, undergroundPois.unverifiedObservations.size)
        assertEquals(0.25, undergroundPois.unverifiedObservations.first().normalizedX!!, 1e-6)

        val deleteResult = knowledgeRepo.deleteUserPoiObservation("user-pin-map-1")
        assertEquals(ObservationDeleteResult.DELETED, deleteResult)
        val afterDelete = knowledgeRepo.observePoisSeparated("hajin-dmz", "DMZ", "underground").first()
        assertTrue(afterDelete.unverifiedObservations.isEmpty())
    }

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
            error("Network transport must not be called during offline integration tests")

        override fun fetchBytes(url: String): ByteArray =
            error("Network transport must not be called during offline integration tests")
    }
}
