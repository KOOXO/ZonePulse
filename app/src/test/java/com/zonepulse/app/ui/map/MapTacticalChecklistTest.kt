package com.zonepulse.app.ui.map

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MapTacticalChecklistTest {

    @Test
    fun stepToggleAndProgressCalculation() {
        val bunkerChecklist = MapTacticalChecklistBuilder.buildChecklistForPoi(
            poiId = "poi-1",
            poiName = "Bunker 08",
            categoryName = "BUNKER",
            sector = "D4",
        )

        assertEquals(MapTacticalChecklistBuilder.CATEGORY_BUNKER, bunkerChecklist.category)
        assertEquals(3, bunkerChecklist.totalCount)
        assertEquals(0, bunkerChecklist.completedCount)
        assertEquals(0f, bunkerChecklist.progressPercent, 0.001f)
        assertFalse(bunkerChecklist.isFullyCompleted)
        assertEquals("1", bunkerChecklist.nextOpenStep?.id)

        // Keycard & standard fallback categories are generated cleanly
        val keycardChecklist = MapTacticalChecklistBuilder.buildChecklistForPoi(
            poiId = "poi-k1",
            poiName = "Restricted Access",
            categoryName = "KEYCARD_DOOR",
            sector = "C2",
        )
        assertEquals(MapTacticalChecklistBuilder.CATEGORY_KEYCARD, keycardChecklist.category)
        assertEquals(3, keycardChecklist.totalCount)

        val fallbackChecklist = MapTacticalChecklistBuilder.buildChecklistForPoi(
            poiId = "poi-f1",
            poiName = "Harbor",
            categoryName = "LANDMARK",
            sector = "A1",
        )
        assertEquals(MapTacticalChecklistBuilder.CATEGORY_ROTATION, fallbackChecklist.category)
        assertEquals(3, fallbackChecklist.totalCount)

        // Toggle step 1 on and back off
        val toggled1 = bunkerChecklist.toggleStep("1")
        assertEquals(1, toggled1.completedCount)
        assertEquals(1f / 3f, toggled1.progressPercent, 0.01f)
        assertEquals("2", toggled1.nextOpenStep?.id)

        val untoggled1 = toggled1.toggleStep("1")
        assertEquals(0, untoggled1.completedCount)
        assertEquals("1", untoggled1.nextOpenStep?.id)

        // Complete all steps
        val toggledAll = toggled1.toggleStep("2").toggleStep("3")
        assertEquals(3, toggledAll.completedCount)
        assertEquals(1f, toggledAll.progressPercent, 0.001f)
        assertTrue(toggledAll.isFullyCompleted)
        assertNull(toggledAll.nextOpenStep)
    }

    @Test
    fun resetRestoresAllStepsToOpen() {
        val checklist = MapTacticalChecklistBuilder.buildChecklistForMapOrSector(
            mapId = "verdansk-br",
            mapName = "Verdansk",
            modeId = "Battle Royale",
            sector = "F2",
            poisInScope = emptyList(),
        )

        assertEquals(MapTacticalChecklistBuilder.CATEGORY_ROTATION, checklist.category)
        val completed = checklist.toggleStep("1").toggleStep("2")
        assertEquals(2, completed.completedCount)
        assertEquals(2f / 3f, completed.progressPercent, 0.01f)
        assertEquals("3", completed.nextOpenStep?.id)

        val reset = completed.reset()
        assertEquals(0, reset.completedCount)
        assertEquals(0f, reset.progressPercent, 0.001f)
        assertFalse(reset.isFullyCompleted)
        assertEquals("1", reset.nextOpenStep?.id)
        assertTrue(reset.steps.all { !it.isDone })
    }

    @Test
    fun nextOpenStepAndSpeechAnnouncement() {
        val checklist = MapTacticalChecklistBuilder.buildChecklistForPoi(
            poiId = "poi-3",
            poiName = "Easter Egg Vault",
            categoryName = "EASTER EGG",
            sector = "B1",
            languageCode = "de",
        )

        assertEquals(MapTacticalChecklistBuilder.CATEGORY_EASTER_EGG, checklist.category)

        val speech1 = checklist.getSpeechAnnouncement("de")
        assertTrue(speech1.contains("Nächster Schritt:"))
        assertTrue(speech1.contains("Terminal aktivieren"))

        val afterStep1 = checklist.toggleStep("1")
        assertEquals("2", afterStep1.nextOpenStep?.id)
        val speech2 = afterStep1.getSpeechAnnouncement("de")
        assertTrue(speech2.contains("Funk-Frequenz synchronisieren"))

        val afterStep2 = afterStep1.toggleStep("2")
        assertEquals("3", afterStep2.nextOpenStep?.id)
        val speech3 = afterStep2.getSpeechAnnouncement("de")
        assertTrue(speech3.contains("Geheime Belohnung bergen"))

        val completedAll = afterStep2.toggleStep("3")
        val speechDone = completedAll.getSpeechAnnouncement("de")
        assertTrue(speechDone.contains("vollständig abgeschlossen"))

        val briefing = checklist.getBriefingAnnouncement("de")
        assertTrue(briefing.contains("Kurz-Briefing"))
        assertTrue(briefing.contains("Easter Egg Vault"))

        val enChecklist = MapTacticalChecklistBuilder.buildChecklistForPoi(
            poiId = "poi-3",
            poiName = "Easter Egg Vault",
            categoryName = "EASTER EGG",
            sector = "B1",
            languageCode = "en",
        )
        assertTrue(enChecklist.getSpeechAnnouncement("en").startsWith("Next step:"))
    }
}

