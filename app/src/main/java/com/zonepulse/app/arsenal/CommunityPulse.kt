package com.zonepulse.app.arsenal

import kotlin.math.roundToInt

data class CommunityPulseAggregate(
    val remoteLikes: Int = 0,
    val remoteDislikes: Int = 0,
)

data class CommunityPulseStatus(
    val likes: Int,
    val dislikes: Int,
    val totalVotes: Int,
    val approvalPercent: Int?,
    val userVote: Int,
) {
    val hasVotes: Boolean
        get() = totalVotes > 0

    val isLikedByUser: Boolean
        get() = userVote == CommunityPulse.VOTE_LIKE

    val isDislikedByUser: Boolean
        get() = userVote == CommunityPulse.VOTE_DISLIKE
}

/**
 * Computes community pulse sentiment (likes/dislikes + approval percentage) strictly from
 * real local user votes and optional real remote aggregates. Never fabricates fake votes and
 * never feeds into objective [MetaScoreResult] calculations.
 */
object CommunityPulse {
    const val VOTE_LIKE = 1
    const val VOTE_DISLIKE = -1
    const val VOTE_NEUTRAL = 0

    fun normalizeVote(rawVote: Int): Int = when {
        rawVote > 0 -> VOTE_LIKE
        rawVote < 0 -> VOTE_DISLIKE
        else -> VOTE_NEUTRAL
    }

    fun nextVoteOnTap(currentVote: Int, clickedVote: Int): Int {
        val normalizedCurrent = normalizeVote(currentVote)
        val normalizedClicked = normalizeVote(clickedVote)
        if (normalizedClicked == VOTE_NEUTRAL) return VOTE_NEUTRAL
        return if (normalizedCurrent == normalizedClicked) VOTE_NEUTRAL else normalizedClicked
    }

    fun evaluate(
        weaponId: String,
        userVotes: Map<String, Int>,
        remoteAggregate: CommunityPulseAggregate? = null,
    ): CommunityPulseStatus {
        val cleanId = weaponId.trim()
        val userVote = if (cleanId.isEmpty()) {
            VOTE_NEUTRAL
        } else {
            normalizeVote(userVotes[cleanId] ?: VOTE_NEUTRAL)
        }
        val baseLikes = (remoteAggregate?.remoteLikes ?: 0).coerceAtLeast(0)
        val baseDislikes = (remoteAggregate?.remoteDislikes ?: 0).coerceAtLeast(0)
        val likes = baseLikes + if (userVote == VOTE_LIKE) 1 else 0
        val dislikes = baseDislikes + if (userVote == VOTE_DISLIKE) 1 else 0
        val totalVotes = likes + dislikes
        val approvalPercent = if (totalVotes > 0) {
            ((likes * 100.0) / totalVotes).roundToInt().coerceIn(0, 100)
        } else {
            null
        }
        return CommunityPulseStatus(
            likes = likes,
            dislikes = dislikes,
            totalVotes = totalVotes,
            approvalPercent = approvalPercent,
            userVote = userVote,
        )
    }
}
