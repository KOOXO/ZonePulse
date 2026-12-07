package com.zonepulse.app.ui.arsenal

import com.zonepulse.app.arsenal.MetaScoreResult
import com.zonepulse.app.arsenal.TrustLevel
import com.zonepulse.app.data.OfficialCatalogSeeder
import com.zonepulse.app.data.SourceBackedCatalog
import com.zonepulse.app.data.prefs.BlueprintSource
import com.zonepulse.app.data.prefs.SavedWeaponBlueprint
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MetaSectionStateTest {

    private fun sampleCatalogData(): MetaCatalogUiData {
        val catalog = SourceBackedCatalog(
            maps = emptyList(),
            apexAttachments = OfficialCatalogSeeder.apexAttachments,
            sources = OfficialCatalogSeeder.sources,
        )
        return buildMetaCatalogUiData(
            catalog = catalog,
            weapons = OfficialCatalogSeeder.weapons,
            weaponAttachments = OfficialCatalogSeeder.weaponAttachments,
            builds = emptyList(),
            buildAttachments = emptyList(),
            measurements = emptyList(),
            patchChanges = OfficialCatalogSeeder.patchChanges,
            compatibility = OfficialCatalogSeeder.attachmentCompatibility,
        )
    }

    private fun sampleBuild(
        id: String,
        weaponId: String,
        roleFilter: MetaRoleFilter,
        evidenceType: String,
        slots: List<MetaBuildAttachmentItem> = emptyList(),
    ) = MetaBuildItem(
        id = id,
        weaponId = weaponId,
        weaponName = weaponId.uppercase(),
        weaponClass = "AR",
        modeId = "BATTLE_ROYALE",
        roleFilter = roleFilter,
        patchId = OfficialCatalogSeeder.CURRENT_PATCH_ID,
        label = id,
        evidenceType = evidenceType,
        status = "APPROVED",
        recommendationTier = if (evidenceType == "USER_CUSTOM") "USER_CUSTOM" else "RECOMMENDED",
        focusLabel = "",
        rationale = "",
        lastVerifiedAt = "2026-12-05",
        sourcePublisher = null,
        sourceUrl = null,
        attachments = slots,
        scoreResult = MetaScoreResult(score = null, trustLevel = TrustLevel.NONE),
    )

    @Test
    fun filterWeaponsSupportsSearchAndStableTrendFilter() {
        val weapons = sampleCatalogData().weapons
        val counts = computeWeaponTrendCounts(weapons)

        assertEquals(weapons.size, counts.all)
        assertTrue(counts.buffs > 0)
        assertTrue(counts.nerfs > 0)
        assertTrue(counts.stable > 0)
        assertTrue(counts.apex > 0)

        val stableWeapons = filterWeapons(
            weapons = weapons,
            role = MetaRoleFilter.ALL,
            trendFilter = WeaponTrendFilter.STABLE,
            searchQuery = "",
        )
        assertEquals(counts.stable, stableWeapons.size)
        assertTrue(stableWeapons.all { it.latestPatchChange == null })

        val searchAxion = filterWeapons(
            weapons = weapons,
            role = MetaRoleFilter.ALL,
            trendFilter = WeaponTrendFilter.BUFFS,
            searchQuery = "axion",
        )
        assertEquals(listOf("axion"), searchAxion.map { it.id })

        val apexSearch = filterWeapons(
            weapons = weapons,
            role = MetaRoleFilter.ALL,
            trendFilter = WeaponTrendFilter.APEX,
            searchQuery = "barrage",
        )
        assertEquals(1, apexSearch.size)
        assertTrue(apexSearch.first().compatibleApex.any { it.id == "jak-barrage" })
    }

    @Test
    fun partitionBuildsSeparatesCustomAndOfficialBuildsByRole() {
        val builds = listOf(
            sampleBuild("custom-1", "axion", MetaRoleFilter.LONG_RANGE, "USER_CUSTOM"),
            sampleBuild("official-1", "patriot-xmr", MetaRoleFilter.LONG_RANGE, "OFFICIAL"),
            sampleBuild("editorial-1", "ppsh-41", MetaRoleFilter.CLOSE, "EDITORIAL"),
        )

        val allLongRange = partitionBuilds(
            builds = builds,
            role = MetaRoleFilter.LONG_RANGE,
            sourceFilter = LoadoutSourceFilter.ALL,
        )
        assertEquals(2, allLongRange.roleFilteredCount)
        assertEquals(listOf("custom-1"), allLongRange.customBuilds.map { it.id })
        assertEquals(listOf("official-1"), allLongRange.officialBuilds.map { it.id })
        assertEquals(2, allLongRange.filteredBuilds.size)

        val customOnlyAllRoles = partitionBuilds(
            builds = builds,
            role = MetaRoleFilter.ALL,
            sourceFilter = LoadoutSourceFilter.CUSTOM,
        )
        assertEquals(listOf("custom-1"), customOnlyAllRoles.filteredBuilds.map { it.id })

        val officialOnlyAllRoles = partitionBuilds(
            builds = builds,
            role = MetaRoleFilter.ALL,
            sourceFilter = LoadoutSourceFilter.OFFICIAL,
        )
        assertEquals(listOf("official-1", "editorial-1"), officialOnlyAllRoles.filteredBuilds.map { it.id })
    }

    @Test
    fun overviewMetricsAndFeedbackRankingUseSingleSourceOfTruth() {
        val baseCatalog = sampleCatalogData()
        val refBuild = sampleBuild(
            id = "patriot-meta",
            weaponId = "patriot-xmr",
            roleFilter = MetaRoleFilter.LONG_RANGE,
            evidenceType = "OFFICIAL",
            slots = listOf(
                MetaBuildAttachmentItem("MUZZLE", "muzzle-1", "Bruen R12 Gen. 4", "", false, emptySet()),
                MetaBuildAttachmentItem("OPTIC", "optic-1", "VLK Trimmer", "", false, emptySet()),
            ),
        )
        val catalog = baseCatalog.copy(builds = listOf(refBuild))
        val blueprints = listOf(
            SavedWeaponBlueprint(
                id = "bp-1",
                blueprintName = "Patriot Gold",
                baseWeaponId = "patriot-xmr",
                baseWeaponName = "Patriot XMR",
                weaponClass = "AR",
                source = BlueprintSource.SHOP,
                attachments = mapOf(
                    "MUZZLE" to "Bruen R12 Gen. 4",
                    "OPTIC" to "VLK Trimmer",
                ),
                savedAtEpochMs = 1000L,
            ),
        )
        val comments = mapOf(
            "axion" to listOf(
                CommunityComment("c1", "Ghost", "Beam laser", listOf("LOW RECOIL"), 3, false, 100L),
            ),
        )
        val pulseVotes = mapOf("patriot-xmr" to 1)

        val metrics = computeMetaOverviewMetrics(
            catalogData = catalog,
            savedBlueprints = blueprints,
            favoriteBuildIds = setOf("patriot-meta", "other-mode-build"),
            watchedWeaponIds = setOf("axion", "patriot-xmr"),
            weaponPulseVotes = pulseVotes,
            weaponComments = comments,
        )

        assertEquals(1, metrics.buildCount)
        assertEquals(1, metrics.favoriteBuildCountForMode)
        assertEquals(1, metrics.vaultCount)
        assertEquals(1, metrics.metaReadyVaultCount)
        assertEquals(2, metrics.watchedWeaponCount)
        assertEquals(1, metrics.totalCommentCount)
        assertTrue(metrics.totalPulseVotes >= 1)

        val rankedFeedback = rankWeaponsWithCommunityFeedback(
            weapons = catalog.weapons,
            weaponComments = comments,
            weaponPulseVotes = pulseVotes,
        )
        assertEquals("axion", rankedFeedback.first().id)
    }
}
