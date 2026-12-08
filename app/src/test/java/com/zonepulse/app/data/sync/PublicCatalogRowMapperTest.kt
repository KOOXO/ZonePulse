package com.zonepulse.app.data.sync

import com.zonepulse.app.data.GameMapEntity
import com.zonepulse.app.data.WeaponBuildEntity
import com.zonepulse.app.data.WeaponEntity
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Test

class PublicCatalogRowMapperTest {
    private val mapper = PublicCatalogRowMapper()

    @Test
    fun mapPoiRowMapsBunkerCodeAndNormalizedCoordinates() {
        val map = GameMapEntity(
            id = "hajin-br",
            name = "Hajin",
            modeId = "BATTLE_ROYALE",
            description = "",
            sourceId = "official-game-data",
            dataVersion = 6,
        )
        val row = jsonObject(
            """{
                "id":"hajin-bunker-live-1",
                "map_id":"hajin-br",
                "name":"Hajin North Bunker",
                "normalized_x":0.42,
                "normalized_y":0.67,
                "bunker_code":"7391",
                "tactical_hint":"Check the rear entrance."
            }""",
        )

        val mapped = mapper.mapPoi(row, mapOf(map.id to map), "season-1-reloaded")

        assertEquals("BUNKER", mapped.poi.category)
        assertEquals("BATTLE_ROYALE", mapped.poi.modeId)
        assertEquals(0.42, mapped.poi.normalizedX!!, 0.0)
        assertEquals(0.67, mapped.poi.normalizedY!!, 0.0)
        assertNotNull(mapped.bunkerIntel)
        assertEquals("7391", mapped.bunkerIntel?.accessCode)
        assertEquals("Check the rear entrance.", mapped.bunkerIntel?.instructions)
        assertEquals("OFFICIAL", mapped.bunkerIntel?.dataOrigin)
    }

    @Test
    fun metaLoadoutRowOverridesExistingSeedBuildCodeAndMetrics() {
        val existing = WeaponBuildEntity(
            id = "axion-br-long-range-official",
            weaponId = "axion",
            modeId = "BATTLE_ROYALE",
            roleId = "LONG_RANGE",
            patchId = "season-1-reloaded",
            label = "Official long-range",
            evidenceType = "OFFICIAL",
            status = "APPROVED",
            sourceId = "official-game-data",
            lastVerifiedAt = null,
            dataVersion = 6,
            buildCode = null,
            ttkMs = 595,
        )
        val row = jsonObject(
            """{
                "id":"axion-br-long-range-official",
                "build_code":"AXION-LIVE-CODE",
                "ttk_ms":590,
                "pick_rate_percent":21.6,
                "ease_score":9.5
            }""",
        )

        val mapped = mapper.mapMetaLoadout(row).merge(
            existing = existing,
            knownWeapon = null,
            dataVersion = 6,
        )

        assertEquals("AXION-LIVE-CODE", mapped.buildCode)
        assertEquals(590, mapped.ttkMs)
        assertEquals(21.6, mapped.pickRatePercent!!, 0.0)
        assertEquals(9.5, mapped.easeScore!!, 0.0)
        assertEquals("OFFICIAL", mapped.evidenceType)
    }

    @Test
    fun metaLoadoutRowCanCreateNewLoadoutWithAttachments() {
        val weapon = WeaponEntity(
            id = "axion",
            name = "Axion",
            weaponClass = "ASSAULT_RIFLE",
            imageAssetRef = null,
            sourceId = null,
            dataVersion = 6,
        )
        val row = jsonObject(
            """{
                "id":"cloud-axion-build",
                "weapon_id":"axion",
                "mode_id":"BR",
                "label":"Cloud build",
                "attachments":[
                    {"slot_id":"OPTIC","attachment_id":"locus-px3-canted","slot_order":0}
                ]
            }""",
        )

        val mapped = mapper.mapMetaLoadout(row)
        val build = mapped.merge(existing = null, knownWeapon = weapon, dataVersion = 6)

        assertEquals("BATTLE_ROYALE", build.modeId)
        assertEquals("Cloud build", build.label)
        assertEquals(1, mapped.attachments?.size)
        assertEquals("OPTIC", mapped.attachments?.first()?.slotId)
        assertNull(build.buildCode)
    }

    @Test
    fun metaLoadoutRowMapsSlotKeyedAttachmentObjects() {
        val row = jsonObject(
            """{
                "id":"cloud-axion-build",
                "weapon_id":"axion",
                "mode_id":"DMZ",
                "label":"Cloud build",
                "attachments":{
                    "optic":"locus-px3-canted",
                    "MÜNDUNG":{"attachment_id":"fss-is300","slot_order":1},
                    "LAUF":"axion-sa-dmn-l-30"
                }
            }""",
        )

        val attachments = mapper.mapMetaLoadout(row).attachments

        assertEquals(3, attachments?.size)
        assertEquals("OPTIC", attachments?.get(0)?.slotId)
        assertEquals("locus-px3-canted", attachments?.get(0)?.attachmentId)
        assertEquals("MUZZLE", attachments?.get(1)?.slotId)
        assertEquals("fss-is300", attachments?.get(1)?.attachmentId)
        assertEquals("BARREL", attachments?.get(2)?.slotId)
        assertEquals("axion-sa-dmn-l-30", attachments?.get(2)?.attachmentId)
    }

    @Test
    fun metaLoadoutCanResolveBattleRoyaleFromStableIdWhenModeColumnIsAbsent() {
        val row = jsonObject(
            """{"id":"axion-br-long-range","weapon_id":"axion","label":"Axion Long Range"}""",
        )

        assertEquals("BATTLE_ROYALE", mapper.mapMetaLoadout(row).modeId)
    }

    @Test
    fun metaLoadoutMapsLiveTableFieldNames() {
        val row = jsonObject(
            """{
                "id":"axion-br-long-range",
                "weapon_id":"axion",
                "title":"Axion Long Range",
                "mode":"BR",
                "role":"LONG_RANGE",
                "attachments":{"OPTIC":"locus-px3-canted"},
                "build_code":"AXION-123",
                "is_official":true
            }""",
        )

        val loadout = mapper.mapMetaLoadout(row)
        val build = loadout.merge(
            existing = null,
            knownWeapon = WeaponEntity(
                id = "axion",
                name = "Axion",
                weaponClass = "ASSAULT_RIFLE",
                imageAssetRef = null,
                sourceId = null,
                dataVersion = 6,
            ),
            dataVersion = 6,
        )

        assertEquals("Axion Long Range", build.label)
        assertEquals("BATTLE_ROYALE", build.modeId)
        assertEquals("LONG_RANGE", build.roleId)
        assertEquals("OFFICIAL", build.evidenceType)
        assertEquals("AXION-123", build.buildCode)
    }

    @Test
    fun metaLoadoutRowRejectsResurgenceMode() {
        val row = jsonObject(
            """{"id":"old-build","mode_id":"RESURGENCE","weapon_id":"axion","label":"Old"}""",
        )
        assertThrows(IllegalStateException::class.java) {
            mapper.mapMetaLoadout(row)
        }
    }

    private fun jsonObject(value: String): JsonObject =
        Json.parseToJsonElement(value) as JsonObject
}
