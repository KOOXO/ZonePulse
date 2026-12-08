package com.zonepulse.app.data.account

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Validates business logic, DTO attributes and content constraints for anonymous-first community reviews.
 */
class OperatorAccountCommunityPolicyTest {

    data class ValidationResult(val isValid: Boolean, val errorMessage: String? = null)

    private fun validateReviewInput(
        contentType: String,
        contentId: String,
        rating: Int?,
        comment: String?
    ): ValidationResult {
        if (contentType !in setOf("WEAPON", "BUILD", "LOADOUT")) {
            return ValidationResult(false, "Unsupported review target")
        }
        val cleanContentId = contentId.trim()
        if (cleanContentId.isEmpty() || cleanContentId.length > 160) {
            return ValidationResult(false, "Review target id is invalid")
        }
        if (rating != null && rating !in 1..5) {
            return ValidationResult(false, "Rating must be between 1 and 5")
        }
        val cleanComment = comment?.trim()?.ifEmpty { null }
        if (cleanComment != null && cleanComment.length > 2000) {
            return ValidationResult(false, "Comment length is invalid")
        }
        return ValidationResult(true)
    }

    private fun validateReportCategory(category: String): ValidationResult {
        val validCategories = setOf(
            "ABUSE", "HARASSMENT", "THREATS", "HATE", "SPAM", "PERSONAL_ATTACK", "OTHER"
        )
        if (category.trim().uppercase() !in validCategories) {
            return ValidationResult(false, "Invalid report category")
        }
        return ValidationResult(true)
    }

    private fun validateAppealStatement(statement: String): ValidationResult {
        val clean = statement.trim()
        if (clean.length !in 10..2000) {
            return ValidationResult(false, "Appeal statement must be between 10 and 2000 characters.")
        }
        return ValidationResult(true)
    }

    @Test
    fun testReviewInputValidationRules() {
        // Valid cases
        assertTrue(validateReviewInput("WEAPON", "stg-44", 5, "Great AR!").isValid)
        assertTrue(validateReviewInput("BUILD", "build-101", 1, null).isValid)

        // Invalid cases
        assertFalse(validateReviewInput("INVALID_TYPE", "stg-44", 5, null).isValid)
        assertFalse(validateReviewInput("WEAPON", "", 5, null).isValid)
        assertFalse(validateReviewInput("WEAPON", "stg-44", 0, null).isValid)
        assertFalse(validateReviewInput("WEAPON", "stg-44", 6, null).isValid)

        val longComment = "a".repeat(2001)
        assertFalse(validateReviewInput("WEAPON", "stg-44", 5, longComment).isValid)
    }

    @Test
    fun testReportCategoryValidationRules() {
        assertTrue(validateReportCategory("SPAM").isValid)
        assertTrue(validateReportCategory("harassment").isValid)
        assertFalse(validateReportCategory("INVALID_CATEGORY").isValid)
    }

    @Test
    fun testAppealStatementValidationRules() {
        assertFalse(validateAppealStatement("Short").isValid) // < 10 chars
        assertTrue(validateAppealStatement("This review was incorrectly removed.").isValid) // > 10 chars

        val tooLongAppeal = "x".repeat(2001)
        assertFalse(validateAppealStatement(tooLongAppeal).isValid)
    }

    @Test
    fun publishableBearerHeaderDetectionStripsOnlyPublishableKeys() {
        assertTrue(isPublishableBearerHeader("Bearer sb_publishable_abc123"))
        assertTrue(isPublishableBearerHeader("bearer   sb_publishable_abc123 "))
        assertFalse(isPublishableBearerHeader("Bearer eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9.payload.sig"))
        assertFalse(isPublishableBearerHeader(null))
        assertFalse(isPublishableBearerHeader(""))
    }

    @Test
    fun networkConnectivityFailureDetectsIoAndWrappedTimeoutExceptionsOnly() {
        assertTrue(isNetworkConnectivityFailure(java.net.UnknownHostException("offline")))
        assertTrue(isNetworkConnectivityFailure(IllegalStateException("wrapped", java.io.IOException("reset"))))
        assertFalse(isNetworkConnectivityFailure(IllegalArgumentException("Anonymous or verified account required")))
        assertFalse(isNetworkConnectivityFailure(IllegalStateException("Rate limit exceeded")))
    }

    @Test
    fun evaluateOperatorBadgesUnlocksExpectedMilestones() {
        assertTrue(evaluateOperatorBadges(OperatorProfileStats()).isEmpty())
        assertEquals(
            listOf(OperatorBadgeId.FIRST_FIELD_REPORT),
            evaluateOperatorBadges(OperatorProfileStats(fieldReportsCount = 1)),
        )
        assertEquals(
            listOf(
                OperatorBadgeId.FIRST_FIELD_REPORT,
                OperatorBadgeId.FIELD_REPORTER,
                OperatorBadgeId.LOADOUT_TINKERER,
                OperatorBadgeId.ARMORY_ARCHITECT,
                OperatorBadgeId.TACTICAL_SCOUT,
                OperatorBadgeId.ALL_ROUNDER,
            ),
            evaluateOperatorBadges(
                OperatorProfileStats(
                    fieldReportsCount = 3,
                    customLoadoutsCount = 3,
                    tacticalPinsCount = 2,
                ),
            ),
        )
    }
}
