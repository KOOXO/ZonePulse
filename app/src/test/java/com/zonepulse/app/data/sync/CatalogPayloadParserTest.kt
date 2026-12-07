package com.zonepulse.app.data.sync

import com.zonepulse.app.data.MetaRankingEntity
import com.zonepulse.app.data.MetaScoreMeasurementEntity
import com.zonepulse.app.data.WeaponAttachmentCompatibilityEntity
import com.zonepulse.app.data.WeaponAttachmentEntity
import com.zonepulse.app.data.WeaponBuildAttachmentEntity
import com.zonepulse.app.data.WeaponBuildEntity
import com.zonepulse.app.data.WeaponEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import java.nio.file.Files
import java.nio.file.Path

class CatalogPayloadParserTest {

    private val parser = CatalogPayloadParser()

    private fun readSeedBytes(): ByteArray {
        val candidates = listOf(
            Path.of("src/main/assets/catalog-seed.json"),
            Path.of("app/src/main/assets/catalog-seed.json"),
        )
        val found = candidates.firstOrNull { Files.exists(it) }
            ?: error("Could not locate catalog-seed.json from ${Path.of("").toAbsolutePath()}")
        return Files.readAllBytes(found)
    }

    @Test
    fun bundledSeedJsonParsesAndValidatesCleanlyWithDmzIsolation() {
        val payload = parser.parseAndValidateCatalog(readSeedBytes())

        assertEquals(4, payload.catalogVersion)
        assertEquals("season-1-reloaded", payload.patchId)
        assertEquals(5, payload.sources.size)
        assertEquals(6, payload.maps.size)
        assertEquals(9, payload.apexAttachments.size)
        assertEquals(14, payload.weapons.size)
        assertEquals(32, payload.weaponAttachments.size)
        assertEquals(13, payload.builds.size)
        assertEquals(22, payload.rankings.size)
        assertEquals(0, payload.measurements.size)
        assertEquals(13, payload.patchChanges.size)

        assertTrue(payload.builds.none { it.build.modeId == "DMZ" })
        assertTrue(payload.rankings.none { it.modeId == "DMZ" })
        assertEquals(12, payload.rankings.count { it.modeId == "BATTLE_ROYALE" })
        assertEquals(10, payload.rankings.count { it.modeId == "RESURGENCE" })
    }

    @Test
    fun validatePayloadRejectsUserCustomRemoteBuilds() {
        val base = parser.parseAndValidateCatalog(readSeedBytes())
        val illegalBuild = base.builds.first().let { bundle ->
            bundle.copy(build = bundle.build.copy(evidenceType = "USER_CUSTOM"))
        }
        val modified = base.copy(builds = listOf(illegalBuild) + base.builds.drop(1))

        assertThrows(IllegalArgumentException::class.java) {
            parser.validatePayload(modified)
        }
    }

    @Test
    fun validatePayloadRejectsUnknownSourceNoneConfidenceAndBlockedSlotCollisions() {
        val base = parser.parseAndValidateCatalog(readSeedBytes())

        // 1. Unknown sourceId
        val badWeaponPayload = base.copy(
            weapons = listOf(WeaponEntity("test-gun", "Test Gun", "AR", null, "unknown-source", 4)) + base.weapons,
        )
        assertThrows(IllegalArgumentException::class.java) {
            parser.validatePayload(badWeaponPayload)
        }

        // 2. NONE confidence in remote measurement
        val buildId = base.builds.first().build.id
        val badMeasurementPayload = base.copy(
            measurements = listOf(
                MetaScoreMeasurementEntity(
                    buildId = buildId,
                    scenarioId = "3-plates-warzone",
                    damagePressure = 80.0,
                    control = 80.0,
                    handling = 80.0,
                    magazineUptime = 80.0,
                    roleFit = 80.0,
                    confidence = "NONE",
                    sampleCount = 3,
                    sourceId = "cod-season-1-reloaded",
                    measuredAt = "2026-12-05",
                ),
            ),
        )
        assertThrows(IllegalArgumentException::class.java) {
            parser.validatePayload(badMeasurementPayload)
        }

        // 3. Blocked slot collision: jak-barrage (blocks LASER) + LASER attachment
        val laserAtt = WeaponAttachmentEntity(
            id = "test-laser",
            name = "Test Laser",
            slotId = "LASER",
            effect = "ADS",
            availabilityStatus = "LIVE",
            sourceId = "cod-season-1-reloaded",
            dataVersion = 4,
            blockedSlots = "",
        )
        val collidingBuild = CatalogBuildBundle(
            build = WeaponBuildEntity(
                id = "jak-collision",
                weaponId = "jak-12",
                modeId = "BATTLE_ROYALE",
                roleId = "CLOSE",
                patchId = "season-1-reloaded",
                label = "Illegal Laser",
                evidenceType = "EDITORIAL",
                status = "APPROVED",
                sourceId = "cod-season-1-reloaded",
                lastVerifiedAt = "2026-12-05",
                dataVersion = 4,
            ),
            attachments = listOf(
                WeaponBuildAttachmentEntity("jak-collision", "APEX", "jak-barrage", 0),
                WeaponBuildAttachmentEntity("jak-collision", "LASER", "test-laser", 1),
            ),
        )
        val collisionPayload = base.copy(
            weaponAttachments = base.weaponAttachments + laserAtt,
            compatibility = base.compatibility + WeaponAttachmentCompatibilityEntity("jak-12", "test-laser", "cod-season-1-reloaded"),
            builds = base.builds + collidingBuild,
        )
        assertThrows(IllegalArgumentException::class.java) {
            parser.validatePayload(collisionPayload)
        }
    }

    @Test
    fun validatePayloadRejectsRankingLinkingMismatchedModeBuild() {
        val base = parser.parseAndValidateCatalog(readSeedBytes())
        val brBuild = base.builds.first { it.build.modeId == "BATTLE_ROYALE" }.build
        val mismatchedRanking = MetaRankingEntity(
            modeId = "RESURGENCE",
            roleId = brBuild.roleId,
            rank = 99,
            weaponId = brBuild.weaponId,
            primaryBuildId = brBuild.id,
            patchId = "season-1-reloaded",
            badgeLabel = "Mismatch",
            tierLabel = "S",
            sourceId = "cod-season-1-reloaded",
            updatedAt = "2026-12-05",
            status = "APPROVED",
            dataVersion = 4,
        )
        val badRankingPayload = base.copy(rankings = base.rankings + mismatchedRanking)
        assertThrows(IllegalArgumentException::class.java) {
            parser.validatePayload(badRankingPayload)
        }
    }
}
