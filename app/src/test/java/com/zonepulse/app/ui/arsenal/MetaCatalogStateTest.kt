package com.zonepulse.app.ui.arsenal

import com.zonepulse.app.arsenal.TrustLevel
import com.zonepulse.app.arsenal.MetaScoreResult
import com.zonepulse.app.data.CatalogStateEntity
import com.zonepulse.app.data.ContentSourceEntity
import com.zonepulse.app.data.MetaRankingEntity
import com.zonepulse.app.data.MetaScoreMeasurementEntity
import com.zonepulse.app.data.OfficialCatalogSeeder
import com.zonepulse.app.data.PatchChangeEntryEntity
import com.zonepulse.app.data.SourceBackedCatalog
import com.zonepulse.app.data.WeaponAttachmentCompatibilityEntity
import com.zonepulse.app.data.WeaponAttachmentEntity
import com.zonepulse.app.data.WeaponBuildAttachmentEntity
import com.zonepulse.app.data.WeaponBuildEntity
import com.zonepulse.app.data.WeaponEntity
import com.zonepulse.app.data.sync.CatalogBootstrapState
import com.zonepulse.app.data.sync.CatalogSyncSnapshot
import com.zonepulse.app.data.sync.CatalogSyncStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MetaCatalogStateTest {
    @Test
    fun preferredMetaBuildSelectsCompletePresetForCurrentModeBeforeLocalSetups() {
        val builds = listOf(
            selectionBuild("local-test", "BATTLE_ROYALE", "RECOMMENDED", "USER_CUSTOM", 1),
            selectionBuild("partial", "BATTLE_ROYALE", "RECOMMENDED", "OFFICIAL", 4),
            selectionBuild("official-br", "BATTLE_ROYALE", "RECOMMENDED", "OFFICIAL", 5),
            selectionBuild("official-res", "RESURGENCE", "RECOMMENDED", "OFFICIAL", 5),
        )

        assertEquals(2, preferredMetaBuildIndex(builds, "BATTLE_ROYALE"))
        assertEquals(3, preferredMetaBuildIndex(builds, "RESURGENCE"))
    }

    private fun selectionBuild(
        id: String,
        modeId: String,
        tier: String,
        evidenceType: String,
        slotCount: Int,
    ) = MetaBuildItem(
        id = id,
        weaponId = "axion",
        weaponName = "Axion",
        weaponClass = "AR",
        modeId = modeId,
        roleFilter = MetaRoleFilter.LONG_RANGE,
        patchId = "season-1-reloaded",
        label = id,
        evidenceType = evidenceType,
        status = "APPROVED",
        recommendationTier = tier,
        focusLabel = "",
        rationale = "",
        lastVerifiedAt = null,
        sourcePublisher = null,
        sourceUrl = null,
        attachments = List(slotCount) { index ->
            MetaBuildAttachmentItem(
                slotId = "SLOT_$index",
                attachmentId = "attachment-$index",
                attachmentName = "Attachment $index",
                effect = "",
                isApex = false,
                blockedSlotIds = emptySet(),
            )
        },
        scoreResult = MetaScoreResult(score = null),
    )

    @Test
    fun unmeasuredBuildKeepsScoreNullWhileMeasuredBuildCalculatesScore() {
        val catalog = SourceBackedCatalog(
            maps = emptyList(),
            apexAttachments = OfficialCatalogSeeder.apexAttachments,
            sources = OfficialCatalogSeeder.sources,
        )
        val builds = listOf(
            WeaponBuildEntity(
                id = "build-unmeasured",
                weaponId = "axion",
                modeId = "BATTLE_ROYALE",
                roleId = "LONG_RANGE",
                patchId = OfficialCatalogSeeder.CURRENT_PATCH_ID,
                label = "Control Setup",
                evidenceType = "EDITORIAL",
                status = "APPROVED",
                sourceId = "cod-season-1-reloaded",
                lastVerifiedAt = "2026-12-05",
                dataVersion = 2,
                recommendationTier = "RECOMMENDED",
                focusLabel = "Low recoil",
                rationale = "Verified recoil control.",
            ),
            WeaponBuildEntity(
                id = "build-measured",
                weaponId = "jak-12",
                modeId = "BATTLE_ROYALE",
                roleId = "CLOSE",
                patchId = OfficialCatalogSeeder.CURRENT_PATCH_ID,
                label = "Barrage Test",
                evidenceType = "USER_CUSTOM",
                status = "APPROVED",
                sourceId = "cod-season-1-reloaded",
                lastVerifiedAt = "2026-12-05",
                dataVersion = 2,
                recommendationTier = "USER_CUSTOM",
                focusLabel = "",
                rationale = "",
            ),
        )
        val buildAttachments = listOf(
            WeaponBuildAttachmentEntity("build-measured", "APEX", "jak-barrage", 0),
        )
        val measurements = listOf(
            MetaScoreMeasurementEntity(
                buildId = "build-measured",
                scenarioId = "3-plates-15m",
                damagePressure = 80.0,
                control = 70.0,
                handling = 90.0,
                magazineUptime = 60.0,
                roleFit = 80.0,
                confidence = "A",
                sampleCount = 5,
                sourceId = "own-test-v1",
                measuredAt = "2026-12-05",
            ),
        )

        val result = buildMetaCatalogUiData(
            catalog = catalog,
            weapons = OfficialCatalogSeeder.weapons,
            weaponAttachments = OfficialCatalogSeeder.weaponAttachments,
            builds = builds,
            buildAttachments = buildAttachments,
            measurements = measurements,
            patchChanges = OfficialCatalogSeeder.patchChanges,
            compatibility = OfficialCatalogSeeder.attachmentCompatibility,
        )

        assertEquals(14, result.verifiedWeaponCount)
        assertEquals(14, result.weapons.size)
        assertEquals(13, result.patchChanges.size)
        assertEquals(5, result.apexItems.size)
        assertEquals(10, GunsmithSlot.entries.size)

        val unmeasured = result.builds.single { it.id == "build-unmeasured" }
        assertNull(unmeasured.scoreResult.score)
        assertNull(unmeasured.measurement)
        assertFalse(unmeasured.isUserCustom)
        assertEquals(TrustLevel.NONE, unmeasured.scoreResult.trustLevel)
        assertEquals("RECOMMENDED", unmeasured.recommendationTier)

        val measured = result.builds.single { it.id == "build-measured" }
        assertEquals(77, measured.scoreResult.score)
        assertEquals(TrustLevel.A, measured.scoreResult.trustLevel)
        assertTrue(measured.isUserCustom)
        assertTrue(measured.hasApexAttachment)
        assertNotNull(measured.measurement)
        assertEquals(5, measured.measurement?.sampleCount)
        assertEquals(setOf("LASER"), measured.attachments.single().blockedSlotIds)

        val csg35 = result.weapons.single { it.id == "csg-35" }
        assertEquals(MetaRoleFilter.CLOSE, csg35.defaultRole)
        assertEquals(listOf("csg-crossfire"), csg35.compatibleApex.map { it.id })
        assertEquals("csg-35-s1r", csg35.latestPatchChange?.id)
    }

    @Test
    fun rankingsResolvePrimaryBuildsCompatibleAttachmentsAndCatalogState() {
        val catalog = SourceBackedCatalog(
            maps = emptyList(),
            apexAttachments = emptyList(),
            sources = listOf(
                ContentSourceEntity("s1r", "https://www.callofduty.com/patchnotes", "Call of Duty", "2026-12-05"),
            ),
        )
        val weapons = listOf(
            WeaponEntity("patriot-xmr", "Patriot XMR", "AR", null, "s1r", 4),
            WeaponEntity("axion", "Axion", "AR", null, "s1r", 4),
        )
        val attachments = listOf(
            WeaponAttachmentEntity("patriot-optic", "VLK Trimmer", "OPTIC", "Precision sight", "LIVE", "s1r", 4, ""),
            WeaponAttachmentEntity("patriot-muzzle", "Bruen R12 Gen. 4", "MUZZLE", "Recoil control", "LIVE", "s1r", 4, ""),
        )
        val compat = listOf(
            WeaponAttachmentCompatibilityEntity("patriot-xmr", "patriot-optic", "s1r"),
            WeaponAttachmentCompatibilityEntity("patriot-xmr", "patriot-muzzle", "s1r"),
        )
        val builds = listOf(
            WeaponBuildEntity(
                id = "patriot-default",
                weaponId = "patriot-xmr",
                modeId = "BATTLE_ROYALE",
                roleId = "LONG_RANGE",
                patchId = "season-1-reloaded",
                label = "Assault Default",
                evidenceType = "OFFICIAL",
                status = "APPROVED",
                sourceId = "s1r",
                lastVerifiedAt = "2026-12-05",
                dataVersion = 4,
                recommendationTier = "RECOMMENDED",
                focusLabel = "Official Assault Default",
                rationale = "Season 1 Reloaded default loadout.",
            ),
        )
        val buildAttachments = listOf(
            WeaponBuildAttachmentEntity("patriot-default", "OPTIC", "patriot-optic", 0),
            WeaponBuildAttachmentEntity("patriot-default", "MUZZLE", "patriot-muzzle", 1),
        )
        val rankings = listOf(
            MetaRankingEntity(
                modeId = "BATTLE_ROYALE",
                roleId = "LONG_RANGE",
                rank = 2,
                weaponId = "patriot-xmr",
                primaryBuildId = "patriot-default",
                patchId = "season-1-reloaded",
                badgeLabel = "Assault Default",
                tierLabel = "TOP AR",
                sourceId = "s1r",
                updatedAt = "2026-12-05",
                status = "APPROVED",
                dataVersion = 4,
            ),
            MetaRankingEntity(
                modeId = "BATTLE_ROYALE",
                roleId = "LONG_RANGE",
                rank = 1,
                weaponId = "axion",
                primaryBuildId = null,
                patchId = "season-1-reloaded",
                badgeLabel = "Patch Buff",
                tierLabel = "S-TIER",
                sourceId = "s1r",
                updatedAt = "2026-12-05",
                status = "APPROVED",
                dataVersion = 4,
            ),
        )
        val catalogState = CatalogStateEntity(
            version = 4,
            patchId = "season-1-reloaded",
            patchLabel = "Season 1 Reloaded",
            updatedAt = "2026-12-05",
        )
        val syncSnapshot = CatalogSyncSnapshot(
            status = CatalogSyncStatus.UPDATED,
            catalogVersion = 4,
            lastAttemptEpochMs = 1000L,
            lastSuccessEpochMs = 1000L,
            errorCode = null,
        )

        val result = buildMetaCatalogUiData(
            catalog = catalog,
            weapons = weapons,
            weaponAttachments = attachments,
            builds = builds,
            buildAttachments = buildAttachments,
            measurements = emptyList(),
            patchChanges = emptyList(),
            compatibility = compat,
            rankings = rankings,
            catalogState = catalogState,
            syncSnapshot = syncSnapshot,
        )

        assertEquals(4, result.catalogVersion)
        assertEquals("season-1-reloaded", result.activePatchId)
        assertEquals("Season 1 Reloaded", result.activePatchLabel)
        assertEquals(CatalogSyncStatus.UPDATED, result.syncSnapshot?.status)
        assertEquals(listOf("axion", "patriot-xmr"), result.rankedWeapons.map { it.weapon.id })

        val patriotRank = result.rankedWeapons[1]
        assertEquals("patriot-default", patriotRank.primaryBuild?.id)
        assertEquals(2, patriotRank.primaryBuild?.attachments?.size)
        assertEquals(2, patriotRank.weapon.compatibleAttachments.size)
        assertEquals("TOP AR", patriotRank.tierLabel)
    }

    @Test
    fun roleDefaultsAndStorageIdsMapExpectedCategories() {
        assertEquals(MetaRoleFilter.CLOSE, defaultRoleForWeaponClass("SMG"))
        assertEquals(MetaRoleFilter.CLOSE, defaultRoleForWeaponClass("Shotgun"))
        assertEquals(MetaRoleFilter.SNIPER_SUPPORT, defaultRoleForWeaponClass("Sniper"))
        assertEquals(MetaRoleFilter.LONG_RANGE, defaultRoleForWeaponClass("AR"))
        assertEquals("CLOSE", roleStorageId(MetaRoleFilter.CLOSE))
        assertEquals("SNIPER_SUPPORT", roleStorageId(MetaRoleFilter.SNIPER_SUPPORT))
        assertEquals("LONG_RANGE", roleStorageId(MetaRoleFilter.ALL))
    }

    @Test
    fun patchChangesResolveWeaponMetadataAndKeepGlobalNotes() {
        val catalog = SourceBackedCatalog(
            maps = emptyList(),
            apexAttachments = emptyList(),
            sources = listOf(
                ContentSourceEntity("s1r", "https://example.test/s1r", "Call of Duty", "2026-12-05"),
            ),
        )
        val weapons = listOf(WeaponEntity("axion", "Axion", "AR", null, "s1r", 2))
        val patches = listOf(
            PatchChangeEntryEntity("p-axion", "axion", "ALL", "s1r", "Season 1 Reloaded", "2026-12-02", "BUFF", "Range up", "s1r", "APPROVED", 2),
            PatchChangeEntryEntity("p-global", null, "ALL", "s1r", "Season 1 Reloaded", "2026-12-02", "ADJUSTMENT", "Sway down", "s1r", "APPROVED", 2),
        )

        val result = buildMetaCatalogUiData(
            catalog = catalog,
            weapons = weapons,
            weaponAttachments = emptyList<WeaponAttachmentEntity>(),
            builds = emptyList(),
            buildAttachments = emptyList(),
            measurements = emptyList(),
            patchChanges = patches,
            compatibility = emptyList<WeaponAttachmentCompatibilityEntity>(),
        )

        assertEquals("Axion", result.patchChanges[0].weaponName)
        assertEquals("AR", result.patchChanges[0].weaponClass)
        assertNull(result.patchChanges[1].weaponName)
    }

    @Test
    fun emptyRoomPreservesFailedBootstrapStateAndPopulatedRoomResolvesReady() {
        val emptyCatalog = SourceBackedCatalog(emptyList(), emptyList(), emptyList())
        val failedUi = buildMetaCatalogUiData(
            catalog = emptyCatalog,
            weapons = emptyList(),
            weaponAttachments = emptyList(),
            builds = emptyList(),
            buildAttachments = emptyList(),
            measurements = emptyList(),
            patchChanges = emptyList(),
            bootstrapState = CatalogBootstrapState.Failed("Seed failed", attemptCount = 3),
        )
        assertEquals(false, failedUi.isFromRoom)
        assertEquals(
            CatalogBootstrapState.Failed("Seed failed", attemptCount = 3),
            failedUi.bootstrapState,
        )

        val readyUi = buildMetaCatalogUiData(
            catalog = emptyCatalog,
            weapons = listOf(WeaponEntity("axion", "Axion", "AR", null, null, 6)),
            weaponAttachments = emptyList(),
            builds = emptyList(),
            buildAttachments = emptyList(),
            measurements = emptyList(),
            patchChanges = emptyList(),
            bootstrapState = CatalogBootstrapState.Seeding,
        )
        assertEquals(true, readyUi.isFromRoom)
        assertEquals(true, readyUi.bootstrapState is CatalogBootstrapState.Ready)
    }
}
