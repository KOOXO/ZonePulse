package com.zonepulse.app.arsenal

import com.zonepulse.app.data.prefs.BlueprintSource
import com.zonepulse.app.data.prefs.SavedWeaponBlueprint
import com.zonepulse.app.scanner.BlueprintOcrParser
import com.zonepulse.app.scanner.CatalogAttachmentHint
import com.zonepulse.app.scanner.CatalogWeaponHint
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BlueprintMetaEvaluatorTest {

    private val patriotReference = BlueprintMetaReference(
        buildId = "patriot-assault-br",
        buildLabel = "Patriot XMR Assault",
        weaponId = "patriot-xmr",
        slots = mapOf(
            "MUZZLE" to "Bruen R12 Gen. 4",
            "BARREL" to "SO 898F 19",
            "OPTIC" to "VLK Trimmer",
            "MAGAZINE" to "50 Round Drum Mag",
            "REAR_GRIP" to "Schlager Attack-7 Grip",
        ),
    )

    @Test
    fun exactMetaMatchNormalizedReturnsMetaReadyAndZeroSwaps() {
        val blueprint = SavedWeaponBlueprint(
            id = "bp-1",
            blueprintName = "Shadow Ops",
            baseWeaponId = "patriot-xmr",
            baseWeaponName = "Patriot XMR",
            weaponClass = "AR",
            source = BlueprintSource.SHOP,
            attachments = mapOf(
                "Mündung" to "bruen r12 gen 4",
                "barrel" to "SO-898F 19",
                "visier" to "vlk trimmer",
                "magazine" to "50 Round Drum Mag",
                "rear_grip" to "Schlager Attack 7 Grip",
            ),
            savedAtEpochMs = 1000L,
        )

        val result = BlueprintMetaEvaluator.evaluate(blueprint, patriotReference)

        assertEquals(BlueprintMetaVerdict.META_READY, result.verdict)
        assertEquals(5, result.matchedSlotCount)
        assertEquals(5, result.totalEvaluatedSlots)
        assertEquals(100, result.matchPercent)
        assertEquals(5, result.matchingSlots.size)
        assertTrue(result.swapRecommendations.isEmpty())
    }

    @Test
    fun partialMatchProducesSolidBaseAndActionableSwapRecommendations() {
        val blueprint = SavedWeaponBlueprint(
            id = "bp-2",
            blueprintName = "Street Sweep",
            baseWeaponId = "patriot-xmr",
            baseWeaponName = "Patriot XMR",
            weaponClass = "AR",
            source = BlueprintSource.BATTLE_PASS,
            attachments = mapOf(
                "MUZZLE" to "1/2x28 Dual Port",
                "BARREL" to "SO 898F 19",
                "OPTIC" to "VLK Trimmer",
                "MAGAZINE" to "50 Round Drum Mag",
            ),
            savedAtEpochMs = 2000L,
        )

        val result = BlueprintMetaEvaluator.evaluate(blueprint, patriotReference)

        assertEquals(BlueprintMetaVerdict.SOLID_BASE, result.verdict)
        assertEquals(3, result.matchedSlotCount)
        assertEquals(5, result.totalEvaluatedSlots)
        assertEquals(60, result.matchPercent)
        assertEquals(2, result.swapRecommendations.size)

        val muzzleSwap = result.swapRecommendations.first { it.slotId == "MUZZLE" }
        assertEquals("1/2x28 Dual Port", muzzleSwap.currentAttachment)
        assertEquals("Bruen R12 Gen. 4", muzzleSwap.recommendedAttachment)

        val gripSwap = result.swapRecommendations.first { it.slotId == "REAR_GRIP" }
        assertNull(gripSwap.currentAttachment)
        assertEquals("Schlager Attack-7 Grip", gripSwap.recommendedAttachment)
    }

    @Test
    fun lowMatchProducesCosmeticOnlyVerdict() {
        val blueprint = SavedWeaponBlueprint(
            id = "bp-3",
            blueprintName = "Neon Tracer",
            baseWeaponId = "patriot-xmr",
            baseWeaponName = "Patriot XMR",
            weaponClass = "AR",
            source = BlueprintSource.EVENT,
            attachments = mapOf(
                "OPTIC" to "VLK Trimmer",
                "MUZZLE" to "Sonic Flash Hider",
            ),
            savedAtEpochMs = 3000L,
        )

        val result = BlueprintMetaEvaluator.evaluate(blueprint, patriotReference)

        assertEquals(BlueprintMetaVerdict.COSMETIC_ONLY, result.verdict)
        assertEquals(1, result.matchedSlotCount)
        assertEquals(5, result.totalEvaluatedSlots)
        assertEquals(20, result.matchPercent)
        assertEquals(4, result.swapRecommendations.size)
    }

    @Test
    fun missingOrMismatchedMetaReferenceStrictlyReturnsNoMetaReference() {
        val blueprint = SavedWeaponBlueprint(
            id = "bp-4",
            blueprintName = "Experimental",
            baseWeaponId = "unknown-rifle",
            baseWeaponName = "Unknown Rifle",
            weaponClass = "AR",
            source = BlueprintSource.CUSTOM,
            attachments = mapOf("MUZZLE" to "Bruen R12 Gen. 4"),
            savedAtEpochMs = 4000L,
        )

        val nullRefResult = BlueprintMetaEvaluator.evaluate(blueprint, null)
        assertEquals(BlueprintMetaVerdict.NO_META_REFERENCE, nullRefResult.verdict)
        assertEquals(0, nullRefResult.matchedSlotCount)
        assertEquals(0, nullRefResult.totalEvaluatedSlots)
        assertEquals(0, nullRefResult.matchPercent)
        assertTrue(nullRefResult.swapRecommendations.isEmpty())

        val mismatchedRefResult = BlueprintMetaEvaluator.evaluate(blueprint, patriotReference)
        assertEquals(BlueprintMetaVerdict.NO_META_REFERENCE, mismatchedRefResult.verdict)
        assertEquals(0, mismatchedRefResult.totalEvaluatedSlots)
    }

    @Test
    fun ocrParserExtractsWeaponBlueprintNameAndAttachments() {
        val rawOcr = """
            Patriot XMR
            Shadow Ops
            Bruen R12 Gen. 4
            SO 898F 19
            50 Round Drum Mag
            JAK Glassless Optic
        """.trimIndent()

        val parsed = BlueprintOcrParser.parse(
            rawText = rawOcr,
            weapons = listOf(
                CatalogWeaponHint("patriot-xmr", "Patriot XMR", "AR"),
                CatalogWeaponHint("m4", "M4", "AR"),
            ),
            catalogAttachments = listOf(
                CatalogAttachmentHint("bruen-r12-gen4", "Bruen R12 Gen. 4", "MUZZLE"),
                CatalogAttachmentHint("so-898f-19", "SO 898F 19", "BARREL"),
                CatalogAttachmentHint("mag-50-drum", "50 Round Drum Mag", "MAGAZINE"),
            ),
        )

        assertEquals("patriot-xmr", parsed.matchedWeapon?.id)
        assertEquals("Shadow Ops", parsed.blueprintName)
        assertEquals("Bruen R12 Gen. 4", parsed.detectedAttachments["MUZZLE"])
        assertEquals("SO 898F 19", parsed.detectedAttachments["BARREL"])
        assertEquals("50 Round Drum Mag", parsed.detectedAttachments["MAGAZINE"])
        assertEquals("JAK Glassless Optic", parsed.detectedAttachments["OPTIC"])
    }
}
