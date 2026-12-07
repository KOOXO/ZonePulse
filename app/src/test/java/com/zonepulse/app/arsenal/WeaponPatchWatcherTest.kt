package com.zonepulse.app.arsenal

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class WeaponPatchWatcherTest {

    @Test
    fun detectsNerfForWatchedWeaponAndIgnoresUnwatchedWeapons() {
        val statuses = listOf(
            WatchedWeaponStatus(
                weaponId = "cronen-osprey",
                weaponName = "Cronen Osprey",
                weaponClass = "AR",
                latestChangeType = "NERF",
                patchId = "season-1-reloaded",
                patchLabel = "Season 1 Reloaded",
                summary = "Max Damage 31 -> 30 · Recoil +8%",
                metaScore = 79,
                tierLabel = "A",
            ),
            WatchedWeaponStatus(
                weaponId = "iso-nightshade",
                weaponName = "ISO Nightshade",
                weaponClass = "SMG",
                latestChangeType = "NERF",
                patchId = "season-1-reloaded",
                patchLabel = "Season 1 Reloaded",
                summary = "Range reduced",
                metaScore = 76,
                tierLabel = "B",
            ),
            WatchedWeaponStatus(
                weaponId = "kastov-762",
                weaponName = "Kastov 762",
                weaponClass = "AR",
                latestChangeType = null,
                metaScore = 82,
                previousMetaScore = 88,
                tierLabel = "A",
                previousTierLabel = "S",
            ),
        )

        val alerts = WeaponPatchWatcher.evaluateWatchedWeapons(
            watchedWeaponIds = setOf("cronen-osprey", "kastov-762"),
            allWeaponStatuses = statuses,
        )

        assertEquals(2, alerts.size)
        assertTrue(alerts.all { it.alertType == WeaponPatchAlertType.NERF })
        assertTrue(alerts.any { it.weaponId == "cronen-osprey" })
        assertTrue(alerts.any { it.weaponId == "kastov-762" })
        assertTrue(alerts.none { it.weaponId == "iso-nightshade" })
    }

    @Test
    fun detectsBuffForWatchedWeaponWithoutReplacementRecommendation() {
        val statuses = listOf(
            WatchedWeaponStatus(
                weaponId = "axion",
                weaponName = "Axion",
                weaponClass = "AR",
                latestChangeType = "BUFF",
                patchId = "season-1-reloaded",
                patchLabel = "Season 1 Reloaded",
                summary = "Mid-Damage Range increased and recoil reduced",
                metaScore = 94,
                tierLabel = "S",
            ),
            WatchedWeaponStatus(
                weaponId = "m4",
                weaponName = "M4",
                weaponClass = "AR",
                latestChangeType = null,
                metaScore = 83,
                previousMetaScore = 78,
                tierLabel = "A",
            ),
        )

        val alerts = WeaponPatchWatcher.evaluateWatchedWeapons(
            watchedWeaponIds = setOf("axion", "m4"),
            allWeaponStatuses = statuses,
        )

        assertEquals(2, alerts.size)
        assertTrue(alerts.all { it.alertType == WeaponPatchAlertType.BUFF })
        alerts.forEach { alert ->
            assertNull(alert.replacement)
        }
        assertEquals("axion", alerts.first().weaponId)
        assertEquals(94, alerts.first().currentScore)
    }

    @Test
    fun recommendsHighestScoringNonNerfedReplacementInSameWeaponCategory() {
        val nerfedAr = WatchedWeaponStatus(
            weaponId = "cronen-osprey",
            weaponName = "Cronen Osprey",
            weaponClass = "AR",
            latestChangeType = "NERF",
            patchId = "season-1-reloaded",
            patchLabel = "Season 1 Reloaded",
            summary = "Damage reduced",
            metaScore = 78,
            tierLabel = "A",
            rank = 4,
        )
        val higherScoringSmg = WatchedWeaponStatus(
            weaponId = "ppsh-41",
            weaponName = "PPSh-41",
            weaponClass = "SMG",
            latestChangeType = "BUFF",
            metaScore = 98,
            tierLabel = "S",
            rank = 1,
        )
        val nerfedHigherAr = WatchedWeaponStatus(
            weaponId = "hyeon-burst",
            weaponName = "Hyeon Burst",
            weaponClass = "AR",
            latestChangeType = "NERF",
            metaScore = 95,
            tierLabel = "A",
            rank = 2,
        )
        val bestArReplacement = WatchedWeaponStatus(
            weaponId = "axion",
            weaponName = "Axion",
            weaponClass = "AR",
            latestChangeType = "BUFF",
            metaScore = 93,
            tierLabel = "S",
            rank = 1,
        )
        val weakerAr = WatchedWeaponStatus(
            weaponId = "patriot-xmr",
            weaponName = "Patriot XMR",
            weaponClass = "AR",
            latestChangeType = "BUFF",
            metaScore = 86,
            tierLabel = "A",
            rank = 3,
        )

        val alerts = WeaponPatchWatcher.evaluateWatchedWeapons(
            watchedWeaponIds = setOf("cronen-osprey"),
            allWeaponStatuses = listOf(
                nerfedAr,
                higherScoringSmg,
                nerfedHigherAr,
                bestArReplacement,
                weakerAr,
            ),
        )

        assertEquals(1, alerts.size)
        val replacement = alerts.first().replacement
        assertNotNull(replacement)
        assertEquals("axion", replacement?.weaponId)
        assertEquals("AR", replacement?.weaponClass)
        assertEquals(93, replacement?.metaScore)
    }
}
