package com.zonepulse.app.ui.map

import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.click
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.geometry.Offset
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import com.zonepulse.app.data.map.MapLayerKey
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.zonepulse.app.data.GameMode
import com.zonepulse.app.data.knowledge.KnowledgeDataOrigin
import com.zonepulse.app.data.knowledge.KnowledgeVerificationStatus
import com.zonepulse.app.data.knowledge.PoiCategory
import com.zonepulse.app.data.knowledge.PoiRecord
import com.zonepulse.app.ui.state.CompanionUiState
import com.zonepulse.app.ui.state.GameContextState
import com.zonepulse.app.ui.theme.ZonePulseTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class InteractiveMapCanvasUiTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun showSectorGridFalseKeepsPoiMarkersVisibleAndClickable() {
        val poiA = samplePoi(id = "poi-alpha", name = "Alpha Stash", x = 0.25, y = 0.35)
        val poiB = samplePoi(id = "poi-bravo", name = "Bravo Bunker", x = 0.70, y = 0.60)
        var clickedPoiId: String? = null

        composeRule.setContent {
            ZonePulseTheme {
                InteractiveMapCanvas(
                    geometryPackage = fallbackGridPackage("hajin-br", "BATTLE_ROYALE"),
                    positionedPois = listOf(poiA, poiB),
                    zones = emptyList(),
                    showSectorGrid = false,
                    selectedPoiId = null,
                    isPinPlacementMode = false,
                    onTogglePinPlacementMode = {},
                    onSelectPoi = { clickedPoiId = it.id },
                    onCreatePinAtCoordinates = { _, _, _ -> },
                )
            }
        }

        composeRule.onNodeWithTag("map_poi_marker_poi-alpha").assertIsDisplayed()
        composeRule.onNodeWithTag("map_poi_marker_poi-bravo").assertIsDisplayed()
        composeRule.onNodeWithTag("map_poi_marker_poi-alpha").performClick()

        assertEquals("poi-alpha", clickedPoiId)
    }

    @Test
    fun emptyRoomPoisShowNoDemoPinsAndHideUnverifiedSectorLabels() {
        composeRule.setContent {
            ZonePulseTheme {
                InteractiveMapCanvas(
                    geometryPackage = fallbackGridPackage("hajin-br", "BATTLE_ROYALE"),
                    positionedPois = emptyList(),
                    zones = emptyList(),
                    showSectorGrid = true,
                    selectedPoiId = null,
                    isPinPlacementMode = false,
                    onTogglePinPlacementMode = {},
                    onSelectPoi = {},
                    onCreatePinAtCoordinates = { _, _, _ -> },
                )
            }
        }

        composeRule.onNodeWithTag("map_canvas_viewport").assertIsDisplayed()
        composeRule.onAllNodesWithTag("map_sector_col_label_A").assertCountEquals(0)
        composeRule.onAllNodesWithTag("map_sector_row_label_1").assertCountEquals(0)
        composeRule.onNodeWithText("Bunker 1").assertDoesNotExist()
        composeRule.onNodeWithText("Point 1").assertDoesNotExist()
        composeRule.onNodeWithText("Punkt 1").assertDoesNotExist()
    }

    @Test
    fun multipleRoomPoisRenderWithoutMarkerDuplication() {
        val pois = listOf(
            samplePoi(id = "poi-1", name = "POI One", x = 0.2, y = 0.2),
            samplePoi(id = "poi-2", name = "POI Two", x = 0.5, y = 0.5),
            samplePoi(id = "poi-3", name = "POI Three", x = 0.8, y = 0.8),
        )

        composeRule.setContent {
            ZonePulseTheme {
                InteractiveMapCanvas(
                    geometryPackage = fallbackGridPackage("hajin-dmz", "DMZ"),
                    positionedPois = pois,
                    zones = emptyList(),
                    showSectorGrid = true,
                    selectedPoiId = null,
                    isPinPlacementMode = false,
                    onTogglePinPlacementMode = {},
                    onSelectPoi = {},
                    onCreatePinAtCoordinates = { _, _, _ -> },
                )
            }
        }

        pois.forEach { poi ->
            composeRule.onAllNodesWithTag("map_poi_marker_${poi.id}").assertCountEquals(1)
        }
    }

    @Test
    fun panZoomThenTapAndLongPressBothCreatePinsWithoutLostGestures() {
        val createdPins = mutableListOf<Triple<Double, Double, String>>()

        composeRule.setContent {
            ZonePulseTheme {
                InteractiveMapCanvas(
                    geometryPackage = fallbackGridPackage("hajin-br", "BATTLE_ROYALE"),
                    positionedPois = emptyList(),
                    zones = emptyList(),
                    selectedPoiId = null,
                    isPinPlacementMode = true,
                    onTogglePinPlacementMode = {},
                    onSelectPoi = {},
                    onCreatePinAtCoordinates = { x, y, sector -> createdPins += Triple(x, y, sector) },
                )
            }
        }

        composeRule.onNodeWithTag("map_zoom_in").performClick()
        composeRule.onNodeWithTag("map_canvas_viewport").performTouchInput {
            down(center)
            moveBy(Offset(48f, 24f))
            up()
        }
        composeRule.onNodeWithTag("map_canvas_viewport").performTouchInput { click(center) }
        composeRule.onNodeWithTag("map_canvas_viewport").performTouchInput { longClick(center) }

        composeRule.runOnIdle {
            assertEquals(2, createdPins.size)
            createdPins.forEach { (x, y, sector) ->
                assertTrue(x.isFinite())
                assertTrue(y.isFinite())
                assertEquals("", sector)
            }
        }
    }

    @Test
    fun changingLayerResetsViewportAndMeasurementButKeepsPois() {
        var layerKey by mutableStateOf(MapLayerKey("hajin-br", "BATTLE_ROYALE", "surface"))
        val createdPins = mutableListOf<Pair<Double, Double>>()
        val poi = samplePoi(id = "persistent-poi", name = "Persistent POI", x = 0.3, y = 0.4)

        composeRule.setContent {
            ZonePulseTheme {
                InteractiveMapCanvas(
                    geometryPackage = fallbackGridPackage("hajin-br", "BATTLE_ROYALE"),
                    layerKey = layerKey,
                    positionedPois = listOf(poi),
                    zones = emptyList(),
                    selectedPoiId = null,
                    isPinPlacementMode = true,
                    onTogglePinPlacementMode = {},
                    onSelectPoi = {},
                    onCreatePinAtCoordinates = { x, y, _ -> createdPins += x to y },
                )
            }
        }

        composeRule.onNodeWithTag("map_zoom_in").performClick()
        composeRule.onNodeWithTag("map_measure_toggle").performClick()
        val viewport = composeRule.onNodeWithTag("map_canvas_viewport")
        viewport.performTouchInput { click(center) }
        viewport.performTouchInput { click(center) }
        composeRule.onNodeWithTag("map_measure_hud").assertIsDisplayed()
        viewport.performTouchInput {
            down(center)
            moveBy(Offset(52f, 28f))
            up()
        }

        composeRule.runOnIdle {
            layerKey = MapLayerKey("hajin-br", "BATTLE_ROYALE", "underground")
        }

        composeRule.onNodeWithTag("map_zoom_level").assertIsDisplayed()
        composeRule.onNodeWithText("1.0x").assertIsDisplayed()
        composeRule.onAllNodesWithTag("map_measure_hud").assertCountEquals(0)
        composeRule.onNodeWithTag("map_poi_marker_persistent-poi").assertIsDisplayed()
        composeRule.onNodeWithTag("map_canvas_viewport").performTouchInput { click(center) }

        composeRule.runOnIdle {
            assertEquals(1, createdPins.size)
            assertEquals(0.5, createdPins.single().first, 1e-4)
            assertEquals(0.5, createdPins.single().second, 1e-4)
        }

        composeRule.onNodeWithTag("map_zoom_in").performClick()
        composeRule.onNodeWithTag("map_measure_toggle").performClick()
        val undergroundViewport = composeRule.onNodeWithTag("map_canvas_viewport")
        undergroundViewport.performTouchInput { click(center) }
        undergroundViewport.performTouchInput { click(center) }
        composeRule.onNodeWithTag("map_measure_hud").assertIsDisplayed()
        composeRule.runOnIdle {
            layerKey = MapLayerKey("hajin-br", "BATTLE_ROYALE", "surface")
        }

        composeRule.onNodeWithText("1.0x").assertIsDisplayed()
        composeRule.onAllNodesWithTag("map_measure_hud").assertCountEquals(0)
        composeRule.onNodeWithTag("map_poi_marker_persistent-poi").assertIsDisplayed()
        composeRule.onNodeWithTag("map_canvas_viewport").performTouchInput { click(center) }
        composeRule.runOnIdle {
            assertEquals(2, createdPins.size)
            assertEquals(0.5, createdPins.last().first, 1e-4)
            assertEquals(0.5, createdPins.last().second, 1e-4)
        }
    }

    @Test
    fun mapScreenOnVerdanskShowsActiveMapLabelAndNoHajinDemoPins() {
        composeRule.setContent {
            ZonePulseTheme {
                MapScreen(
                    state = CompanionUiState(
                        gameContext = GameContextState(
                            selectedMode = GameMode.BattleRoyale,
                            selectedMapId = "verdansk-br",
                        ),
                    ),
                    onSelectMode = {},
                    onSelectMap = {},
                    onFocusInScanner = {},
                )
            }
        }

        composeRule.onNodeWithText("Verdansk · Battle Royale").assertIsDisplayed()
        composeRule.onNodeWithText("HAJIN · Battle Royale").assertDoesNotExist()
        composeRule.onNodeWithText("Bunker 1").assertDoesNotExist()
        composeRule.onNodeWithText("Point 1").assertDoesNotExist()
        composeRule.onNodeWithText("Punkt 1").assertDoesNotExist()
    }

    private fun samplePoi(
        id: String,
        name: String,
        x: Double,
        y: Double,
    ) = PoiRecord(
        id = id,
        mapId = "hajin-br",
        modeId = "BATTLE_ROYALE",
        name = name,
        category = PoiCategory.BUNKER,
        sector = "",
        normalizedX = x,
        normalizedY = y,
        sourceId = null,
        sourcePublisher = null,
        sourceUrl = null,
        checkedAt = null,
        verificationStatus = KnowledgeVerificationStatus.USER_OBSERVED,
        dataOrigin = KnowledgeDataOrigin.USER_OBSERVATION,
        patchId = "season-1-reloaded",
        layerId = "surface",
    )
}
