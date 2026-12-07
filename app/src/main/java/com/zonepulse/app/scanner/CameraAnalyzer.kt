package com.zonepulse.app.scanner

import android.os.SystemClock
import androidx.camera.core.ExperimentalGetImage
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.TextRecognizer
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import java.io.Closeable
import java.util.concurrent.atomic.AtomicBoolean

data class OcrScanSample(
    val literalText: String,
    val focusedLiteralText: String = literalText,
    val timestampMs: Long,
    val hadError: Boolean,
)

internal data class OcrBlockBox(
    val text: String,
    val left: Float,
    val top: Float,
    val centerX: Float,
    val centerY: Float,
    val hasBounds: Boolean = true,
)

internal fun buildFilteredOcrText(
    blocks: List<OcrBlockBox>,
    focusOnly: Boolean,
): String {
    val keptBlocks = blocks
        .filter { block ->
            if (!focusOnly || !block.hasBounds) {
                true
            } else {
                block.centerX in FOCUS_MIN_X..FOCUS_MAX_X &&
                    block.centerY in FOCUS_MIN_Y..FOCUS_MAX_Y
            }
        }
        .sortedWith(
            compareBy<OcrBlockBox> { (it.top * ROW_BUCKET_DIVISOR).toInt() }
                .thenBy { it.left },
        )

    return keptBlocks
        .mapNotNull { block ->
            val cleanedLines = block.text
                .lineSequence()
                .map { it.trim() }
                .filter { line ->
                    line.any { ch -> ch.isLetterOrDigit() } &&
                        (line.length >= 2 || line[0].isDigit())
                }
                .toList()
            if (cleanedLines.isEmpty()) null else cleanedLines.joinToString("\n")
        }
        .joinToString("\n")
        .trim()
}

private const val FOCUS_MIN_X = 0.12f
private const val FOCUS_MAX_X = 0.88f
private const val FOCUS_MIN_Y = 0.14f
private const val FOCUS_MAX_Y = 0.86f
private const val ROW_BUCKET_DIVISOR = 20f

/**
 * Throttled CameraX [ImageAnalysis.Analyzer] backed by bundled ML Kit Latin OCR.
 *
 * Guarantees:
 * - Processes at most 2 frames per second ([MIN_ANALYSIS_INTERVAL_MS])
 * - Drops overlapping frames while an analysis task is in flight
 * - Always closes [ImageProxy] across every early-return, success, and failure path
 * - Surfaces literal recognized text only (never synthesizes POIs, maps, or codes)
 */
internal class CameraAnalyzer(
    private val onSample: (OcrScanSample) -> Unit,
) : ImageAnalysis.Analyzer, Closeable {

    private val recognizer: TextRecognizer =
        TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)

    private val closed = AtomicBoolean(false)
    private val inFlight = AtomicBoolean(false)

    @Volatile
    private var lastAnalysisElapsedMs: Long = 0L

    @androidx.annotation.OptIn(markerClass = [ExperimentalGetImage::class])
    override fun analyze(imageProxy: ImageProxy) {
        var handedOffToMlKit = false
        try {
            if (closed.get()) return

            val nowElapsed = SystemClock.elapsedRealtime()
            if (lastAnalysisElapsedMs > 0L && nowElapsed - lastAnalysisElapsedMs < MIN_ANALYSIS_INTERVAL_MS) {
                return
            }

            if (!inFlight.compareAndSet(false, true)) {
                return
            }

            val mediaImage = imageProxy.image
            if (mediaImage == null) {
                inFlight.set(false)
                return
            }

            lastAnalysisElapsedMs = nowElapsed
            val rotationDegrees = imageProxy.imageInfo.rotationDegrees
            val inputImage = InputImage.fromMediaImage(
                mediaImage,
                rotationDegrees,
            )
            val uprightWidth = (if (rotationDegrees % 180 != 0) inputImage.height else inputImage.width)
                .coerceAtLeast(1)
                .toFloat()
            val uprightHeight = (if (rotationDegrees % 180 != 0) inputImage.width else inputImage.height)
                .coerceAtLeast(1)
                .toFloat()

            val task = recognizer.process(inputImage)
            handedOffToMlKit = true

            task
                .addOnSuccessListener { visionText ->
                    if (!closed.get()) {
                        val blockBoxes = visionText.textBlocks.map { block ->
                            val box = block.boundingBox
                            if (box == null) {
                                OcrBlockBox(
                                    text = block.text,
                                    left = 0f,
                                    top = 0f,
                                    centerX = 0.5f,
                                    centerY = 0.5f,
                                    hasBounds = false,
                                )
                            } else {
                                OcrBlockBox(
                                    text = block.text,
                                    left = (box.left / uprightWidth).coerceIn(0f, 1f),
                                    top = (box.top / uprightHeight).coerceIn(0f, 1f),
                                    centerX = (box.exactCenterX() / uprightWidth).coerceIn(0f, 1f),
                                    centerY = (box.exactCenterY() / uprightHeight).coerceIn(0f, 1f),
                                    hasBounds = true,
                                )
                            }
                        }
                        val fullLiteral = buildFilteredOcrText(blockBoxes, focusOnly = false)
                        val focusedLiteral = buildFilteredOcrText(blockBoxes, focusOnly = true)
                        onSample(
                            OcrScanSample(
                                literalText = fullLiteral,
                                focusedLiteralText = focusedLiteral,
                                timestampMs = System.currentTimeMillis(),
                                hadError = false,
                            ),
                        )
                    }
                }
                .addOnFailureListener {
                    if (!closed.get()) {
                        onSample(
                            OcrScanSample(
                                literalText = "",
                                timestampMs = System.currentTimeMillis(),
                                hadError = true,
                            ),
                        )
                    }
                }
                .addOnCompleteListener {
                    inFlight.set(false)
                    runCatching { imageProxy.close() }
                }
        } catch (_: Throwable) {
            if (!handedOffToMlKit) {
                inFlight.set(false)
                if (!closed.get()) {
                    onSample(
                        OcrScanSample(
                            literalText = "",
                            timestampMs = System.currentTimeMillis(),
                            hadError = true,
                        ),
                    )
                }
            }
        } finally {
            if (!handedOffToMlKit) {
                runCatching { imageProxy.close() }
            }
        }
    }

    override fun close() {
        if (!closed.compareAndSet(false, true)) return
        inFlight.set(false)
        runCatching { recognizer.close() }
    }

    private companion object {
        const val MIN_ANALYSIS_INTERVAL_MS = 500L // Max 2 analyses per second
    }
}
