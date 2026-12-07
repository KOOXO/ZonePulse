package com.zonepulse.app.scanner

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ScannerDemoScenarioTest {

    @Test
    fun demoStepsHaveValidSequenceAndFinalResultIsSimulation() {
        val steps = ScannerDemoScenario.STEPS
        assertEquals(3, steps.size)

        assertEquals(1, steps[0].stepIndex)
        assertEquals(2, steps[1].stepIndex)
        assertEquals(3, steps[2].stepIndex)
        assertTrue(steps[2].isComplete)

        val result = ScannerDemoScenario.getFinalResult()
        assertEquals("RAM-7", result.weaponName)
        assertEquals("SEKTOR D4", result.sectorName)
        assertEquals(92, result.metaScore)
        assertTrue(result.isSimulation)
    }

    @Test
    fun demoStepsContainSpeechAnnouncements() {
        val steps = ScannerDemoScenario.STEPS
        steps.forEach { step ->
            assertNotNull(step.speechAnnouncement)
            assertTrue(step.speechAnnouncement!!.isNotBlank())
        }
    }
}
