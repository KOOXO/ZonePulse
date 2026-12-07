package com.zonepulse.app.events

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject

enum class TrackedEventType {
    BATTLE_PASS,
    LIMITED_EVENT,
    WEEKLY_CHALLENGE,
    ;

    companion object {
        fun fromName(raw: String?): TrackedEventType =
            entries.firstOrNull { it.name.equals(raw?.trim(), ignoreCase = true) } ?: LIMITED_EVENT
    }
}

enum class EventRewardType {
    WEAPON_BLUEPRINT,
    APEX_CONVERSION,
    CAMO,
    COSMETIC,
    ;

    companion object {
        fun fromName(raw: String?): EventRewardType =
            entries.firstOrNull { it.name.equals(raw?.trim(), ignoreCase = true) } ?: COSMETIC
    }
}

enum class EventDataSource {
    SIGNED_CATALOG,
    OFFLINE_SEED,
}

data class EventRewardItem(
    val id: String,
    val title: String,
    val rewardType: EventRewardType,
    val baseWeaponId: String? = null,
    val baseWeaponName: String? = null,
    val weaponClass: String? = null,
    val unlockCriteria: String,
)

data class TrackedSeasonEvent(
    val id: String,
    val title: String,
    val type: TrackedEventType,
    val endsAtEpochMs: Long,
    val rewards: List<EventRewardItem>,
    val dataSource: EventDataSource = EventDataSource.OFFLINE_SEED,
    val seasonLabel: String = "",
)

/**
 * Repository abstraction for Season/Battle Pass/Event tracking.
 * Designed so the signed JSON catalog can feed [TrackedSeasonEvent] entries directly
 * without UI refactoring, while falling back cleanly to marked offline seed entries or an empty state.
 */
interface SeasonEventRepository {
    fun observeEvents(): Flow<List<TrackedSeasonEvent>>
}

object SeasonEventCatalogCodec {
    fun parseEventsJson(rawJson: String): List<TrackedSeasonEvent> {
        if (rawJson.isBlank()) return emptyList()
        return runCatching {
            val trimmed = rawJson.trim()
            val eventsArray = if (trimmed.startsWith("[")) {
                JSONArray(trimmed)
            } else {
                JSONObject(trimmed).optJSONArray("events") ?: JSONArray()
            }
            buildList {
                for (i in 0 until eventsArray.length()) {
                    val obj = eventsArray.optJSONObject(i) ?: continue
                    val id = obj.optString("id", "").trim()
                    val title = obj.optString("title", "").trim()
                    val endsAt = obj.optLong("endsAtEpochMs", 0L)
                    if (id.isEmpty() || title.isEmpty() || endsAt <= 0L) continue
                    val rewardsArray = obj.optJSONArray("rewards") ?: JSONArray()
                    val rewards = buildList {
                        for (j in 0 until rewardsArray.length()) {
                            val rObj = rewardsArray.optJSONObject(j) ?: continue
                            val rId = rObj.optString("id", "").trim()
                            val rTitle = rObj.optString("title", "").trim()
                            if (rId.isEmpty() || rTitle.isEmpty()) continue
                            add(
                                EventRewardItem(
                                    id = rId,
                                    title = rTitle,
                                    rewardType = EventRewardType.fromName(rObj.optString("rewardType", "")),
                                    baseWeaponId = rObj.optString("baseWeaponId", "").trim().ifEmpty { null },
                                    baseWeaponName = rObj.optString("baseWeaponName", "").trim().ifEmpty { null },
                                    weaponClass = rObj.optString("weaponClass", "").trim().ifEmpty { null },
                                    unlockCriteria = rObj.optString("unlockCriteria", "").trim(),
                                ),
                            )
                        }
                    }
                    add(
                        TrackedSeasonEvent(
                            id = id,
                            title = title,
                            type = TrackedEventType.fromName(obj.optString("type", "")),
                            endsAtEpochMs = endsAt,
                            rewards = rewards,
                            dataSource = EventDataSource.SIGNED_CATALOG,
                            seasonLabel = obj.optString("seasonLabel", "").trim(),
                        ),
                    )
                }
            }
        }.getOrDefault(emptyList())
    }
}

object OfflineSeedSeasonEvents {
    private const val HOUR_MS = 60L * 60L * 1000L
    private const val DAY_MS = 24L * HOUR_MS

