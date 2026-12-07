package com.zonepulse.app.ui.state

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class OcrTextStabilizerTest {
    @Test
    fun confirmsTextOnlyAfterTwoEquivalentFrames() {
        val stabilizer = OcrTextStabilizer()

        val first = stabilizer.accept("Bunker 07\nCode 1234", "12:00:00")
        assertTrue(first.isStabilizing)
        assertEquals(null, first.literalText)

        val confirmed = stabilizer.accept("Bunker 07  Code 1234", "12:00:01")
        assertFalse(confirmed.isStabilizing)
        assertEquals("Bunker 07  Code 1234", confirmed.literalText)
    }

    @Test
    fun differentTextRestartsConfirmationAndBlankTextClearsIt() {
        val stabilizer = OcrTextStabilizer()

        stabilizer.accept("Candidate A", "12:00:00")
        val changed = stabilizer.accept("Candidate B", "12:00:01")
        assertTrue(changed.isStabilizing)
        assertEquals(null, changed.literalText)

        val blank = stabilizer.accept("  ", "12:00:02")
        assertFalse(blank.isStabilizing)
        assertEquals(null, blank.literalText)
    }

    @Test
    fun failedReadResetsPendingCandidate() {
        val stabilizer = OcrTextStabilizer()

        stabilizer.accept("Candidate A", "12:00:00")
        val failed = stabilizer.failed("12:00:01")
        assertTrue(failed.hadError)
        assertFalse(failed.isStabilizing)
        assertEquals(null, failed.literalText)
    }
}
