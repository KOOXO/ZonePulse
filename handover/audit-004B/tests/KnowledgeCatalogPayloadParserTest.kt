package com.zonepulse.app.data.sync

import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import java.nio.file.Files
import java.nio.file.Path

class KnowledgeCatalogPayloadParserTest {

    private val parser = CatalogPayloadParser()

    private fun readSeedJson(): JSONObject {
        val candidates = listOf(
            Path.of("src/main/assets/catalog-seed.json"),
            Path.of("app/src/main/assets/catalog-seed.json"),
        )
        val found = candidates.firstOrNull { Files.exists(it) }
            ?: error("Could not locate catalog-seed.json from ${Path.of("").toAbsolutePath()}")
        return JSONObject(Files.readString(found))
    }

    @Test
    fun legacySeedCatalogParsesWithoutKnowledgeSections() {
        val seedBytes = readSeedJson().toString().toByteArray(Charsets.UTF_8)
        val payload = parser.parseAndValidateCatalog(seedBytes)

        assertFalse(payload.hasPoisSection)
        assertFalse(payload.hasMapZonesSection)
        assertFalse(payload.hasBunkerIntelSection)
        assertFalse(payload.hasRecognitionAliasesSection)
        assertTrue(payload.pois.isEmpty())
        assertTrue(payload.mapZones.isEmpty())
        assertTrue(payload.bunkerIntel.isEmpty())
        assertTrue(payload.recognitionAliases.isEmpty())
    }

    @Test
    fun parsesAndValidatesCatalogWithKnowledgeSectionsIncludingMapZonesAndCommunityCurated() {
        val catalogJson = buildExtendedCatalogJson()
        val payload = parser.parseAndValidateCatalog(catalogJson.toString().toByteArray(Charsets.UTF_8))

        assertTrue(payload.hasPoisSection)
        assertTrue(payload.hasMapZonesSection)
        assertTrue(payload.hasBunkerIntelSection)
        assertTrue(payload.hasRecognitionAliasesSection)
        assertEquals(3, payload.pois.size)
        assertEquals(2, payload.mapZones.size)
        assertEquals(2, payload.bunkerIntel.size)
        assertEquals(3, payload.recognitionAliases.size)

        val poi1 = payload.pois.single { it.id == "poi-test-1" }
        assertEquals("underground", poi1.layerId)
        assertEquals("LOCKED_BUNKER", poi1.subCategory)
        assertEquals("Lower tunnel", poi1.notes)

        val poiWithoutCoords = payload.pois.single { it.id == "poi-test-2" }
        assertNull(poiWithoutCoords.normalizedX)
        assertNull(poiWithoutCoords.normalizedY)
        assertEquals("surface", poiWithoutCoords.layerId)

        val communityPoi = payload.pois.single { it.id == "poi-test-community" }
        assertEquals("COMMUNITY_CURATED", communityPoi.dataOrigin)
        assertEquals("UNVERIFIED", communityPoi.verificationStatus)

        val zoneCircle = payload.mapZones.single { it.id == "zone-test-circle" }
        assertEquals("CIRCLE", zoneCircle.shapeType)
        assertEquals(0.5, zoneCircle.centerX!!, 0.0001)
        assertEquals(0.2, zoneCircle.radius!!, 0.0001)

        val arrayAlias = payload.recognitionAliases.single { it.id == "alias-1" }
        assertEquals("Test Bunker Alpha|Alpha Keypad", arrayAlias.alternativeSpellings)

        val stringAlias = payload.recognitionAliases.single { it.id == "alias-2" }
        assertEquals("Axion Rifle|Axion AR", stringAlias.alternativeSpellings)
    }

