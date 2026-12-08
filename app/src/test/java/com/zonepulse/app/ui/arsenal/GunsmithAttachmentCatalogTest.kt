package com.zonepulse.app.ui.arsenal

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class GunsmithAttachmentCatalogTest {

    private fun testWeapon(
        id: String = "axion",
        name: String = "Axion",
        weaponClass: String = "AR",
        compatibleAttachments: List<MetaAttachmentOption> = emptyList(),
    ): MetaWeaponItem = MetaWeaponItem(
        id = id,
        name = name,
        weaponClass = weaponClass,
        defaultRole = MetaRoleFilter.LONG_RANGE,
        latestPatchChange = null,
        allPatchChanges = emptyList(),
        compatibleApex = emptyList(),
        compatibleAttachments = compatibleAttachments,
        buildCountForMode = 0,
        sourcePublisher = "Call of Duty",
        sourceUrl = "",
    )

    @Test
    fun allWeaponClassesContainExclusivelyMw4CatalogAttachments() {
        val classes = listOf("AR", "SMG", "LMG", "Sniper", "DMR", "Shotgun", "Pistol")
        val forbiddenLegacyFragments = listOf(
            "Sonic Suppressor",
            "VT-7 Spiritfire",
            "Nilsound",
            "JAK BFB",
            "JAK Glassless",
            "Bruen Heavy",
            "DR-6 Handstop",
            "Corio Eagleseye",
            "XRK Edge",
            "Edge BW-4",
            "Zehmn35",
            "Casus Brake",
            "Shadowstrike",
            "Slate Reflector",
            "Cronen Mini",
            "Sakin ZX",
            "FTAC Ripper",
            "Kimura",
            "Phantom-5",
            "MCW Cyclone",
            "Hightower",
        )
        classes.forEach { weaponClass ->
            val weapon = testWeapon(id = weaponClass.lowercase(), name = weaponClass, weaponClass = weaponClass)
            val slots = GunsmithAttachmentCatalog.slotsForWeapon(weapon)
            assertTrue("Expected non-empty MW4 slots for $weaponClass", slots.isNotEmpty())
            assertTrue(GunsmithSlot.OPTIC in slots)
            assertTrue(GunsmithSlot.LASER in slots)
            slots.forEach { slot ->
                val options = GunsmithAttachmentCatalog.optionsForWeaponSlot(weapon, slot)
                assertTrue("Expected options for $weaponClass/$slot", options.isNotEmpty())
                options.forEach { option ->
                    assertTrue(option.name.isNotBlank())
                    forbiddenLegacyFragments.forEach { forbidden ->
                        assertFalse(
                            "Unexpected legacy MW2/MW3 attachment '${option.name}' in $weaponClass/$slot",
                            option.name.contains(forbidden, ignoreCase = true),
                        )
                    }
                }
            }
        }
    }

    @Test
    fun catalogAttachmentsAppearFirstAndAreNotDuplicated() {
        val weapon = testWeapon(
            id = "patriot-xmr",
            name = "Patriot XMR",
            weaponClass = "AR",
            compatibleAttachments = listOf(
                MetaAttachmentOption(
                    id = "so-898f-19-official",
                    name = "SO 898F 19",
                    slotId = "BARREL",
                    effect = "Official Patriot XMR barrel.",
                    availabilityStatus = "LIVE",
                    blockedSlotIds = emptySet(),
                ),
                MetaAttachmentOption(
                    id = "bruen-r12-gen4",
                    name = "Bruen R12 Gen. 4",
                    slotId = "MUZZLE",
                    effect = "Official Patriot XMR muzzle device.",
                    availabilityStatus = "LIVE",
                    blockedSlotIds = emptySet(),
                ),
                MetaAttachmentOption(
                    id = "patriot-xmr-volt",
                    name = "Patriot XMR Volt",
                    slotId = "APEX",
                    effect = "Apex conversion",
                    availabilityStatus = "LIVE",
                    blockedSlotIds = emptySet(),
                ),
            ),
        )

        val barrelOptions = GunsmithAttachmentCatalog.optionsForWeaponSlot(weapon, GunsmithSlot.BARREL)
        assertEquals("SO 898F 19", barrelOptions.first().name)
        assertEquals("so-898f-19-official", barrelOptions.first().existingAttachmentId)
        assertEquals(1, barrelOptions.count { it.name.equals("SO 898F 19", ignoreCase = true) })
        assertTrue(barrelOptions.any { it.name == "EXP Raid Tac 18.5\"" })

        val muzzleOptions = GunsmithAttachmentCatalog.optionsForWeaponSlot(weapon, GunsmithSlot.MUZZLE)
        assertEquals("Bruen R12 Gen. 4", muzzleOptions.first().name)
        assertEquals(1, muzzleOptions.size)
    }

    @Test
    fun extraPresetAttachmentsAreMergedAfterCatalogAndDeduplicated() {
        val weapon = testWeapon(
            id = "ppsh-41",
            name = "PPSh-41",
            weaponClass = "SMG",
            compatibleAttachments = listOf(
                MetaAttachmentOption(
                    id = "dual-port-1-2x28",
                    name = "1/2x28 Dual Port",
                    slotId = "MUZZLE",
                    effect = "Official PPSh-41 muzzle",
                    availabilityStatus = "LIVE",
                    blockedSlotIds = emptySet(),
                ),
            ),
        )
        val presets = listOf(
            MetaBuildAttachmentItem(
                slotId = "MAGAZINE",
                attachmentId = "mag-53-ppsh",
                attachmentName = "53 Round Mag",
                effect = "Preset 53-round mag",
                isApex = false,
                blockedSlotIds = emptySet(),
            ),
            MetaBuildAttachmentItem(
                slotId = "MUZZLE",
                attachmentId = "dual-port-1-2x28",
                attachmentName = "1/2x28 Dual Port",
                effect = "Duplicate of catalog",
                isApex = false,
                blockedSlotIds = emptySet(),
            ),
        )

        val magOptions = GunsmithAttachmentCatalog.optionsForWeaponSlot(
            weapon = weapon,
            slot = GunsmithSlot.MAGAZINE,
            extraPresetAttachments = presets,
        )
        assertEquals("53 Round Mag", magOptions.first().name)
        assertEquals("mag-53-ppsh", magOptions.first().existingAttachmentId)
        assertTrue(magOptions.any { it.name == "50 Round Drum Mag" })

        val muzzleOptions = GunsmithAttachmentCatalog.optionsForWeaponSlot(
            weapon = weapon,
            slot = GunsmithSlot.MUZZLE,
            extraPresetAttachments = presets,
        )
        assertEquals("1/2x28 Dual Port", muzzleOptions.first().name)
        assertEquals(
            1,
            muzzleOptions.count { it.name.equals("1/2x28 Dual Port", ignoreCase = true) },
        )
    }

    @Test
    fun gunsmithAnchorsStayInBoundsAndMirrorMuzzleLeftStockRight() {
        val hotspotSlots = listOf("MUZZLE", "BARREL", "OPTIC", "UNDERBARREL", "MAGAZINE", "STOCK", "REAR_GRIP")
        val classes = listOf("AR", "SMG", "LMG", "Sniper", "Marksman", "Shotgun", "Pistol")
        classes.forEach { weaponClass ->
            hotspotSlots.forEach { slot ->
                val anchor = gunsmithAnchorNormalized(
                    weaponClass = weaponClass,
                    slotId = slot,
                    hasLongBarrel = true,
                    mirrored = true,
                )
                assertTrue("x out of bounds for $weaponClass/$slot: ${anchor.x}", anchor.x in 0f..1f)
                assertTrue("y out of bounds for $weaponClass/$slot: ${anchor.y}", anchor.y in 0f..1f)
            }
            val muzzle = gunsmithAnchorNormalized(weaponClass, "MUZZLE", mirrored = true)
            val stock = gunsmithAnchorNormalized(weaponClass, "STOCK", mirrored = true)
            assertTrue("Expected muzzle left of stock for $weaponClass", muzzle.x < stock.x)
        }
    }

    @Test
    fun normalizeWeaponClassHandlesAliases() {
        assertEquals(WeaponGunsmithClass.AR, GunsmithAttachmentCatalog.normalizeWeaponClass("Assault Rifle"))
        assertEquals(WeaponGunsmithClass.SMG, GunsmithAttachmentCatalog.normalizeWeaponClass("MP"))
        assertEquals(WeaponGunsmithClass.LMG, GunsmithAttachmentCatalog.normalizeWeaponClass("LMG"))
        assertEquals(WeaponGunsmithClass.SNIPER, GunsmithAttachmentCatalog.normalizeWeaponClass("Sniper"))
        assertEquals(WeaponGunsmithClass.DMR, GunsmithAttachmentCatalog.normalizeWeaponClass("Marksman Rifle"))
        assertEquals(WeaponGunsmithClass.SHOTGUN, GunsmithAttachmentCatalog.normalizeWeaponClass("Shotgun"))
        assertEquals(WeaponGunsmithClass.PISTOL, GunsmithAttachmentCatalog.normalizeWeaponClass("Pistol"))
    }
}
