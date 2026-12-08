package com.zonepulse.app.ui.map

import com.zonepulse.app.data.map.NormalizedContentBounds
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MapViewportTransformTest {

    @Test
    fun roundTripAcrossZoomLevelsAndPanOffsetsStaysWithinTolerance() {
        val tolerance = 1e-5
        val zoomLevels = listOf(1f, 1.5f, 2f, 4f, 6f, 8f)
        val canvasSizes = listOf(800f to 800f, 1080f to 720f, 640f to 960f)
        val normalizedPoints = listOf(
            0.0 to 0.0,
            0.208 to 0.356,
            0.5 to 0.5,
            0.72 to 0.31,
            0.999 to 0.999,
            1.0 to 1.0,
        )

        for ((width, height) in canvasSizes) {
            for (zoom in zoomLevels) {
                val baseTransform = MapViewportTransform(
                    canvasWidth = width,
                    canvasHeight = height,
                    zoomScale = zoom,
                )
                val panOffsets = listOf(
                    0f to 0f,
                    baseTransform.clampPan(-180f, 140f).let { it.x to it.y },
                    baseTransform.clampPan(420f, -310f).let { it.x to it.y },
                )

                for ((panX, panY) in panOffsets) {
                    val transform = MapViewportTransform(
                        canvasWidth = width,
                        canvasHeight = height,
                        zoomScale = zoom,
                        panOffsetX = panX,
                        panOffsetY = panY,
                    )
                    assertTrue(transform.isValid)

                    for ((nx, ny) in normalizedPoints) {
                        val canvasPoint = transform.normalizedToCanvas(nx, ny)!!
                        val roundTrip = transform.canvasToNormalized(canvasPoint.x, canvasPoint.y)
                        assertNotNull(
                            "Expected non-null roundTrip for ($nx, $ny) at zoom=$zoom pan=($panX, $panY) size=($width, $height)",
                            roundTrip,
                        )
                        assertEquals(nx, roundTrip!!.x, tolerance)
                        assertEquals(ny, roundTrip.y, tolerance)
                    }
                }
            }
        }
    }

    @Test
    fun contentBoundsMappingTranslatesAndRoundTripsAccurately() {
        val bounds = NormalizedContentBounds(
            left = 0.10,
            top = 0.15,
            right = 0.85,
            bottom = 0.90,
        )
        val unzoomed = MapViewportTransform(
            canvasWidth = 1000f,
            canvasHeight = 1000f,
            zoomScale = 1f,
            panOffsetX = 0f,
            panOffsetY = 0f,
            contentBounds = bounds,
        )

        val topLeft = unzoomed.normalizedToCanvas(0.0, 0.0)!!
        assertEquals(100f, topLeft.x, 1e-3f)
        assertEquals(150f, topLeft.y, 1e-3f)

        val bottomRight = unzoomed.normalizedToCanvas(1.0, 1.0)!!
        assertEquals(850f, bottomRight.x, 1e-3f)
        assertEquals(900f, bottomRight.y, 1e-3f)

        // Points inside the canvas margin but outside contentBounds must return null
        assertNull(unzoomed.canvasToNormalized(50f, 50f))
        assertNull(unzoomed.canvasToNormalized(920f, 950f))

        val tolerance = 1e-5
        for (zoom in listOf(1f, 2.5f, 5f, 8f)) {
            val zoomed = MapViewportTransform(
                canvasWidth = 1000f,
                canvasHeight = 800f,
                zoomScale = zoom,
                panOffsetX = -150f,
                panOffsetY = 120f,
                contentBounds = bounds,
            )
            for ((nx, ny) in listOf(0.0 to 0.0, 0.35 to 0.65, 1.0 to 1.0)) {
                val pt = zoomed.normalizedToCanvas(nx, ny)!!
                val back = zoomed.canvasToNormalized(pt.x, pt.y)
                assertNotNull("Expected valid point for ($nx, $ny) at zoom=$zoom", back)
                assertEquals(nx, back!!.x, tolerance)
                assertEquals(ny, back.y, tolerance)
            }
        }
    }

    @Test
    fun invalidDimensionsAndOutOfBoundsReturnNullAndClampPanResetsAtZoomOne() {
        val zeroSize = MapViewportTransform(canvasWidth = 0f, canvasHeight = 500f, zoomScale = 2f)
        assertFalse(zeroSize.isValid)
        assertNull(zeroSize.canvasToNormalized(100f, 100f))

        val zeroZoom = MapViewportTransform(canvasWidth = 500f, canvasHeight = 500f, zoomScale = 0f)
        assertFalse(zeroZoom.isValid)
        assertNull(zeroZoom.canvasToNormalized(250f, 250f))

        val unitZoom = MapViewportTransform(canvasWidth = 800f, canvasHeight = 800f, zoomScale = 1f)
        val clampedAtOne = unitZoom.clampPan(250f, -180f)
        assertEquals(0f, clampedAtOne.x, 1e-6f)
        assertEquals(0f, clampedAtOne.y, 1e-6f)

        val zoomed = MapViewportTransform(canvasWidth = 800f, canvasHeight = 600f, zoomScale = 3f)
        val clampedZoomed = zoomed.clampPan(1500f, -1500f)
        assertEquals(800f, clampedZoomed.x, 1e-3f)
        assertEquals(-600f, clampedZoomed.y, 1e-3f)
    }

    @Test
    fun nonFiniteCoordinatesAreRejectedByBothTransformDirections() {
        val transform = MapViewportTransform(canvasWidth = 800f, canvasHeight = 600f)

        assertNull(transform.normalizedToCanvas(Double.NaN, 0.5))
        assertNull(transform.normalizedToCanvas(0.5, Double.NaN))
        assertNull(transform.normalizedToCanvas(Double.POSITIVE_INFINITY, 0.5))
        assertNull(transform.normalizedToCanvas(0.5, Double.NEGATIVE_INFINITY))
        assertNull(transform.normalizedToCanvas(Double.MAX_VALUE, 0.5))

        assertNull(transform.canvasToNormalized(Float.NaN, 300f))
        assertNull(transform.canvasToNormalized(400f, Float.NaN))
        assertNull(transform.canvasToNormalized(Float.POSITIVE_INFINITY, 300f))
        assertNull(transform.canvasToNormalized(400f, Float.NEGATIVE_INFINITY))
    }
}
