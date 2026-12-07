package com.zonepulse.app.ui.state

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class OcrReadoutLatchTest {
    @Test
    fun freezeKeepsTheCapturedCandidateWhenLiveTextChanges() {
        val captured = OcrCandidateState(
            literalText = "Bunker 07",
            updatedAtLabel = "21:14:03",
            hasCompletedSample = true,
        )
        val latch = OcrReadoutLatch().toggle(captured)
        val live = OcrCandidateState(
            literalText = "New screen text",
            updatedAtLabel = "21:14:04",
            hasCompletedSample = true,
        )

        assertTrue(latch.isFrozen)
        assertEquals(captured, latch.displayed(live))
    }

    @Test
    fun toggleOnFrozenReadoutReturnsToLiveCandidate() {
        val captured = OcrCandidateState(literalText = "Bunker 07", hasCompletedSample = true)
        val live = OcrCandidateState(literalText = "Current text", hasCompletedSample = true)

        val resumed = OcrReadoutLatch().toggle(captured).toggle(live)

        assertFalse(resumed.isFrozen)
        assertEquals(live, resumed.displayed(live))
    }

    @Test
    fun emptyOrFailedCandidatesCannotBeFrozen() {
        val empty = OcrCandidateState(hasCompletedSample = true)
        val failed = OcrCandidateState(hadError = true, hasCompletedSample = true)

        assertFalse(OcrReadoutLatch().toggle(empty).isFrozen)
        assertFalse(OcrReadoutLatch().toggle(failed).isFrozen)
    }
}
