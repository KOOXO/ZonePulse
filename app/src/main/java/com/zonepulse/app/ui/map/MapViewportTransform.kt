package com.zonepulse.app.ui.map

import androidx.compose.runtime.Immutable
import com.zonepulse.app.data.knowledge.GeometryValidator
import com.zonepulse.app.data.knowledge.NormalizedPoint
import com.zonepulse.app.data.map.NormalizedContentBounds

data class CanvasPoint(
    val x: Float,
    val y: Float,
)

/**
 * Pure Kotlin viewport coordinate transformation between continuous normalized map coordinates
 * [0.0, 1.0]² (within [contentBounds]) and canvas pixel coordinates under zoom and pan.
 *
 * Shared as a single instance across grid lines, vector layers, zones, measurement overlays,
 * tap hit-testing, and POI markers so all layers remain strictly aligned.
 */
@Immutable
class MapViewportTransform(
    val canvasWidth: Float,
    val canvasHeight: Float,
    val zoomScale: Float = 1f,
    val panOffsetX: Float = 0f,
    val panOffsetY: Float = 0f,
    val contentBounds: NormalizedContentBounds = NormalizedContentBounds.FULL,
) {
    val isValid: Boolean
        get() = canvasWidth.isFinite() &&
            canvasHeight.isFinite() &&
            zoomScale.isFinite() &&
            panOffsetX.isFinite() &&
            panOffsetY.isFinite() &&
            canvasWidth > 0f &&
            canvasHeight > 0f &&
            zoomScale > 0f

    fun normalizedToCanvas(normalizedX: Double, normalizedY: Double): CanvasPoint? {
        if (!isValid || !normalizedX.isFinite() || !normalizedY.isFinite()) return null
        val halfW = canvasWidth.toDouble() / 2.0
        val halfH = canvasHeight.toDouble() / 2.0
        val contentX = (contentBounds.left + normalizedX * contentBounds.width) * canvasWidth.toDouble()
        val contentY = (contentBounds.top + normalizedY * contentBounds.height) * canvasHeight.toDouble()
        val screenX = halfW + (contentX - halfW) * zoomScale.toDouble() + panOffsetX.toDouble()
        val screenY = halfH + (contentY - halfH) * zoomScale.toDouble() + panOffsetY.toDouble()
        val resultX = screenX.toFloat()
        val resultY = screenY.toFloat()
        return if (resultX.isFinite() && resultY.isFinite()) CanvasPoint(resultX, resultY) else null
    }

    fun normalizedToCanvas(point: NormalizedPoint): CanvasPoint? =
        normalizedToCanvas(point.x, point.y)

    fun canvasToNormalized(canvasX: Float, canvasY: Float): NormalizedPoint? {
        if (!isValid || !canvasX.isFinite() || !canvasY.isFinite()) return null
        val halfW = canvasWidth.toDouble() / 2.0
        val halfH = canvasHeight.toDouble() / 2.0
        val unzoomedX = ((canvasX.toDouble() - panOffsetX.toDouble() - halfW) / zoomScale.toDouble()) + halfW
        val unzoomedY = ((canvasY.toDouble() - panOffsetY.toDouble() - halfH) / zoomScale.toDouble()) + halfH
        val canvasNormX = unzoomedX / canvasWidth.toDouble()
        val canvasNormY = unzoomedY / canvasHeight.toDouble()
        val normX = (canvasNormX - contentBounds.left) / contentBounds.width
        val normY = (canvasNormY - contentBounds.top) / contentBounds.height
        return if (GeometryValidator.validatePoiCoordinates(normX, normY).isValid) {
            NormalizedPoint(normX, normY)
        } else {
            null
        }
    }

    fun clampPan(rawPanX: Float, rawPanY: Float): CanvasPoint {
        if (!canvasWidth.isFinite() || !canvasHeight.isFinite() || !zoomScale.isFinite() ||
            canvasWidth <= 0f || canvasHeight <= 0f || zoomScale <= 1f
        ) {
            return CanvasPoint(0f, 0f)
        }
        val maxX = (canvasWidth * (zoomScale - 1f)) / 2f
        val maxY = (canvasHeight * (zoomScale - 1f)) / 2f
        val safeX = if (rawPanX.isFinite()) rawPanX.coerceIn(-maxX, maxX) else 0f
        val safeY = if (rawPanY.isFinite()) rawPanY.coerceIn(-maxY, maxY) else 0f
        return CanvasPoint(safeX, safeY)
    }

    companion object {
        const val MIN_ZOOM = 1f
        const val MAX_ZOOM = 8f
    }
}
