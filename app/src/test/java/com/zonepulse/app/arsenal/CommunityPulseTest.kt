package com.zonepulse.app.arsenal

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CommunityPulseTest {

    @Test
    fun evaluateWithNoVotesReturnsEmptyStatusWithoutFakeVotes() {
        val status = CommunityPulse.evaluate(
            weaponId = "axion",
            userVotes = emptyMap(),
            remoteAggregate = null,
        )

        assertEquals(0, status.likes)
        assertEquals(0, status.dislikes)
        assertEquals(0, status.totalVotes)
        assertNull(status.approvalPercent)
        assertEquals(CommunityPulse.VOTE_NEUTRAL, status.userVote)
        assertFalse(status.hasVotes)
        assertFalse(status.isLikedByUser)
        assertFalse(status.isDislikedByUser)
    }

    @Test
    fun nextVoteOnTapTogglesBetweenLikeDislikeAndNeutral() {
        val liked = CommunityPulse.nextVoteOnTap(
            currentVote = CommunityPulse.VOTE_NEUTRAL,
            clickedVote = CommunityPulse.VOTE_LIKE,
        )
        assertEquals(CommunityPulse.VOTE_LIKE, liked)

        val clearedAfterSecondLike = CommunityPulse.nextVoteOnTap(
            currentVote = liked,
            clickedVote = CommunityPulse.VOTE_LIKE,
        )
        assertEquals(CommunityPulse.VOTE_NEUTRAL, clearedAfterSecondLike)

        val switchedToDislike = CommunityPulse.nextVoteOnTap(
            currentVote = CommunityPulse.VOTE_LIKE,
            clickedVote = CommunityPulse.VOTE_DISLIKE,
        )
        assertEquals(CommunityPulse.VOTE_DISLIKE, switchedToDislike)

        val clearedAfterSecondDislike = CommunityPulse.nextVoteOnTap(
            currentVote = switchedToDislike,
            clickedVote = CommunityPulse.VOTE_DISLIKE,
        )
        assertEquals(CommunityPulse.VOTE_NEUTRAL, clearedAfterSecondDislike)
    }

    @Test
    fun evaluateComputesApprovalPercentageFromLocalAndRemoteVotes() {
        val localLikeOnly = CommunityPulse.evaluate(
            weaponId = "axion",
            userVotes = mapOf("axion" to CommunityPulse.VOTE_LIKE),
        )
        assertEquals(1, localLikeOnly.likes)
        assertEquals(0, localLikeOnly.dislikes)
        assertEquals(1, localLikeOnly.totalVotes)
        assertEquals(100, localLikeOnly.approvalPercent)
        assertTrue(localLikeOnly.isLikedByUser)

        val localDislikeOnly = CommunityPulse.evaluate(
            weaponId = "axion",
            userVotes = mapOf("axion" to CommunityPulse.VOTE_DISLIKE),
        )
        assertEquals(0, localDislikeOnly.likes)
        assertEquals(1, localDislikeOnly.dislikes)
        assertEquals(1, localDislikeOnly.totalVotes)
        assertEquals(0, localDislikeOnly.approvalPercent)
        assertTrue(localDislikeOnly.isDislikedByUser)

        val combined = CommunityPulse.evaluate(
            weaponId = "axion",
            userVotes = mapOf("axion" to CommunityPulse.VOTE_LIKE),
            remoteAggregate = CommunityPulseAggregate(remoteLikes = 2, remoteDislikes = 1),
        )
        assertEquals(3, combined.likes)
        assertEquals(1, combined.dislikes)
        assertEquals(4, combined.totalVotes)
        assertEquals(75, combined.approvalPercent)
    }

    @Test
    fun evaluateClampsNegativeRemoteCountsAndIgnoresBlankWeaponId() {
        val status = CommunityPulse.evaluate(
            weaponId = "   ",
            userVotes = mapOf("" to CommunityPulse.VOTE_LIKE),
            remoteAggregate = CommunityPulseAggregate(remoteLikes = -5, remoteDislikes = -2),
        )

        assertEquals(0, status.likes)
        assertEquals(0, status.dislikes)
        assertEquals(0, status.totalVotes)
        assertNull(status.approvalPercent)
        assertEquals(CommunityPulse.VOTE_NEUTRAL, status.userVote)
    }
}
