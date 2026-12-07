package com.zonepulse.app.events

import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class EventCountdownCalculatorTest {

    private val baseNowMs = 1_765_000_000_000L
    private val minuteMs = 60L * 1000L
    private val hourMs = 60L * minuteMs
    private val dayMs = 24L * hourMs

    private fun sampleReward(
        id: String,
        type: EventRewardType = EventRewardType.COSMETIC,
    ) = EventRewardItem(
        id = id,
        title = "Reward $id",
        rewardType = type,
        unlockCriteria = "Test criteria",
    )

    @Test
    fun evaluateReturnsActiveAndCompactLabelsWhenMoreThan48HoursRemain() {
        val endsAt = baseNowMs + (4L * dayMs) + (12L * hourMs) + (30L * minuteMs)

        val result = EventCountdownCalculator.evaluate(
            endsAtEpochMs = endsAt,
            nowEpochMs = baseNowMs,
        )

        assertEquals(EventCountdownStatus.ACTIVE, result.status)
        assertEquals(4L, result.days)
        assertEquals(12L, result.hours)
        assertEquals("4T 12S", result.compactLabel(isGerman = true))
        assertEquals("4D 12H", result.compactLabel(isGerman = false))
    }

    @Test
    fun evaluateReturnsEndingSoonAtAndBelow48HourThreshold() {
        val exactBoundary = EventCountdownCalculator.evaluate(
            endsAtEpochMs = baseNowMs + (48L * hourMs),
            nowEpochMs = baseNowMs,
        )
        assertEquals(EventCountdownStatus.ENDING_SOON, exactBoundary.status)
        assertEquals("2T 0S", exactBoundary.compactLabel(isGerman = true))
        assertEquals("2D 0H", exactBoundary.compactLabel(isGerman = false))

        val aboveBoundary = EventCountdownCalculator.evaluate(
            endsAtEpochMs = baseNowMs + (48L * hourMs) + 1L,
            nowEpochMs = baseNowMs,
        )
        assertEquals(EventCountdownStatus.ACTIVE, aboveBoundary.status)

        val underOneDay = EventCountdownCalculator.evaluate(
            endsAtEpochMs = baseNowMs + (14L * hourMs) + (20L * minuteMs),
            nowEpochMs = baseNowMs,
        )
        assertEquals(EventCountdownStatus.ENDING_SOON, underOneDay.status)
        assertEquals("14S 20M", underOneDay.compactLabel(isGerman = true))
        assertEquals("14H 20M", underOneDay.compactLabel(isGerman = false))
    }

    @Test
    fun evaluateReturnsExpiredAndSelectMostUrgentEventSkipsExpired() {
        val atZero = EventCountdownCalculator.evaluate(baseNowMs, baseNowMs)
        val inPast = EventCountdownCalculator.evaluate(baseNowMs - 10_000L, baseNowMs)

        assertEquals(EventCountdownStatus.EXPIRED, atZero.status)
        assertEquals(0L, atZero.remainingMs)
        assertEquals("ABGELAUFEN", atZero.compactLabel(isGerman = true))
        assertEquals("EXPIRED", atZero.compactLabel(isGerman = false))
        assertEquals(EventCountdownStatus.EXPIRED, inPast.status)

        val expired = TrackedSeasonEvent(
            id = "expired",
            title = "Expired Event",
            type = TrackedEventType.LIMITED_EVENT,
            endsAtEpochMs = baseNowMs - hourMs,
            rewards = emptyList(),
        )
        val later = TrackedSeasonEvent(
            id = "later",
            title = "Battle Pass",
            type = TrackedEventType.BATTLE_PASS,
            endsAtEpochMs = baseNowMs + (10L * dayMs),
            rewards = emptyList(),
        )
        val urgent = TrackedSeasonEvent(
            id = "urgent",
            title = "Urgent Event",
            type = TrackedEventType.WEEKLY_CHALLENGE,
            endsAtEpochMs = baseNowMs + (12L * hourMs),
            rewards = emptyList(),
        )

        val selected = EventCountdownCalculator.selectMostUrgentEvent(
            events = listOf(expired, later, urgent),
            nowEpochMs = baseNowMs,
        )
        assertEquals("urgent", selected?.id)
        assertNull(
            EventCountdownCalculator.selectMostUrgentEvent(
                events = listOf(expired),
                nowEpochMs = baseNowMs,
            ),
        )
    }

    @Test
    fun calculateProgressComputesCountsFractionsAndPercentagesDeterministically() {
        val rewards = listOf(
            sampleReward("r1", EventRewardType.WEAPON_BLUEPRINT),
            sampleReward("r2", EventRewardType.APEX_CONVERSION),
            sampleReward("r3", EventRewardType.CAMO),
        )

        val empty = EventCountdownCalculator.calculateProgress(emptyList(), setOf("r1"))
        assertEquals(0, empty.completedCount)
        assertEquals(0, empty.totalCount)
        assertEquals(0f, empty.fraction, 0.0001f)
        assertEquals(0, empty.percent)

        val zero = EventCountdownCalculator.calculateProgress(rewards, emptySet())
        assertEquals(0, zero.completedCount)
        assertEquals(3, zero.totalCount)
        assertEquals(0, zero.percent)

        val twoOfThree = EventCountdownCalculator.calculateProgress(
            rewards = rewards,
            claimedRewardIds = setOf("r1", "r3", "unrelated"),
        )
        assertEquals(2, twoOfThree.completedCount)
        assertEquals(3, twoOfThree.totalCount)
        assertEquals(2f / 3f, twoOfThree.fraction, 0.0001f)
        assertEquals(67, twoOfThree.percent)

        val complete = EventCountdownCalculator.calculateProgress(
            rewards = rewards,
            claimedRewardIds = setOf("r1", "r2", "r3"),
        )
        assertEquals(3, complete.completedCount)
        assertEquals(1f, complete.fraction, 0.0001f)
        assertEquals(100, complete.percent)
    }

    @Test
    fun repositorySupportsEmptyCatalogStateAndOfflineSeedFallback() = runBlocking {
        val seedRepo = DefaultSeasonEventRepository(
            signedCatalogEventsFlow = flowOf(null),
            nowProvider = { baseNowMs },
        )
        val seedEvents = seedRepo.observeEvents().first()
        assertEquals(3, seedEvents.size)
        assertTrue(seedEvents.all { it.dataSource == EventDataSource.OFFLINE_SEED })

        val emptyRepo = DefaultSeasonEventRepository(
            signedCatalogEventsFlow = flowOf(emptyList()),
            nowProvider = { baseNowMs },
        )
        assertTrue(emptyRepo.observeEvents().first().isEmpty())

        val rawJson = """
            {
              "events": [
                {
                  "id": "cat-evt-1",
                  "title": "Signed Catalog Event",
                  "type": "BATTLE_PASS",
                  "endsAtEpochMs": ${baseNowMs + 5L * dayMs},
                  "seasonLabel": "Season 2",
                  "rewards": [
                    {
                      "id": "cat-rew-1",
                      "title": "Shadow Spec",
                      "rewardType": "WEAPON_BLUEPRINT",
                      "baseWeaponId": "m4",
                      "baseWeaponName": "M4",
                      "weaponClass": "AR",
                      "unlockCriteria": "Sector 4"
                    }
                  ]
                }
              ]
            }
        """.trimIndent()
        val parsed = SeasonEventCatalogCodec.parseEventsJson(rawJson)
        assertEquals(1, parsed.size)
        assertEquals(EventDataSource.SIGNED_CATALOG, parsed.first().dataSource)
        assertEquals(TrackedEventType.BATTLE_PASS, parsed.first().type)
        assertEquals(EventRewardType.WEAPON_BLUEPRINT, parsed.first().rewards.first().rewardType)
    }
}
