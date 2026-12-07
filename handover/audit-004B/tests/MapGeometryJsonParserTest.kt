package com.zonepulse.app.data.map

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import java.nio.file.Files
import java.nio.file.Path

class MapGeometryJsonParserTest {

    private val parser = MapGeometryJsonParser()

    private fun readAssetJson(): String {
        val candidates = listOf(
            Path.of("src/main/assets/maps/map_geometries.json"),
            Path.of("app/src/main/assets/maps/map_geometries.json"),
        )
        val found = candidates.firstOrNull { Files.exists(it) }
            ?: error("Could not locate map_geometries.json from ${Path.of("").toAbsolutePath()}")
        return Files.readString(found)
    }

    @Test
    fun bundledAssetMapsDefaultToApprovedGridOnlyPlaceholdersWithEmptyVectorLayers() {
        val raw = readAssetJson()
        val packages = parser.parseCatalog(raw, failOnUnapprovedVectorLayers = true)

        assertEquals(
            setOf("hajin-dmz", "hajin-br", "x01-dmz", "verdansk-br", "zodiac-res", "rebirth-res"),
            packages.map(MapGeometryPackage::mapId).toSet(),
        )
        packages.forEach { pkg ->
            assertEquals(MapGeometryOriginType.GRID_ONLY_PLACEHOLDER, pkg.provenance.originType)
            assertEquals(MapGeometryReleaseGateStatus.BLOCKED_UNAPPROVED, pkg.provenance.releaseGateStatus)
            assertFalse(pkg.provenance.isFormallyApproved)
            assertTrue(pkg.isGridOnlyFallback)
            assertTrue(pkg.vectorLayers.isEmpty())
            assertTrue(pkg.layers.isNotEmpty())
        }
    }

    @Test
    fun unapprovedVectorLayersFailStrictCheckAndStripAtRuntime() {
        val unapprovedWithVector = """
            {
              "schemaVersion": 1,
              "maps": [
                {
                  "mapId": "hajin-dmz",
                  "modeId": "DMZ",
                  "provenance": {
                    "originType": "GRID_ONLY_PLACEHOLDER",
                    "licenseType": "NONE_GRID_ONLY",
                    "licenseReference": "",
                    "createdBy": "Test",
                    "reviewedBy": "",
                    "approvedAtUtc": "",
                    "releaseGateStatus": "BLOCKED_UNAPPROVED"
                  },
                  "calibration": {
                    "gridColumns": 10,
                    "gridRows": 10,
                    "aspectRatio": 1.0,
                    "originNote": "Test"
                  },
                  "layers": [{ "id": "surface", "label": "Surface", "order": 0 }],
                  "vectorLayers": [
                    {
                      "id": "vl-1",
                      "layerId": "surface",
                      "category": "BUILDING",
                      "label": "Buildings",
                      "features": [
                        {
                          "id": "b1",
                          "shapeType": "POLYGON",
                          "points": [[0.1,0.1],[0.3,0.1],[0.3,0.3]]
                        }
                      ]
                    }
                  ]
                }
              ]
            }
        """.trimIndent()

        assertThrows(IllegalArgumentException::class.java) {
            parser.parseCatalog(unapprovedWithVector, failOnUnapprovedVectorLayers = true)
        }

        val runtimeParsed = parser.parseCatalog(unapprovedWithVector, failOnUnapprovedVectorLayers = false).single()
        assertTrue(runtimeParsed.isGridOnlyFallback)
        assertTrue(runtimeParsed.vectorLayers.isEmpty())
    }

    @Test
    fun invalidVectorFeatureGeometryInMapAssetIsRejected() {
        val invalidCircleAsset = """
            {
              "schemaVersion": 1,
              "maps": [
                {
                  "mapId": "hajin-dmz",
                  "modeId": "DMZ",
                  "provenance": {
                    "originType": "ORIGINAL_CLEAN_ROOM",
                    "licenseType": "CC0-1.0",
                    "licenseReference": "CLEANROOM-001",
                    "createdBy": "Author",
                    "reviewedBy": "Reviewer",
                    "approvedAtUtc": "2026-12-05T12:00:00Z",
                    "releaseGateStatus": "APPROVED_FOR_RELEASE"
                  },
                  "calibration": {
                    "gridColumns": 10,
                    "gridRows": 10,
                    "aspectRatio": 2.0,
                    "originNote": "Test"
                  },
                  "layers": [{ "id": "surface", "label": "Surface", "order": 0 }],
                  "vectorLayers": [
                    {
                      "id": "vl-1",
                      "layerId": "surface",
                      "category": "ZONE",
                      "label": "Zones",
                      "features": [
                        {
                          "id": "circle-out",
                          "shapeType": "CIRCLE",
                          "cx": 0.5,
                          "cy": 0.5,
                          "radius": 0.4
                        }
                      ]
                    }
                  ]
                }
              ]
            }
        """.trimIndent()

        assertThrows(IllegalArgumentException::class.java) {
            parser.parseCatalog(invalidCircleAsset, failOnUnapprovedVectorLayers = true)
        }
    }
}
