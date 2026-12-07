package com.zonepulse.app.ui.state

import com.zonepulse.app.data.GameMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class OcrContextMatcherTest {
    @Test
    fun matchesUniqueMapsWithoutNeedingModeKeyword() {
        val verdansk = OcrContextMatcher.match("DROP ZONE\nVERDANSK\n148")
        assertEquals(GameMode.BattleRoyale, verdansk?.suggestedMode)
        assertEquals("verdansk-br", verdansk?.suggestedMap?.id)

        val rebirth = OcrContextMatcher.match("rebirth  island squads")
        assertEquals(GameMode.Resurgence, rebirth?.suggestedMode)
        assertEquals("rebirth-res", rebirth?.suggestedMap?.id)

        val x01 = OcrContextMatcher.match("SECTOR X01 ACCESS")
        assertEquals(GameMode.Dmz, x01?.suggestedMode)
        assertEquals("x01-dmz", x01?.suggestedMap?.id)
    }

    @Test
    fun disambiguatesSharedMapNameOnlyWithModeKeyword() {
        assertNull(OcrContextMatcher.match("HAJIN BAY SECTOR"))

        val hajinDmz = OcrContextMatcher.match("DMZ\nHAJIN")
        assertEquals(GameMode.Dmz, hajinDmz?.suggestedMode)
        assertEquals("hajin-dmz", hajinDmz?.suggestedMap?.id)

        val hajinBr = OcrContextMatcher.match("BATTLE ROYALE\nHAJIN")
        assertEquals(GameMode.BattleRoyale, hajinBr?.suggestedMode)
        assertEquals("hajin-br", hajinBr?.suggestedMap?.id)
    }

    @Test
    fun rejectsConflictingOrMultiMapMenusAndContradictions() {
        assertNull(OcrContextMatcher.match("BATTLE ROYALE\nRESURGENCE"))
        assertNull(OcrContextMatcher.match("VERDANSK\nREBIRTH ISLAND"))
        assertNull(OcrContextMatcher.match("DMZ\nVERDANSK"))
    }

    @Test
    fun matchesStandaloneModeAndRespectsWordBoundaries() {
        val modeOnly = OcrContextMatcher.match("RESURGENCE QUADS")
        assertEquals(GameMode.Resurgence, modeOnly?.suggestedMode)
        assertNull(modeOnly?.suggestedMap)

        assertNull(OcrContextMatcher.match("PROX01TY"))
        assertNull(OcrContextMatcher.match("UNKNOWN TEXT"))
    }
}
