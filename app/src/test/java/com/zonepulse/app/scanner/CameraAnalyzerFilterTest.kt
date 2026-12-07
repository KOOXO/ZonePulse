package com.zonepulse.app.scanner

import org.junit.Assert.assertEquals
import org.junit.Test

class CameraAnalyzerFilterTest {
    @Test
    fun focusFilterExcludesEdgeClutterWhileFullFrameKeepsAll() {
        val blocks = listOf(
            OcrBlockBox(text = "120 FPS", left = 0.02f, top = 0.03f, centerX = 0.05f, centerY = 0.05f),
            OcrBlockBox(text = "VERDANSK", left = 0.35f, top = 0.45f, centerX = 0.50f, centerY = 0.48f),
            OcrBlockBox(text = "TV MENU", left = 0.90f, top = 0.90f, centerX = 0.95f, centerY = 0.95f),
        )

        assertEquals("VERDANSK", buildFilteredOcrText(blocks, focusOnly = true))
        assertEquals("120 FPS\nVERDANSK\nTV MENU", buildFilteredOcrText(blocks, focusOnly = false))
    }

    @Test
    fun cleansPunctuationAndStraySingleCharNoiseWithoutAlteringRealTokens() {
        val blocks = listOf(
            OcrBlockBox(text = "...\n|\nI\n7\nCode: 1234", left = 0.4f, top = 0.4f, centerX = 0.5f, centerY = 0.5f),
        )

        assertEquals("7\nCode: 1234", buildFilteredOcrText(blocks, focusOnly = true))
    }

    @Test
    fun sortsSameRowBlocksDeterministicallyLeftToRight() {
        val blocks = listOf(
            OcrBlockBox(text = "SOLO", left = 0.65f, top = 0.41f, centerX = 0.70f, centerY = 0.42f),
            OcrBlockBox(text = "VERDANSK", left = 0.25f, top = 0.40f, centerX = 0.35f, centerY = 0.42f),
            OcrBlockBox(text = "SECTOR X01", left = 0.30f, top = 0.60f, centerX = 0.45f, centerY = 0.62f),
        )

        assertEquals("VERDANSK\nSOLO\nSECTOR X01", buildFilteredOcrText(blocks, focusOnly = true))
    }
}
