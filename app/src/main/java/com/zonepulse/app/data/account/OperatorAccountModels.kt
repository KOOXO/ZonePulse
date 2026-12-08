package com.zonepulse.app.data.account

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import java.util.Locale

@Serializable
data class OperatorProfile(
    val id: String,
    @SerialName("operator_name") val operatorName: String,
    @SerialName("avatar_id") val avatarId: String,
)

data class OperatorAccountSession(
    val userId: String,
    val email: String,
    val emailVerified: Boolean,
    val isAnonymous: Boolean,
)

data class OperatorNameValidation(
    val normalized: String?,
    val error: OperatorNameError?,
)

enum class OperatorNameError {
    EMPTY,
    INVALID_FORMAT,
    RESERVED,
}

object OperatorNamePolicy {
    private val reservedNames = setOf(
        "admin",
        "administrator",
        "moderator",
        "mod",
        "official",
        "support",
        "system",
        "zonepulse",
    )

    fun validate(value: String): OperatorNameValidation {
        val normalized = value.trim().lowercase(Locale.ROOT)
        if (normalized.isEmpty()) {
            return OperatorNameValidation(null, OperatorNameError.EMPTY)
        }
        if (!normalized.matches(Regex("[a-z0-9_]{3,20}"))) {
            return OperatorNameValidation(null, OperatorNameError.INVALID_FORMAT)
        }
        if (normalized in reservedNames) {
            return OperatorNameValidation(null, OperatorNameError.RESERVED)
        }
        return OperatorNameValidation(normalized, null)
    }
}

enum class OperatorAvatar(val id: String, val label: String) {
    SIGNAL("signal", "Signal"),
    RECON("recon", "Recon"),
    MEDIC("medic", "Medic"),
    BREACH("breach", "Breach"),
    ;

    companion object {
        fun fromId(id: String?): OperatorAvatar =
            entries.firstOrNull { it.id.equals(id?.trim(), ignoreCase = true) } ?: SIGNAL
    }
}

@Serializable
data class CommunityReviewRecord(
    val id: String,
    @SerialName("user_id") val userId: String,
    @SerialName("content_type") val contentType: String,
    @SerialName("content_id") val contentId: String,
    val rating: Int? = null,
    val comment: String? = null,
    val status: String = "PENDING",
    @SerialName("created_at") val createdAt: String = "",
    @SerialName("updated_at") val updatedAt: String = "",
)

data class CommunityReview(
    val id: String,
    val userId: String,
    val contentType: String,
    val contentId: String,
    val rating: Int? = null,
    val comment: String? = null,
    val status: String = "PENDING",
    val createdAt: String = "",
    val updatedAt: String = "",
    val operatorName: String? = null,
    val avatarId: String? = null,
)

enum class OperatorPlaystyleTag(
    val id: String,
    val isInputMethod: Boolean = false,
) {
    CONTROLLER("controller", isInputMethod = true),
    MNK("mnk", isInputMethod = true),
    AGGRESSIVE("aggressive"),
    LONG_RANGE("long_range"),
    DMZ_SOLO("dmz_solo"),
    ;

    companion object {
        fun fromId(id: String?): OperatorPlaystyleTag? =
            entries.firstOrNull { it.id.equals(id?.trim(), ignoreCase = true) }
    }
}

data class OperatorProfileStats(
    val fieldReportsCount: Int = 0,
    val customLoadoutsCount: Int = 0,
    val tacticalPinsCount: Int = 0,
)

enum class OperatorBadgeId {
    FIRST_FIELD_REPORT,
    FIELD_REPORTER,
    LOADOUT_TINKERER,
    ARMORY_ARCHITECT,
    TACTICAL_SCOUT,
    ALL_ROUNDER,
}

fun evaluateOperatorBadges(stats: OperatorProfileStats): List<OperatorBadgeId> = buildList {
    if (stats.fieldReportsCount >= 1) add(OperatorBadgeId.FIRST_FIELD_REPORT)
    if (stats.fieldReportsCount >= 3) add(OperatorBadgeId.FIELD_REPORTER)
    if (stats.customLoadoutsCount >= 1) add(OperatorBadgeId.LOADOUT_TINKERER)
    if (stats.customLoadoutsCount >= 3) add(OperatorBadgeId.ARMORY_ARCHITECT)
    if (stats.tacticalPinsCount >= 1) add(OperatorBadgeId.TACTICAL_SCOUT)
    if (stats.fieldReportsCount >= 1 && stats.customLoadoutsCount >= 1 && stats.tacticalPinsCount >= 1) {
        add(OperatorBadgeId.ALL_ROUNDER)
    }
}

