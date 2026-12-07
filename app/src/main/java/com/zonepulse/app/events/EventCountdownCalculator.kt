package com.zonepulse.app.events

import kotlin.math.roundToInt

enum class EventCountdownStatus {
    ACTIVE,
    ENDING_SOON,
    EXPIRED,
}

data class EventCountdownResult(
    val status: EventCountdownStatus,
    val remainingMs: Long,
    val days: Long,
    val hours: Long,
    val minutes: Long,
    val compactLabelDe: String,
    val compactLabelEn: String,
) {
    fun compactLabel(isGerman: Boolean): String =
        if (isGerman) compactLabelDe else compactLabelEn
}

data class EventProgressResult(
    val completedCount: Int,
    val totalCount: Int,
    val fraction: Float,
    val percent: Int,
)

/**
 * Deterministic countdown & progress calculator for Battle Pass and time-limited events.
 */
object EventCountdownCalculator {
    const val ENDING_SOON_THRESHOLD_MS = 48L * 60L * 60L * 1000L
    private const val MINUTE_MS = 60L * 1000L
    private const val HOUR_MS = 60L * MINUTE_MS
    private const val DAY_MS = 24L * HOUR_MS

    fun evaluate(
        endsAtEpochMs: Long,
        nowEpochMs: Long,
    ): EventCountdownResult {
        val rawRemaining = endsAtEpochMs - nowEpochMs
        if (rawRemaining <= 0L) {
            return EventCountdownResult(
                status = EventCountdownStatus.EXPIRED,
                remainingMs = 0L,
                days = 0L,
                hours = 0L,
                minutes = 0L,
                compactLabelDe = "ABGELAUFEN",
                compactLabelEn = "EXPIRED",
            )
        }

        val status = if (rawRemaining <= ENDING_SOON_THRESHOLD_MS) {
            EventCountdownStatus.ENDING_SOON
        } else {
            EventCountdownStatus.ACTIVE
        }

        val days = rawRemaining / DAY_MS
        val hours = (rawRemaining % DAY_MS) / HOUR_MS
        val minutes = (rawRemaining % HOUR_MS) / MINUTE_MS

        val compactDe = if (days > 0L) {
            "${days}T ${hours}S"
        } else {
            "${hours}S ${minutes}M"
        }
        val compactEn = if (days > 0L) {
            "${days}D ${hours}H"
        } else {
            "${hours}H ${minutes}M"
        }

        return EventCountdownResult(
            status = status,
            remainingMs = rawRemaining,
            days = days,
            hours = hours,
            minutes = minutes,
            compactLabelDe = compactDe,
            compactLabelEn = compactEn,
        )
    }

    fun calculateProgress(
        rewards: List<EventRewardItem>,
        claimedRewardIds: Set<String>,
    ): EventProgressResult {
        if (rewards.isEmpty()) {
            return EventProgressResult(
                completedCount = 0,
                totalCount = 0,
                fraction = 0f,
                percent = 0,
            )
        }
        val completed = rewards.count { it.id in claimedRewardIds }
        val total = rewards.size
        val fraction = (completed.toFloat() / total.toFloat()).coerceIn(0f, 1f)
        val percent = ((completed * 100.0) / total).roundToInt().coerceIn(0, 100)
        return EventProgressResult(
            completedCount = completed,
            totalCount = total,
            fraction = fraction,
            percent = percent,
        )
    }

    fun selectMostUrgentEvent(
        events: List<TrackedSeasonEvent>,
        nowEpochMs: Long,
    ): TrackedSeasonEvent? =
        events
            .asSequence()
            .map { it to evaluate(it.endsAtEpochMs, nowEpochMs) }
            .filter { (_, countdown) -> countdown.status != EventCountdownStatus.EXPIRED }
            .minByOrNull { (_, countdown) -> countdown.remainingMs }
            ?.first
}
