package com.zonepulse.app.scanner

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ScannerOcrNormalizerTest {

    @Test
    fun extractsCompactDashedAndSpacedCodesAndIgnoresTelemetry() {
        val raw = """
            120 FPS   144Hz   18 ms
            1920x1080  2026-12-05  14:32:05
            Bunker 04 Keypad
            Code: 2749-5810
            450 m   98%
        """.trimIndent()

        val result = ScannerOcrNormalizer.normalize(raw)

        assertEquals(ScannerReadQuality.GOOD, result.readQuality)
        assertEquals(listOf("27495810"), result.extractedCodes.map { it.normalizedDigits })
        assertFalse(result.extractedCodes.single().isUncertain)
        assertTrue(ScannerObjectCategory.BUNKER in result.inferredCategories)
        assertTrue(ScannerObjectCategory.KEYPAD in result.inferredCategories)
        assertTrue(ScannerObjectCategory.CODE_SEQUENCE in result.inferredCategories)
    }

    @Test
    fun extractsSpacedSixDigitCodeAndMarksLabeledThreeDigitPinAsUncertain() {
        val spaced = ScannerOcrNormalizer.normalize("Terminal\n12 34 56")
        assertEquals(ScannerReadQuality.GOOD, spaced.readQuality)
        assertEquals(listOf("123456"), spaced.extractedCodes.map { it.normalizedDigits })
        assertFalse(spaced.extractedCodes.single().isUncertain)

        val bunkerNumberAndCode = ScannerOcrNormalizer.normalize("Bunker 04 8762")
        assertEquals(listOf("8762"), bunkerNumberAndCode.extractedCodes.map { it.normalizedDigits })

        val shortPin = ScannerOcrNormalizer.normalize("PIN: 739")
        assertEquals(ScannerReadQuality.UNCERTAIN, shortPin.readQuality)
        assertEquals(listOf("739"), shortPin.extractedCodes.map { it.normalizedDigits })
        assertTrue(shortPin.extractedCodes.single().isUncertain)
    }

    @Test
    fun neverFabricatesDigitsWhenGlyphIsUncertainOrAmbiguous() {
        val maskedCode = ScannerOcrNormalizer.normalize("CODE: 12?4")
        assertEquals(ScannerReadQuality.UNCERTAIN, maskedCode.readQuality)
        assertTrue(maskedCode.extractedCodes.isEmpty())

        val adjacentMask = ScannerOcrNormalizer.normalize("Keypad 8192?")
        assertEquals(ScannerReadQuality.UNCERTAIN, adjacentMask.readQuality)
        assertEquals(listOf("8192"), adjacentMask.extractedCodes.map { it.normalizedDigits })
        assertTrue(adjacentMask.extractedCodes.single().isUncertain)
    }

    @Test
    fun rejectsBlurryNoisyEmptyAndSingleCharGarbageAsUnreadable() {
        val blank = ScannerOcrNormalizer.normalize("   \n  ")
        assertEquals(ScannerReadQuality.UNREADABLE, blank.readQuality)
        assertTrue(blank.extractedCodes.isEmpty())
        assertEquals(listOf(ScannerObjectCategory.UNKNOWN), blank.inferredCategories)

        val singleChar = ScannerOcrNormalizer.normalize("x")
        assertEquals(ScannerReadQuality.UNREADABLE, singleChar.readQuality)

        val symbolNoise = ScannerOcrNormalizer.normalize("### $$$ %%% @@@ ^^^ ~~~")
        assertEquals(ScannerReadQuality.UNREADABLE, symbolNoise.readQuality)
        assertTrue(symbolNoise.extractedCodes.isEmpty())
    }

    @Test
    fun flagsMultipleCodesInSameFrameAsUncertain() {
        val raw = """
            Note: 1234 or 5678
            Door Keypad
        """.trimIndent()

        val result = ScannerOcrNormalizer.normalize(raw)

        assertEquals(listOf("1234", "5678"), result.extractedCodes.map { it.normalizedDigits })
        assertTrue(result.extractedCodes.all { it.isUncertain })
        assertTrue(ScannerObjectCategory.WRITTEN_HINT in result.inferredCategories)
        assertTrue(ScannerObjectCategory.KEYPAD in result.inferredCategories)
    }

    @Test
    fun classifiesGermanAndEnglishWarzoneCategoriesCorrectly() {
        val keycard = ScannerOcrNormalizer.normalize("Rote Schlüsselkarte / Red Keycard erforderlich")
        assertTrue(ScannerObjectCategory.KEYCARD_DOOR in keycard.inferredCategories)

        val secret = ScannerOcrNormalizer.normalize("Geheimraum Vault Bioweapons")
        assertTrue(ScannerObjectCategory.SECRET_ROOM in secret.inferredCategories)

        val tactical = ScannerOcrNormalizer.normalize("Buy Station / Kaufstation Sector E4")
        assertTrue(ScannerObjectCategory.TACTICAL_OBJECT in tactical.inferredCategories)

        val unknown = ScannerOcrNormalizer.normalize("Random Wall Poster Alpha")
        assertEquals(listOf(ScannerObjectCategory.UNKNOWN), unknown.inferredCategories)
    }

    @Test
    fun wordBoundaryHelperAvoidsSubstringFalsePositives() {
        assertTrue(ScannerOcrNormalizer.containsWordOrPhrase("Bunker 04 West", "Bunker 04"))
        assertFalse(ScannerOcrNormalizer.containsWordOrPhrase("Bunker 041", "Bunker 04"))
        assertFalse(ScannerOcrNormalizer.containsWordOrPhrase("Subbunker", "Bunker"))
    }
}
