package com.zonepulse.app.ui.state

import java.util.Locale

/** Confirms literal OCR text only after matching consecutive camera samples. */
internal class OcrTextStabilizer(
    private val requiredMatches: Int = 2,
) {
    private var candidateKey: String? = null
    private var consecutiveMatches = 0

    init {
        require(requiredMatches >= 2)
    }

    fun accept(text: String, updatedAtLabel: String): OcrCandidateState {
        val visibleText = text.trim()
        if (visibleText.isEmpty()) {
            reset()
            return OcrCandidateState(
                updatedAtLabel = updatedAtLabel,
                hasCompletedSample = true,
            )
        }

        val normalized = visibleText
            .replace(WHITESPACE, " ")
            .lowercase(Locale.ROOT)
        if (normalized == candidateKey) {
            consecutiveMatches += 1
        } else {
            candidateKey = normalized
            consecutiveMatches = 1
        }

        return OcrCandidateState(
            literalText = visibleText.takeIf { consecutiveMatches >= requiredMatches },
            updatedAtLabel = updatedAtLabel,
            hasCompletedSample = true,
            isStabilizing = consecutiveMatches < requiredMatches,
        )
    }

    fun failed(updatedAtLabel: String): OcrCandidateState {
        reset()
        return OcrCandidateState(
            updatedAtLabel = updatedAtLabel,
            hadError = true,
            hasCompletedSample = true,
        )
    }

    fun reset() {
        candidateKey = null
        consecutiveMatches = 0
    }

    private companion object {
        val WHITESPACE = Regex("\\s+")
    }
}