    /**
     * Clearly marked offline seed entries grounded in Season 1 / Season 1 Reloaded catalog facts.
     * Used until the signed JSON catalog carries a dedicated `events` feed.
     */
    fun createSeedEvents(anchorNowMs: Long): List<TrackedSeasonEvent> = listOf(
        TrackedSeasonEvent(
            id = "seed-s1r-event-pass",
            title = "Season 1 Reloaded · Event Pass",
            type = TrackedEventType.LIMITED_EVENT,
            endsAtEpochMs = anchorNowMs + (34L * HOUR_MS) + (20L * 60L * 1000L),
            dataSource = EventDataSource.OFFLINE_SEED,
            seasonLabel = "Season 1 Reloaded",
            rewards = listOf(
                EventRewardItem(
                    id = "seed-rew-jak-barrage",
                    title = "JAK Barrage",
                    rewardType = EventRewardType.APEX_CONVERSION,
                    baseWeaponId = "jak-12",
                    baseWeaponName = "JAK 12",
                    weaponClass = "Shotgun",
                    unlockCriteria = "Event Pass · In-Season Milestone",
                ),
                EventRewardItem(
                    id = "seed-rew-m16-burst",
                    title = "M16 Burst",
                    rewardType = EventRewardType.APEX_CONVERSION,
                    baseWeaponId = "m4",
                    baseWeaponName = "M4",
                    weaponClass = "AR",
                    unlockCriteria = "Event Pass · Mastery Tier",
                ),
                EventRewardItem(
                    id = "seed-rew-patriot-breacher",
                    title = "Breacher Spec",
                    rewardType = EventRewardType.WEAPON_BLUEPRINT,
                    baseWeaponId = "patriot-xmr",
                    baseWeaponName = "Patriot XMR",
                    weaponClass = "AR",
                    unlockCriteria = "Event Pass · Sector Completion",
                ),
            ),
        ),
        TrackedSeasonEvent(
            id = "seed-s1-battle-pass",
            title = "Season 1 Battle Pass",
            type = TrackedEventType.BATTLE_PASS,
            endsAtEpochMs = anchorNowMs + (18L * DAY_MS) + (6L * HOUR_MS),
            dataSource = EventDataSource.OFFLINE_SEED,
            seasonLabel = "Season 1",
            rewards = listOf(
                EventRewardItem(
                    id = "seed-rew-csg-crossfire",
                    title = "CSG Crossfire",
                    rewardType = EventRewardType.APEX_CONVERSION,
                    baseWeaponId = "csg-35",
                    baseWeaponName = "CSG-35",
                    weaponClass = "SMG",
                    unlockCriteria = "Battle Pass · Sector Unlock",
                ),
                EventRewardItem(
                    id = "seed-rew-ppsh-demolition",
                    title = "Demolition Core",
                    rewardType = EventRewardType.WEAPON_BLUEPRINT,
                    baseWeaponId = "ppsh-41",
                    baseWeaponName = "PPSh-41",
                    weaponClass = "SMG",
                    unlockCriteria = "Battle Pass · HVT Tier",
                ),
                EventRewardItem(
                    id = "seed-rew-s1-camo",
                    title = "Obsidian Carbon",
                    rewardType = EventRewardType.CAMO,
                    unlockCriteria = "Battle Pass · Bonus Sector",
                ),
            ),
        ),
        TrackedSeasonEvent(
            id = "seed-s1-weekly-challenges",
            title = "Weekly Ops · Rebirth & Hajin",
            type = TrackedEventType.WEEKLY_CHALLENGE,
            endsAtEpochMs = anchorNowMs + (4L * DAY_MS) + (12L * HOUR_MS),
            dataSource = EventDataSource.OFFLINE_SEED,
            seasonLabel = "Season 1 Reloaded",
            rewards = listOf(
                EventRewardItem(
                    id = "seed-rew-hyeon-auto",
                    title = "Hyeon Auto",
                    rewardType = EventRewardType.APEX_CONVERSION,
                    baseWeaponId = "hyeon-burst",
                    baseWeaponName = "Hyeon Burst",
                    weaponClass = "AR",
                    unlockCriteria = "5 Weekly Challenges completed",
                ),
                EventRewardItem(
                    id = "seed-rew-kastov-545",
                    title = "Kastov 545",
                    rewardType = EventRewardType.APEX_CONVERSION,
                    baseWeaponId = "kastov-762",
                    baseWeaponName = "Kastov 762",
                    weaponClass = "AR",
                    unlockCriteria = "Weekly Armory Challenge",
                ),
                EventRewardItem(
                    id = "seed-rew-radar-charm",
                    title = "ZonePulse Signal Tag",
                    rewardType = EventRewardType.COSMETIC,
                    unlockCriteria = "3 Resurgence Top-5 Placements",
                ),
            ),
        ),
    )
}

class DefaultSeasonEventRepository(
    private val signedCatalogEventsFlow: Flow<List<TrackedSeasonEvent>?> = flowOf(null),
    nowProvider: () -> Long = System::currentTimeMillis,
) : SeasonEventRepository {

    private val anchorNowMs: Long = nowProvider()

    override fun observeEvents(): Flow<List<TrackedSeasonEvent>> =
        signedCatalogEventsFlow.map { catalogEvents ->
            catalogEvents ?: OfflineSeedSeasonEvents.createSeedEvents(anchorNowMs)
        }
}
