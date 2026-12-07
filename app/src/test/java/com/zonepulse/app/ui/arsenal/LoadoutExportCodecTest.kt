package com.zonepulse.app.ui.arsenal

import com.zonepulse.app.arsenal.MetaScoreResult
import com.zonepulse.app.arsenal.TrustLevel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LoadoutExportCodecTest {

    @Test
    fun exportAndParseRoundTripPreservesAllFields() {
        val originalBuild = MetaBuildItem(
            id = "test-build-1",
            weaponId = "stg-44",
            weaponName = "STG 44",
            weaponClass = "AR",
            modeId = "BATTLE_ROYALE",
            roleFilter = MetaRoleFilter.LONG_RANGE,
            patchId = "s1-reloaded",
            label = "Mein Test-Build",
            evidenceType = "USER_CUSTOM",
            status = "APPROVED",
            recommendationTier = "USER_CUSTOM",
            focusLabel = "Fernkampf",
            rationale = "Geringer Rückstoß",
            lastVerifiedAt = "2026-12-05",
            sourcePublisher = "User",
            sourceUrl = null,
            attachments = listOf(
                MetaBuildAttachmentItem(
                    slotId = "OPTIC",
                    attachmentId = "jak-glassless",
                    attachmentName = "JAK Glassless Optic",
                    effect = "Klares Visier",
                    isApex = false,
                    blockedSlotIds = emptySet(),
                ),
                MetaBuildAttachmentItem(
                    slotId = "MUZZLE",
                    attachmentId = "qm-suppressor",
                    attachmentName = "Quartermaster Suppressor",
                    effect = "Schalldämpfung",
                    isApex = false,
                    blockedSlotIds = emptySet(),
                ),
            ),
            scoreResult = MetaScoreResult(
                score = 88,
                trustLevel = TrustLevel.B,
                scenario = null,
            ),
            measurement = MetaBuildMeasurementItem(
                scenarioId = "ARMOR_300",
                damagePressure = 85.0,
                control = 90.0,
                handling = 80.0,
                magazineUptime = 88.0,
                roleFit = 92.0,
                confidence = TrustLevel.B,
                sampleCount = 5,
                measuredAt = "2026-12-05T12:00:00Z",
            ),
        )

        val json = LoadoutExportCodec.exportBuildToJson(originalBuild)
        assertTrue(json.contains("stg-44"))
        assertTrue(json.contains("Mein Test-Build"))
        assertTrue(json.contains("JAK Glassless Optic"))

        val parsed = LoadoutExportCodec.parseLoadoutJson(json)
        assertNotNull(parsed)
        assertEquals("stg-44", parsed!!.weaponId)
        assertEquals("STG 44", parsed.weaponName)
        assertEquals("Mein Test-Build", parsed.label)
        assertEquals(2, parsed.slots.size)
        assertEquals("OPTIC", parsed.slots[0].slotId)
        assertEquals("JAK Glassless Optic", parsed.slots[0].attachmentName)

        val shareText = LoadoutExportCodec.buildShareText(originalBuild)
        assertTrue(shareText.contains("[ZonePulse Loadout] STG 44 — Mein Test-Build"))
        assertTrue(shareText.contains("JAK Glassless Optic"))
    }

    @Test
    fun parseLoadoutJsonHandlesMalformedOrEmptyTextGracefully() {
        assertNull(LoadoutExportCodec.parseLoadoutJson(""))
        assertNull(LoadoutExportCodec.parseLoadoutJson("Ungültiger Text ohne JSON"))
        assertNull(LoadoutExportCodec.parseLoadoutJson("{ \"invalidJson\": "))
    }
}
