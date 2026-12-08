package com.zonepulse.app.data

import com.zonepulse.app.data.sync.CatalogBootstrapState
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.runBlocking
import org.json.JSONException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException

class OfficialCatalogSeederTest {

    private class FakeSeedBackend(
        var catalogVersion: Int? = null,
        var catalogState: CatalogStateEntity? = null,
        var weaponCount: Int = 0,
        var readHandler: () -> ByteArray = { "{}".toByteArray() },
        var importHandler: (ByteArray, Boolean) -> Unit = { _, _ -> },
    ) : CatalogSeedBackend {
        var importCalls: Int = 0
        var lastAllowSameVersion: Boolean? = null

        override suspend fun getCatalogVersion(): Int? = catalogVersion
        override suspend fun getCatalogState(): CatalogStateEntity? = catalogState
        override suspend fun getWeaponCount(): Int = weaponCount
        override suspend fun readSeedBytes(): ByteArray = readHandler()
        override suspend fun importSeedBytes(rawBytes: ByteArray, allowSameVersion: Boolean) {
            importCalls++
            lastAllowSameVersion = allowSameVersion
            importHandler(rawBytes, allowSameVersion)
        }
    }

    @Test
    fun offlineFirstStartSeedsCatalogAndEmitsReady() = runBlocking {
        val realBackend = FakeSeedBackend()
        realBackend.importHandler = { _, _ ->
            realBackend.catalogVersion = OfficialCatalogSeeder.VERSION
            realBackend.catalogState = CatalogStateEntity(
                version = OfficialCatalogSeeder.VERSION,
                patchId = OfficialCatalogSeeder.CURRENT_PATCH_ID,
                patchLabel = "Season 1 Reloaded",
                updatedAt = "2026-12-05",
            )
            realBackend.weaponCount = 14
        }

        val seeder = OfficialCatalogSeeder(realBackend, delayFn = {})
        val result = seeder.seedWithAutoRetry()

        assertTrue(result is CatalogBootstrapState.Ready)
        val ready = result as CatalogBootstrapState.Ready
        assertEquals(OfficialCatalogSeeder.VERSION, ready.catalogVersion)
        assertEquals(14, ready.weaponCount)
        assertFalse(ready.hadSeedErrorWithCachedFallback)
        assertEquals(1, realBackend.importCalls)
        assertEquals(ready, seeder.bootstrapState.value)
    }

    @Test
    fun transientSeedFailuresAutoRetryAndRecoverToReady() = runBlocking {
        val delays = mutableListOf<Long>()
        var attempt = 0
        val backend = FakeSeedBackend()
        backend.importHandler = { _, _ ->
            attempt++
            if (attempt < 3) {
                throw IOException("Simulated transient I/O #$attempt")
            }
            backend.catalogVersion = OfficialCatalogSeeder.VERSION
            backend.catalogState = CatalogStateEntity(
                version = OfficialCatalogSeeder.VERSION,
                patchId = OfficialCatalogSeeder.CURRENT_PATCH_ID,
                patchLabel = "Season 1 Reloaded",
                updatedAt = "2026-12-05",
            )
            backend.weaponCount = 14
        }

        val seeder = OfficialCatalogSeeder(backend, delayFn = { delays += it })
        val result = seeder.seedWithAutoRetry(maxAttempts = 3)

        assertTrue(result is CatalogBootstrapState.Ready)
        assertEquals(3, attempt)
        assertEquals(listOf(250L, 500L), delays)
    }

    @Test
    fun failedInitialSeedEmitsFailedAndManualRetryRecovers() = runBlocking {
        var shouldFail = true
        val backend = FakeSeedBackend()
        backend.readHandler = {
            if (shouldFail) throw IOException("Asset stream temporarily unavailable")
            "{}".toByteArray()
        }
        backend.importHandler = { _, _ ->
            backend.catalogVersion = OfficialCatalogSeeder.VERSION
            backend.catalogState = CatalogStateEntity(
                version = OfficialCatalogSeeder.VERSION,
                patchId = OfficialCatalogSeeder.CURRENT_PATCH_ID,
                patchLabel = "Season 1 Reloaded",
                updatedAt = "2026-12-05",
            )
            backend.weaponCount = 14
        }

        val seeder = OfficialCatalogSeeder(backend, delayFn = {})
        val failed = seeder.seedWithAutoRetry(maxAttempts = 2)

        assertTrue(failed is CatalogBootstrapState.Failed)
        assertEquals(2, (failed as CatalogBootstrapState.Failed).attemptCount)
        assertEquals(failed, seeder.bootstrapState.value)

        shouldFail = false
        val recovered = seeder.retrySeed()

        assertTrue(recovered is CatalogBootstrapState.Ready)
        assertEquals(14, (recovered as CatalogBootstrapState.Ready).weaponCount)
    }

