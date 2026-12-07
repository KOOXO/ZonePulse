package com.zonepulse.app.arsenal

import kotlin.math.roundToInt

const val META_SCORE_VERSION = "v1"

enum class TrustLevel {
    A,
    B,
    C,
    NONE,
}

data class MetaScoreInputs(
    val damagePressure: Double?,
    val control: Double?,
    val handling: Double?,
    val magazineUptime: Double?,
    val roleFit: Double?,
)

data class MetaScoreScenario(
    val modeId: String,
    val patchVersion: String,
    val armorProfile: String,
    val testProtocol: String,
) {
    fun isComplete(): Boolean =
        modeId.isNotBlank() &&
            patchVersion.isNotBlank() &&
            armorProfile.isNotBlank() &&
            testProtocol.isNotBlank()
}

data class MetaScoreResult(
    val score: Int?,
    val scoreVersion: String = META_SCORE_VERSION,
    val trustLevel: TrustLevel = TrustLevel.NONE,
    val scenario: MetaScoreScenario? = null,
)

data class OneShotCondition(
    val hitZone: String,
    val maxRangeMeters: Double,
    val armorProfile: String,
    val modeId: String,
    val requiredAttachment: String,
    val patchVersion: String,
    val sourceUrl: String,
)

fun OneShotCondition?.isVerified(): Boolean {
    if (this == null) return false
    return hitZone.isNotBlank() &&
        maxRangeMeters.isFinite() &&
        maxRangeMeters > 0.0 &&
        armorProfile.isNotBlank() &&
        modeId.isNotBlank() &&
        requiredAttachment.isNotBlank() &&
        patchVersion.isNotBlank() &&
        sourceUrl.isNotBlank()
}

fun calculateMetaScore(inputs: MetaScoreInputs): Int? {
    val factors = listOf(
        inputs.damagePressure to 0.35,
        inputs.control to 0.25,
        inputs.handling to 0.20,
        inputs.magazineUptime to 0.15,
        inputs.roleFit to 0.05,
    )
    if (factors.any { (value, _) -> value == null || !value.isFinite() || value !in 0.0..100.0 }) {
        return null
    }
    // Use conventional rounding without ever scoring incomplete measurement sets.
    return factors.sumOf { (value, weight) -> value!! * weight }.roundToInt().coerceIn(0, 100)
}

fun evaluateMetaScore(
    inputs: MetaScoreInputs,
    trustLevel: TrustLevel,
    scenario: MetaScoreScenario?,
): MetaScoreResult {
    if (trustLevel == TrustLevel.NONE || scenario == null || !scenario.isComplete()) {
        return MetaScoreResult(
            score = null,
            scoreVersion = META_SCORE_VERSION,
            trustLevel = TrustLevel.NONE,
            scenario = scenario,
        )
    }
    val score = calculateMetaScore(inputs)
        ?: return MetaScoreResult(
            score = null,
            scoreVersion = META_SCORE_VERSION,
            trustLevel = TrustLevel.NONE,
            scenario = scenario,
        )
    return MetaScoreResult(
        score = score,
        scoreVersion = META_SCORE_VERSION,
        trustLevel = trustLevel,
        scenario = scenario,
    )
}

