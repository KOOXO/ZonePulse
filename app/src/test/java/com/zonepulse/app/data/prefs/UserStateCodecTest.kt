package com.zonepulse.app.data.prefs

import com.zonepulse.app.data.account.OperatorPlaystyleTag
import com.zonepulse.app.ui.map.TacticalChecklist
import com.zonepulse.app.ui.map.TacticalChecklistStep
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class UserStateCodecTest {
    @Test
    fun recentListMaintainsRecencyOrderDeduplicatesAndCaps() {
        var recents = emptyList<String>()
        for (i in 1..15) {
            recents = UserStateCodec.appendRecent(recents, "map-$i")
        }
        assertEquals(UserStateCodec.MAX_RECENT_ITEMS, recents.size)
        assertEquals("map-15", recents.first())

        recents = UserStateCodec.appendRecent(recents, "map-8")
        assertEquals("map-8", recents.first())
        assertEquals(UserStateCodec.MAX_RECENT_ITEMS, recents.size)

        val encoded = UserStateCodec.encodeRecentList(recents)
        assertEquals(recents, UserStateCodec.decodeRecentList(encoded))
    }

    @Test
    fun favoritesToggleAndEnforceCap() {
        var favorites = emptySet<String>()
        favorites = UserStateCodec.toggleFavorite(favorites, "poi-1")
        assertEquals(setOf("poi-1"), favorites)

        favorites = UserStateCodec.toggleFavorite(favorites, "poi-1")
        assertTrue(favorites.isEmpty())

        for (i in 1..110) {
            favorites = UserStateCodec.toggleFavorite(favorites, "poi-$i")
        }
        assertEquals(UserStateCodec.MAX_FAVORITES, favorites.size)
        val decoded = UserStateCodec.decodeIdSet(UserStateCodec.encodeIdSet(favorites))
        assertEquals(UserStateCodec.MAX_FAVORITES, decoded.size)
    }

    @Test
    fun scanHistorySnapshotsRoundTripPreserveHistoricalTrustAndCapAtMax() {
        var history = emptyList<HistoricalScanSnapshot>()
        for (i in 1..25) {
            history = UserStateCodec.appendScanSnapshot(
                history,
                HistoricalScanSnapshot(
                    scanId = "scan-$i",
                    scannedAtEpochMs = 1_700_000_000_000L + i,
                    rawText = "BUNKER 0$i CODE 1234",
                    normalizedText = "BUNKER 0$i CODE 1234",
                    mapId = "verdansk-br",
                    modeId = "BattleRoyale",
                    patchIdAtScan = "season-1-reloaded",
                    trustStatusAtScan = if (i % 2 == 0) "COMMUNITY" else "OBSERVATION",
                    dataOriginAtScan = if (i % 2 == 0) "COMMUNITY_CURATED" else "USER_OBSERVATION",
                    matchedPoiId = "poi-$i",
                    matchedIntelId = "intel-$i",
                    titleAtScan = "Bunker 0$i",
                ),
            )
        }

        assertEquals(UserStateCodec.MAX_SCAN_HISTORY, history.size)
        assertEquals("scan-25", history.first().scanId)

        val encoded = UserStateCodec.encodeScanHistory(history)
        val decoded = UserStateCodec.decodeScanHistory(encoded)
        assertEquals(history, decoded)
        assertEquals("OBSERVATION", decoded.first().trustStatusAtScan)
        assertEquals("USER_OBSERVATION", decoded.first().dataOriginAtScan)
    }

    @Test
    fun checklistStatesEncodeDecodeUpsertAndCapWithoutCorrupting() {
        var states = emptyMap<String, TacticalChecklist>()
        for (i in 1..105) {
            val key = "verdansk-br::BATTLEROYALE::poi-$i"
            states = UserStateCodec.upsertChecklistState(
                current = states,
                key = key,
                checklist = TacticalChecklist(
                    poiId = "poi-$i",
                    title = "Bunker $i",
                    category = "BUNKER",
                    steps = listOf(
                        TacticalChecklistStep("1", "Step 1", "Detail 1", isDone = i % 2 == 0),
                        TacticalChecklistStep("2", "Step 2", "Detail 2", isDone = false),
                    ),
                ),
            )
        }

        assertEquals(UserStateCodec.MAX_CHECKLIST_STATES, states.size)
        assertTrue(states.containsKey("verdansk-br::BATTLEROYALE::poi-105"))
        assertTrue(!states.containsKey("verdansk-br::BATTLEROYALE::poi-1"))

        val ignoredBlank = UserStateCodec.upsertChecklistState(
            current = states,
            key = "   ",
            checklist = states.values.first(),
        )
        assertEquals(states, ignoredBlank)

        val encoded = UserStateCodec.encodeChecklistStates(states)
        val decoded = UserStateCodec.decodeChecklistStates(encoded)
        assertEquals(states, decoded)
        assertTrue(decoded.getValue("verdansk-br::BATTLEROYALE::poi-104").steps.first().isDone)
    }

    @Test
    fun corruptedJsonFallsBackSafelyWithoutExceptions() {
        assertTrue(UserStateCodec.decodeIdSet("{not-json").isEmpty())
        assertTrue(UserStateCodec.decodeRecentList("broken").isEmpty())
        assertTrue(UserStateCodec.decodeScanHistory("[{\"bad\":true}, 42]").isEmpty())
        assertTrue(UserStateCodec.decodeChecklistStates("{broken").isEmpty())
        assertTrue(UserStateCodec.decodeChecklistStates("{\"k1\":{\"steps\":[]}}").isEmpty())
        assertNull(
            UserStateCodec.decodeScanHistory(
                "[{\"scanId\":\"s1\",\"trustStatusAtScan\":\"UNKNOWN\",\"patchIdAtScan\":\"\"}]",
            ).single().patchIdAtScan,
        )
    }

    @Test
    fun playstyleTagsToggleEnforcesSingleInputMethodAndRoundTrips() {
        var tags = emptySet<OperatorPlaystyleTag>()
        tags = UserStateCodec.togglePlaystyleTag(tags, OperatorPlaystyleTag.CONTROLLER)
        tags = UserStateCodec.togglePlaystyleTag(tags, OperatorPlaystyleTag.AGGRESSIVE)
        tags = UserStateCodec.togglePlaystyleTag(tags, OperatorPlaystyleTag.DMZ_SOLO)
        assertEquals(
            setOf(
                OperatorPlaystyleTag.CONTROLLER,
                OperatorPlaystyleTag.AGGRESSIVE,
                OperatorPlaystyleTag.DMZ_SOLO,
            ),
            tags,
        )

        // Switching input method replaces CONTROLLER with MNK without touching playstyle tags
        tags = UserStateCodec.togglePlaystyleTag(tags, OperatorPlaystyleTag.MNK)
        assertEquals(
            setOf(
                OperatorPlaystyleTag.MNK,
                OperatorPlaystyleTag.AGGRESSIVE,
                OperatorPlaystyleTag.DMZ_SOLO,
            ),
            tags,
        )

        // Tapping active input method clears it
        tags = UserStateCodec.togglePlaystyleTag(tags, OperatorPlaystyleTag.MNK)
        assertEquals(
            setOf(OperatorPlaystyleTag.AGGRESSIVE, OperatorPlaystyleTag.DMZ_SOLO),
            tags,
        )

        val encoded = UserStateCodec.encodePlaystyleTags(tags)
        assertEquals(tags, UserStateCodec.decodePlaystyleTags(encoded))
        assertEquals(
            setOf(OperatorPlaystyleTag.MNK, OperatorPlaystyleTag.LONG_RANGE),
            UserStateCodec.decodePlaystyleTags("[\"controller\",\"mnk\",\"unknown\",\"long_range\"]"),
        )
        assertTrue(UserStateCodec.decodePlaystyleTags("{corrupt").isEmpty())
    }
}
