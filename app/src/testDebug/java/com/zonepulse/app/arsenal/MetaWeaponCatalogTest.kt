package com.zonepulse.app.arsenal

import com.zonepulse.app.data.GameMode
import com.zonepulse.app.ui.arsenal.MetaRoleFilter
import com.zonepulse.app.ui.arsenal.metaWeaponBoard
import com.zonepulse.app.ui.arsenal.isMetaSnapshotFresh
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MetaWeaponCatalogTest {
    @Test
    fun snapshotIsFreshForThreeCalendarDaysAndExpiresAfterThat() {
        val today = LocalDate.parse("2026-12-05")
        assertTrue(isMetaSnapshotFresh("2026-12-03", today))
        assertFalse(isMetaSnapshotFresh("2026-12-02", today))
        assertFalse(isMetaSnapshotFresh("2026-12-06", today))
        assertFalse(isMetaSnapshotFresh("unknown", today))
    }

    @Test
    fun battleRoyaleBoardKeepsFivePicksAndPlacesRemainingWeaponsBehindThem() {
        val board = metaWeaponBoard(GameMode.BattleRoyale, MetaRoleFilter.ALL)
        assertEquals(listOf("Axion", "PPSh-41", "Cronen Osprey", "WZ.55 Striga", "Krait P68"), board.topFive.map { it.name })
        assertTrue(board.remaining.isNotEmpty())
        assertTrue((board.topFive + board.remaining).map { it.id }.distinct().size == board.topFive.size + board.remaining.size)
    }

    @Test
    fun resurgenceUsesItsOwnModeSnapshot() {
        val board = metaWeaponBoard(GameMode.Resurgence, MetaRoleFilter.ALL)
        assertEquals(listOf("Axion", "PPSh-41", "CSG-35", "Cronen Osprey", "VEL 46"), board.topFive.map { it.name })
    }

    @Test
    fun dmzDoesNotReuseWarzoneBattleRoyaleWeapons() {
        val board = metaWeaponBoard(GameMode.Dmz, MetaRoleFilter.ALL)
        assertTrue(board.topFive.isEmpty())
        assertTrue(board.remaining.isEmpty())
        assertFalse(board.hasCurrentSnapshot)
    }

    @Test
    fun roleFilterIsAppliedBeforeTopFiveIsSplit() {
        val board = metaWeaponBoard(GameMode.Resurgence, MetaRoleFilter.CLOSE)
        assertTrue(board.topFive.all { MetaRoleFilter.CLOSE in it.roles })
        assertTrue(board.remaining.all { MetaRoleFilter.CLOSE in it.roles })
        assertEquals(5, board.topFive.size)
    }
}