    @Test
    fun nonRetryableFormatErrorStopsImmediatelyWithoutBackoff() = runBlocking {
        val delays = mutableListOf<Long>()
        val backend = FakeSeedBackend(
            importHandler = { _, _ -> throw JSONException("Corrupt seed JSON") },
        )

        val seeder = OfficialCatalogSeeder(backend, delayFn = { delays += it })
        val result = seeder.seedWithAutoRetry(maxAttempts = 3)

        assertTrue(result is CatalogBootstrapState.Failed)
        assertEquals(1, (result as CatalogBootstrapState.Failed).attemptCount)
        assertTrue(delays.isEmpty())
    }

    @Test
    fun emptyWeaponsDespiteMatchingVersionTriggersIntegrityReseed() = runBlocking {
        val backend = FakeSeedBackend(
            catalogVersion = OfficialCatalogSeeder.VERSION,
            catalogState = CatalogStateEntity(
                version = OfficialCatalogSeeder.VERSION,
                patchId = OfficialCatalogSeeder.CURRENT_PATCH_ID,
                patchLabel = "Season 1 Reloaded",
                updatedAt = "2026-12-05",
            ),
            weaponCount = 0,
        )
        backend.importHandler = { _, allowSame ->
            assertTrue(allowSame)
            backend.weaponCount = 14
        }

        val seeder = OfficialCatalogSeeder(backend, delayFn = {})
        val result = seeder.seedWithAutoRetry()

        assertTrue(result is CatalogBootstrapState.Ready)
        assertEquals(1, backend.importCalls)
        assertEquals(true, backend.lastAllowSameVersion)
        assertEquals(14, (result as CatalogBootstrapState.Ready).weaponCount)
    }

    @Test
    fun upgradeFailurePreservesExistingOfflineCache() = runBlocking {
        val backend = FakeSeedBackend(
            catalogVersion = OfficialCatalogSeeder.VERSION - 1,
            catalogState = CatalogStateEntity(
                version = OfficialCatalogSeeder.VERSION - 1,
                patchId = OfficialCatalogSeeder.CURRENT_PATCH_ID,
                patchLabel = "Season 1 Reloaded",
                updatedAt = "2026-12-04",
            ),
            weaponCount = 12,
            importHandler = { _, _ -> throw IOException("Upgrade read error") },
        )

        val seeder = OfficialCatalogSeeder(backend, delayFn = {})
        val result = seeder.seedWithAutoRetry(maxAttempts = 2)

        assertTrue(result is CatalogBootstrapState.Ready)
        val ready = result as CatalogBootstrapState.Ready
        assertTrue(ready.hadSeedErrorWithCachedFallback)
        assertEquals(12, ready.weaponCount)
    }

    @Test
    fun concurrentCallsExecuteSingleFlightImportOnlyOnce() = runBlocking {
        val backend = FakeSeedBackend()
        backend.importHandler = { _, _ ->
            backend.catalogVersion = OfficialCatalogSeeder.VERSION
            backend.catalogState = CatalogStateEntity(
                version = OfficialCatalogSeeder.VERSION,
                patchId = OfficialCatalogSeeder.CURRENT_PATCH_ID,
                patchLabel = "Season 1 Reloaded",
                updatedAt = "2026-12-05",
            )
            backend.weaponCount = 14
        }

        val seeder = OfficialCatalogSeeder(backend, delayFn = {})
        val results = listOf(
            async { seeder.seedWithAutoRetry() },
            async { seeder.seedWithAutoRetry() },
            async { seeder.seedIfOutdated() },
        ).awaitAll()

        assertEquals(1, backend.importCalls)
        assertTrue(results.all { it is CatalogBootstrapState.Ready })
    }
}
