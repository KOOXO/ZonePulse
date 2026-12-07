package com.zonepulse.app.ui.arsenal

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class WeaponBlueprintSpecTest {

    @Test
    fun mapsStandardAndApexAttachmentsAccurately() {
        val attachments = listOf(
            "MUZZLE" to "VT-7 Spiritfire Suppressor L",
            "OPTIC" to "VLK Trimmer 4x Scope",
            "UNDERBARREL" to "Bruen Heavy Vertical Grip",
            "MAGAZINE" to "60 Round Drum",
            "BARREL" to "18\" LE Crosswind",
            "LASER" to "XRK Clutch-LS",
            "STOCK" to "PF1 Fixed Stock",
            "APEX" to "Axion Clearcut",
        )

        val mapped = WeaponBlueprintAttachments.fromAttachments(attachments)

        assertEquals(MuzzleAttachmentStyle.SUPPRESSOR, mapped.muzzleStyle)
        assertEquals(OpticAttachmentStyle.SCOPE, mapped.opticStyle)
        assertEquals(UnderbarrelAttachmentStyle.VERTICAL_GRIP, mapped.underbarrelStyle)
        assertEquals(MagazineAttachmentStyle.DRUM, mapped.magazineStyle)
        assertTrue(mapped.hasLongBarrel)
        assertTrue(mapped.hasLaser)
        assertTrue(mapped.hasCustomStock)
        assertTrue(mapped.hasApexConversion)
        assertEquals(8, mapped.activeModuleCount)
    }

    @Test
    fun handlesMixedCasingGermanKeywordsAndAlternativeStyles() {
        val attachments = listOf(
            "  muzzle " to "212 LC40 Compensator",
            "optic" to "SZ Prima-4 Red Dot",
            "Underbarrel" to "Kimura Angled Handstop",
            "MaGaZiNe" to "53 Round Extended Mag",
        )

        val mapped = WeaponBlueprintAttachments.fromAttachments(attachments)

        assertEquals(MuzzleAttachmentStyle.COMPENSATOR, mapped.muzzleStyle)
        assertEquals(OpticAttachmentStyle.RED_DOT, mapped.opticStyle)
        assertEquals(UnderbarrelAttachmentStyle.ANGLED_GRIP, mapped.underbarrelStyle)
        assertEquals(MagazineAttachmentStyle.EXTENDED, mapped.magazineStyle)
        assertFalse(mapped.hasLongBarrel)
        assertFalse(mapped.hasLaser)
        assertFalse(mapped.hasCustomStock)
        assertFalse(mapped.hasApexConversion)

        val germanSuppressor = WeaponBlueprintAttachments.fromAttachments(
            listOf("mündung" to "Taktischer Schalldämpfer"),
        )
        assertEquals(MuzzleAttachmentStyle.SUPPRESSOR, germanSuppressor.muzzleStyle)
    }

    @Test
    fun emptyOrBlankAttachmentsReturnDefaultSpec() {
        val empty = WeaponBlueprintAttachments.fromAttachments(emptyList())
        assertEquals(WeaponBlueprintAttachments(), empty)
        assertEquals(0, empty.activeModuleCount)

        val blankOnly = WeaponBlueprintAttachments.fromAttachments(
            listOf(
                "" to "VT-7 Suppressor",
                "OPTIC" to "   ",
                "STOCK" to "No Stock",
                "BARREL" to "Short Tac Barrel",
            ),
        )
        assertEquals(MuzzleAttachmentStyle.NONE, blankOnly.muzzleStyle)
        assertEquals(OpticAttachmentStyle.NONE, blankOnly.opticStyle)
        assertFalse(blankOnly.hasCustomStock)
        assertFalse(blankOnly.hasLongBarrel)
        assertEquals(0, blankOnly.activeModuleCount)
    }
}
