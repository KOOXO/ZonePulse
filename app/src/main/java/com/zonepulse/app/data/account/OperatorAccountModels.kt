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
}
