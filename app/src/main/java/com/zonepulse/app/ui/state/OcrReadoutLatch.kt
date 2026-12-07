package com.zonepulse.app.ui.state

/** Keeps one literal OCR candidate visible while the live camera continues scanning. */
data class OcrReadoutLatch(
    private val frozen: OcrCandidateState? = null,
) {
    val isFrozen: Boolean
        get() = frozen != null

    fun displayed(live: OcrCandidateState): OcrCandidateState = frozen ?: live

    fun toggle(live: OcrCandidateState): OcrReadoutLatch {
        if (isFrozen) return OcrReadoutLatch()
        if (live.literalText.isNullOrBlank() || live.hadError) return this
        return OcrReadoutLatch(live.copy())
    }
}
