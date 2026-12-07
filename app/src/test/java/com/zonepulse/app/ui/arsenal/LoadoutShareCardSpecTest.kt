package com.zonepulse.app.ui.arsenal

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LoadoutShareCardSpecTest {

    @Test
    fun formatTruncatedTextLimitsLongNames() {
        val spec = LoadoutShareCardSpec(
            weaponName = "RAM-7 SUPER LONG WEAPON VARIANT NAME",
            weaponClass = "Assault Rifle",
            modeLabel = "Battle Royale",
            buildLabel = "Meta Resurgence Control Build",
            tierLabel = "S-TIER",
            scoreText = "92",
            patchLabel = "Season 1 Reloaded",
            attachments = emptyList(),
        )

        val truncatedName = spec.truncatedWeaponName(maxLength = 15)
        assertEquals("RAM-7 SUPER LO…", truncatedName)

        val truncatedBuild = spec.truncatedBuildLabel(maxLength = 15)
        assertEquals("Meta Resurgenc…", truncatedBuild)
    }

    @Test
    fun fallbackOnEmptyAttachments() {
        val spec = LoadoutShareCardSpec(
            weaponName = "KASTOV 762",
            weaponClass = "Assault Rifle",
            modeLabel = "BR",
            buildLabel = "Default",
            tierLabel = "A-TIER",
            scoreText = "80",
            patchLabel = "S1",
            attachments = emptyList(),
        )

        val formatted = spec.formattedAttachments()
        assertEquals(1, formatted.size)
        assertEquals("GUNSMITH", formatted[0].first)
        assertEquals("Keine Aufsätze ausgerüstet", formatted[0].second)
    }

    @Test
    fun formatBuildLabelAndAttachmentsCleanly() {
        val attachments = listOf(
            "optic" to "JAK Glassless Optic",
            "muzzle" to "VT-7 Spiritfire Suppressor L",
        )
        val spec = LoadoutShareCardSpec(
            weaponName = "SAB-50",
            weaponClass = "Marksman Rifle",
            modeLabel = "RESURGENCE",
            buildLabel = "Quickscope Build",
            tierLabel = "S-TIER",
            scoreText = "89",
            patchLabel = "S1",
            attachments = attachments,
        )

        val formatted = spec.formattedAttachments()
        assertEquals(2, formatted.size)
        assertEquals("OPTIC", formatted[0].first)
        assertEquals("JAK Glassless Optic", formatted[0].second)
        assertEquals("MUZZLE", formatted[1].first)
    }
}
