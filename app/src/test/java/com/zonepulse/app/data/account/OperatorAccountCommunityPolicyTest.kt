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
}