    @Test
    fun rejectsMalformedOrUnverifiedKnowledgePayloads() {
        // 1. Partial coordinates (X present, Y missing)
        val partialCoords = buildExtendedCatalogJson().apply {
            getJSONArray("pois").getJSONObject(1).put("normalizedX", 0.5)
        }
        assertThrows(IllegalArgumentException::class.java) {
            parser.parseAndValidateCatalog(partialCoords.toString().toByteArray(Charsets.UTF_8))
        }

        // 2. Out-of-range coordinates (> 1.0)
        val outOfRangeCoords = buildExtendedCatalogJson().apply {
            getJSONArray("pois").getJSONObject(0).put("normalizedX", 1.25)
        }
        assertThrows(IllegalArgumentException::class.java) {
            parser.parseAndValidateCatalog(outOfRangeCoords.toString().toByteArray(Charsets.UTF_8))
        }

        // 3. DYNAMIC_MATCH_CODE claiming STATIC validityType
        val dynamicClaimingStatic = buildExtendedCatalogJson().apply {
            getJSONArray("bunkerIntel").getJSONObject(1).put("validityType", "STATIC")
        }
        assertThrows(IllegalArgumentException::class.java) {
            parser.parseAndValidateCatalog(dynamicClaimingStatic.toString().toByteArray(Charsets.UTF_8))
        }

        // 4. STATIC_CODE with blank accessCode
        val staticBlankCode = buildExtendedCatalogJson().apply {
            getJSONArray("bunkerIntel").getJSONObject(0).put("accessCode", "")
        }
        assertThrows(IllegalArgumentException::class.java) {
            parser.parseAndValidateCatalog(staticBlankCode.toString().toByteArray(Charsets.UTF_8))
        }

        // 5. Remote catalog claiming USER_OBSERVATION or AI_UNVERIFIED origin
        val remoteUserObservation = buildExtendedCatalogJson().apply {
            getJSONArray("pois").getJSONObject(0).put("dataOrigin", "USER_OBSERVATION")
        }
        assertThrows(IllegalArgumentException::class.java) {
            parser.parseAndValidateCatalog(remoteUserObservation.toString().toByteArray(Charsets.UTF_8))
        }
        val remoteAiZone = buildExtendedCatalogJson().apply {
            getJSONArray("mapZones").getJSONObject(0).put("dataOrigin", "AI_UNVERIFIED")
        }
        assertThrows(IllegalArgumentException::class.java) {
            parser.parseAndValidateCatalog(remoteAiZone.toString().toByteArray(Charsets.UTF_8))
        }

        // 6. COMMUNITY_CURATED claiming VERIFIED status, or OFFICIAL claiming AI_SUGGESTED
        val communityClaimingVerified = buildExtendedCatalogJson().apply {
            getJSONArray("pois").getJSONObject(2).put("verificationStatus", "VERIFIED")
        }
        assertThrows(IllegalArgumentException::class.java) {
            parser.parseAndValidateCatalog(communityClaimingVerified.toString().toByteArray(Charsets.UTF_8))
        }
        val remoteAiStatus = buildExtendedCatalogJson().apply {
            getJSONArray("bunkerIntel").getJSONObject(0).put("verificationStatus", "AI_SUGGESTED")
        }
        assertThrows(IllegalArgumentException::class.java) {
            parser.parseAndValidateCatalog(remoteAiStatus.toString().toByteArray(Charsets.UTF_8))
        }

        // 7. POI mode mismatch vs map modeId
        val mismatchedPoiMode = buildExtendedCatalogJson().apply {
            getJSONArray("pois").getJSONObject(0).put("modeId", "DMZ")
        }
        assertThrows(IllegalArgumentException::class.java) {
            parser.parseAndValidateCatalog(mismatchedPoiMode.toString().toByteArray(Charsets.UTF_8))
        }

        // 8. Alias referencing unknown POI / MapZone when sections are present
        val unknownAliasTarget = buildExtendedCatalogJson().apply {
            getJSONArray("recognitionAliases").getJSONObject(0).put("targetId", "nonexistent-poi")
        }
        assertThrows(IllegalArgumentException::class.java) {
            parser.parseAndValidateCatalog(unknownAliasTarget.toString().toByteArray(Charsets.UTF_8))
        }
        val unknownZoneAlias = buildExtendedCatalogJson().apply {
            getJSONArray("recognitionAliases").getJSONObject(2).put("targetId", "nonexistent-zone")
        }
        assertThrows(IllegalArgumentException::class.java) {
            parser.parseAndValidateCatalog(unknownZoneAlias.toString().toByteArray(Charsets.UTF_8))
        }

        // 9. Self-intersecting polygon and out-of-bounds circle in mapZones
        val selfIntersectingZone = buildExtendedCatalogJson().apply {
            getJSONArray("mapZones").getJSONObject(0).put(
                "geometryJson",
                """{"points":[{"x":0.1,"y":0.1},{"x":0.5,"y":0.5},{"x":0.5,"y":0.1},{"x":0.1,"y":0.5}]}""",
            )
        }
        assertThrows(IllegalArgumentException::class.java) {
            parser.parseAndValidateCatalog(selfIntersectingZone.toString().toByteArray(Charsets.UTF_8))
        }

        val outOfBoundsCircleZone = buildExtendedCatalogJson().apply {
            getJSONArray("mapZones").getJSONObject(1).apply {
                put("centerX", 0.9)
                put("radius", 0.25)
                put("geometryJson", """{"cx":0.9,"cy":0.5,"radius":0.25}""")
            }
        }
        assertThrows(IllegalArgumentException::class.java) {
            parser.parseAndValidateCatalog(outOfBoundsCircleZone.toString().toByteArray(Charsets.UTF_8))
        }
    }

