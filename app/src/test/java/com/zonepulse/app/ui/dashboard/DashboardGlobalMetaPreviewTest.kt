package com.zonepulse.app.ui.dashboard

import com.zonepulse.app.data.CatalogStateEntity
import com.zonepulse.app.data.GameMode
import com.zonepulse.app.data.MetaRankingEntity
import com.zonepulse.app.data.PatchChangeEntryEntity
import com.zonepulse.app.data.WeaponBuildEntity
import com.zonepulse.app.data.WeaponEntity
import com.zonepulse.app.data.sync.CatalogBootstrapState
import com.zonepulse.app.data.sync.CatalogSyncSnapshot
import com.zonepulse.app.data.sync.CatalogSyncStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DashboardGlobalMetaPreviewTest {

    private val weapons = listOf(
        WeaponEntity("axion", "Axion", "AR", null, "src", 6),
        WeaponEntity("ppsh-41", "PPSh-41", "SMG", null, "src", 6),
        WeaponEntity("patriot-xmr", "Patriot XMR", "AR", null, "src", 6),
        WeaponEntity("cronen-osprey", "Cronen Osprey", "AR", null, "src", 6),
    )

    private val rankings = listOf(
        MetaRankingEntity("BATTLE_ROYALE", "LONG_RANGE", 4, "cronen-osprey", null, "season-1-reloaded", "", "B-TIER", "src", "2026-12-05", "APPROVED", 6),
        MetaRankingEntity("BATTLE_ROYALE", "CLOSE", 2, "ppsh-41", "b2", "season-1-reloaded", "Close Meta", "S-TIER", "src", "2026-12-05", "APPROVED", 6),
        MetaRankingEntity("BATTLE_ROYALE", "LONG_RANGE", 1, "axion", "b1", "season-1-reloaded", "Long-Range King", "S-TIER", "src", "2026-12-05", "APPROVED", 6),
        MetaRankingEntity("BATTLE_ROYALE", "LONG_RANGE", 3, "patriot-xmr", null, "season-1-reloaded", "", "A-TIER", "src", "2026-12-05", "APPROVED", 6),
    )

    private val builds = listOf(
        WeaponBuildEntity(
            id = "b1",
            weaponId = "axion",
            modeId = "BATTLE_ROYALE",
            roleId = "LONG_RANGE",
            patchId = "season-1-reloaded",
            label = "Axion Long Range",
            evidenceType = "OFFICIAL",
            status = "APPROVED",
            sourceId = "src",
            lastVerifiedAt = "2026-12-05",
            dataVersion = 6,
            focusLabel = "Low recoil",
        ),
        WeaponBuildEntity(
            id = "b2",
            weaponId = "ppsh-41",
            modeId = "BATTLE_ROYALE",
            roleId = "CLOSE",
            patchId = "season-1-reloaded",
            label = "PPSh Close",
            evidenceType = "OFFICIAL",
            status = "APPROVED",
            sourceId = "src",
            lastVerifiedAt = "2026-12-05",
            dataVersion = 6,
            focusLabel = "Fast ADS",
        ),
    )

    private val patches = listOf(
        PatchChangeEntryEntity(
            id = "p1",
            weaponId = "axion",
            modeScope = "ALL",
            patchId = "season-1-reloaded",
            patchLabel = "Season 1 Reloaded",
            publishedAt = "2026-12-02",
            changeType = "BUFF",
            summary = "Range increased",
            sourceId = "src",
            status = "APPROVED",
            dataVersion = 6,
        ),
    )

    private val catalogState = CatalogStateEntity(
        version = 6,
        patchId = "season-1-reloaded",
        patchLabel = "Season 1 Reloaded",
        updatedAt = "2026-12-05",
    )

    @Test
    fun returnsTop3GlobalWeaponsSortedByRankWithoutAnyPersonalData() {
        val preview = buildDashboardGlobalMetaPreview(
            selectedMode = GameMode.BattleRoyale,
            catalogState = catalogState,
            weapons = weapons,
            rankings = rankings,
            builds = builds,
            patchChanges = patches,
            bootstrapState = CatalogBootstrapState.Ready(6, "season-1-reloaded", "Season 1 Reloaded", 4),
            syncSnapshot = CatalogSyncSnapshot(CatalogSyncStatus.SEEDED, 6, 100L, 100L, null),
        )

        assertEquals(DashboardMetaStatus.READY, preview.status)
        assertTrue(preview.isOfflineCache)
        assertEquals("Season 1 Reloaded", preview.patchLabel)
        assertEquals(3, preview.topWeapons.size)
        assertEquals(listOf(1, 2, 3), preview.topWeapons.map { it.rank })
        assertEquals(listOf("axion", "ppsh-41", "patriot-xmr"), preview.topWeapons.map { it.weaponId })
        assertEquals("BUFF", preview.topWeapons[0].patchChangeType)
        assertEquals("Long-Range King", preview.topWeapons[0].hintText)
        assertEquals("A-TIER", preview.topWeapons[2].hintText)
        assertNull(preview.topWeapons[2].patchChangeType)
    }

    @Test
    fun syncedSnapshotMarksOfflineCacheFalse() {
        val preview = buildDashboardGlobalMetaPreview(
            selectedMode = GameMode.BattleRoyale,
            catalogState = catalogState,
            weapons = weapons,
            rankings = rankings,
            builds = builds,
            patchChanges = patches,
            bootstrapState = CatalogBootstrapState.Ready(6, "season-1-reloaded", "Season 1 Reloaded", 4),
            syncSnapshot = CatalogSyncSnapshot(CatalogSyncStatus.UPDATED, 6, 100L, 100L, null),
        )

        assertEquals(DashboardMetaStatus.READY, preview.status)
        assertFalse(preview.isOfflineCache)
    }

    @Test
    fun emptyRankingsWithPopulatedWeaponsReturnsEmptyForModeWithoutFabricatingWeapons() {
        val preview = buildDashboardGlobalMetaPreview(
            selectedMode = GameMode.Dmz,
            catalogState = catalogState,
            weapons = weapons,
            rankings = emptyList(),
            builds = emptyList(),
            patchChanges = patches,
            bootstrapState = CatalogBootstrapState.Ready(6, "season-1-reloaded", "Season 1 Reloaded", 4),
            syncSnapshot = null,
        )

        assertEquals(DashboardMetaStatus.EMPTY_FOR_MODE, preview.status)
        assertTrue(preview.topWeapons.isEmpty())
    }

    @Test
    fun emptyCatalogDuringSeedingReturnsLoadingState() {
        val preview = buildDashboardGlobalMetaPreview(
            selectedMode = GameMode.BattleRoyale,
            catalogState = null,
            weapons = emptyList(),
            rankings = emptyList(),
            builds = emptyList(),
            patchChanges = emptyList(),
            bootstrapState = CatalogBootstrapState.Seeding,
            syncSnapshot = CatalogSyncSnapshot(CatalogSyncStatus.NOT_SEEDED, 0, 0L, 0L, null),
            fallbackPatchLabel = "Season 1 Reloaded",
        )

        assertEquals(DashboardMetaStatus.LOADING, preview.status)
        assertTrue(preview.topWeapons.isEmpty())
    }

    @Test
    fun failedBootstrapWithEmptyRoomReturnsErrorStateWithReason() {
        val preview = buildDashboardGlobalMetaPreview(
            selectedMode = GameMode.BattleRoyale,
            catalogState = null,
            weapons = emptyList(),
            rankings = emptyList(),
            builds = emptyList(),
            patchChanges = emptyList(),
            bootstrapState = CatalogBootstrapState.Failed("Disk I/O error", attemptCount = 3),
            syncSnapshot = CatalogSyncSnapshot(CatalogSyncStatus.NOT_SEEDED, 0, 0L, 0L, null),
        )

        assertEquals(DashboardMetaStatus.ERROR, preview.status)
        assertEquals("Disk I/O error", preview.errorMessage)
        assertTrue(preview.topWeapons.isEmpty())
    }
}