    private fun buildExtendedCatalogJson(): JSONObject {
        val root = readSeedJson()
        val firstMap = root.getJSONArray("maps").getJSONObject(0)
        val firstMapId = firstMap.getString("id")
        val firstMapMode = firstMap.getString("modeId")
        val firstSourceId = root.getJSONArray("sources").getJSONObject(0).getString("id")
        val firstWeaponId = root.getJSONArray("weapons").getJSONObject(0).getString("id")

        root.put("catalogVersion", 6)
        root.put(
            "pois",
            JSONArray(
                listOf(
                    JSONObject().apply {
                        put("id", "poi-test-1")
                        put("mapId", firstMapId)
                        put("modeId", firstMapMode)
                        put("name", "Test Bunker Alpha")
                        put("category", "BUNKER")
                        put("sector", "D4")
                        put("normalizedX", 0.42)
                        put("normalizedY", 0.68)
                        put("sourceId", firstSourceId)
                        put("verificationStatus", "VERIFIED")
                        put("dataOrigin", "OFFICIAL")
                        put("layerId", "underground")
                        put("subCategory", "LOCKED_BUNKER")
                        put("notes", "Lower tunnel")
                    },
                    JSONObject().apply {
                        put("id", "poi-test-2")
                        put("mapId", firstMapId)
                        put("modeId", firstMapMode)
                        put("name", "Test Keypad Room")
                        put("category", "ACCESS_SYSTEM")
                        put("sector", "E5")
                        put("sourceId", firstSourceId)
                        put("verificationStatus", "VERIFIED")
                        put("dataOrigin", "OFFICIAL")
                    },
                    JSONObject().apply {
                        put("id", "poi-test-community")
                        put("mapId", firstMapId)
                        put("modeId", firstMapMode)
                        put("name", "Community Key Location")
                        put("category", "KEY_LOCATION")
                        put("sector", "F2")
                        put("normalizedX", 0.61)
                        put("normalizedY", 0.22)
                        put("verificationStatus", "UNVERIFIED")
                        put("dataOrigin", "COMMUNITY_CURATED")
                    },
                ),
            ),
        )
        root.put(
            "mapZones",
            JSONArray(
                listOf(
                    JSONObject().apply {
                        put("id", "zone-test-poly")
                        put("mapId", firstMapId)
                        put("modeId", firstMapMode)
                        put("layerId", "surface")
                        put("name", "Boss Sector East")
                        put("zoneType", "BOSS_ZONE")
                        put("shapeType", "POLYGON")
                        put("geometryJson", """{"points":[{"x":0.1,"y":0.1},{"x":0.4,"y":0.1},{"x":0.4,"y":0.4},{"x":0.1,"y":0.4}]}""")
                        put("colorToken", "danger")
                        put("sourceId", firstSourceId)
                        put("verificationStatus", "VERIFIED")
                        put("dataOrigin", "OFFICIAL")
                    },
                    JSONObject().apply {
                        put("id", "zone-test-circle")
                        put("mapId", firstMapId)
                        put("modeId", firstMapMode)
                        put("layerId", "surface")
                        put("name", "Community Radiation Pocket")
                        put("zoneType", "GAS_RADIATION")
                        put("shapeType", "CIRCLE")
                        put("geometryJson", """{"cx":0.5,"cy":0.5,"radius":0.2}""")
                        put("centerX", 0.5)
                        put("centerY", 0.5)
                        put("radius", 0.2)
                        put("colorToken", "amber")
                        put("verificationStatus", "UNVERIFIED")
                        put("dataOrigin", "COMMUNITY_CURATED")
                    },
                ),
            ),
        )
        root.put(
            "bunkerIntel",
            JSONArray(
                listOf(
                    JSONObject().apply {
                        put("id", "intel-test-static")
                        put("poiId", "poi-test-1")
                        put("accessType", "STATIC_CODE")
                        put("accessCode", "0000")
                        put("instructions", "Static test fixture")
                        put("patchId", root.getString("patchId"))
                        put("validityType", "STATIC")
                        put("sourceId", firstSourceId)
                        put("confidence", "A")
                        put("verificationStatus", "VERIFIED")
                        put("dataOrigin", "OFFICIAL")
                    },
                    JSONObject().apply {
                        put("id", "intel-test-dynamic")
                        put("poiId", "poi-test-2")
                        put("accessType", "DYNAMIC_MATCH_CODE")
                        put("accessCode", "")
                        put("instructions", "Read keypad note in match")
                        put("patchId", root.getString("patchId"))
                        put("validityType", "DYNAMIC")
                        put("sourceId", firstSourceId)
                        put("confidence", "B")
                        put("verificationStatus", "VERIFIED")
                        put("dataOrigin", "OFFICIAL")
                    },
                ),
            ),
        )
        root.put(
            "recognitionAliases",
            JSONArray(
                listOf(
                    JSONObject().apply {
                        put("id", "alias-1")
                        put("canonicalTerm", "Bunker Alpha")
                        put("alternativeSpellings", JSONArray(listOf("Test Bunker Alpha", "Alpha Keypad")))
                        put("targetId", "poi-test-1")
                        put("targetType", "POI")
                        put("recognitionType", "OCR_TEXT")
                        put("languageCode", "en")
                        put("sourceId", firstSourceId)
                    },
                    JSONObject().apply {
                        put("id", "alias-2")
                        put("canonicalTerm", "Axion")
                        put("alternativeSpellings", "Axion Rifle|Axion AR")
                        put("targetId", firstWeaponId)
                        put("targetType", "WEAPON")
                        put("recognitionType", "OCR_TEXT")
                        put("languageCode", "all")
                        put("sourceId", firstSourceId)
                    },
                    JSONObject().apply {
                        put("id", "alias-3")
                        put("canonicalTerm", "Boss Sector East")
                        put("alternativeSpellings", "Boss East")
                        put("targetId", "zone-test-poly")
                        put("targetType", "MAP_ZONE")
                        put("recognitionType", "OCR_TEXT")
                        put("languageCode", "all")
                        put("sourceId", firstSourceId)
                    },
                ),
            ),
        )
        return root
    }
}
