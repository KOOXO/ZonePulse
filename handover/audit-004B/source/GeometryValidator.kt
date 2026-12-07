package com.zonepulse.app.data.knowledge

import org.json.JSONArray
import org.json.JSONObject
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min

data class NormalizedPoint(
    val x: Double,
    val y: Double,
)

enum class GeometryShapeType {
    POLYGON,
    CIRCLE,
    POLYLINE,
    ;

    companion object {
        fun fromStorage(raw: String?): GeometryShapeType? =
            entries.firstOrNull { it.name.equals(raw?.trim(), ignoreCase = true) }
    }
}

sealed interface GeometryValidationResult {
    data object Valid : GeometryValidationResult
    data class Invalid(val reason: String) : GeometryValidationResult

    val isValid: Boolean
        get() = this is Valid
}

data class ParsedZoneGeometry(
    val shapeType: GeometryShapeType,
    val points: List<NormalizedPoint> = emptyList(),
    val centerX: Double? = null,
    val centerY: Double? = null,
    val radius: Double? = null,
)

/**
 * Single source of truth for coordinate and shape geometry validation across:
 * 1. CatalogPayloadParser
 * 2. Knowledge / MapGeometry repositories
 * 3. Asset loaders
 * 4. Rendering entry points
 */
object GeometryValidator {
    private const val POINT_EPSILON = 1e-6
    private const val MIN_POLYGON_AREA = 1e-8
    private const val INTERSECTION_EPSILON = 1e-9

    fun validatePoiCoordinates(
        normalizedX: Double?,
        normalizedY: Double?,
    ): GeometryValidationResult {
        if (normalizedX == null && normalizedY == null) {
            return GeometryValidationResult.Valid
        }
        if (normalizedX == null || normalizedY == null) {
            return GeometryValidationResult.Invalid(
                "Both normalizedX and normalizedY must be provided together or both null",
            )
        }
        if (!normalizedX.isFinite() || !normalizedY.isFinite()) {
            return GeometryValidationResult.Invalid("POI coordinates must be finite numbers")
        }
        if (normalizedX !in 0.0..1.0 || normalizedY !in 0.0..1.0) {
            return GeometryValidationResult.Invalid(
                "POI coordinates ($normalizedX, $normalizedY) must be within [0.0, 1.0]",
            )
        }
        return GeometryValidationResult.Valid
    }

    fun validatePolygon(points: List<NormalizedPoint>): GeometryValidationResult {
        if (points.size < 3) {
            return GeometryValidationResult.Invalid("Polygon requires at least 3 points")
        }
        points.forEachIndexed { index, point ->
            if (!isValidNormalizedPoint(point)) {
                return GeometryValidationResult.Invalid(
                    "Polygon point[$index] (${point.x}, ${point.y}) must be finite and within [0.0, 1.0]",
                )
            }
        }

        // Reject duplicate vertices anywhere (including repeated closing vertex or adjacent identical points).
        for (i in points.indices) {
            for (j in i + 1 until points.size) {
                if (distance(points[i], points[j]) <= POINT_EPSILON) {
                    return GeometryValidationResult.Invalid(
                        "Polygon contains duplicate or identical points at indices $i and $j",
                    )
                }
            }
        }

        // Reject zero-area / collinear polygons via Shoelace formula.
        var signedAreaSum = 0.0
        for (i in points.indices) {
            val current = points[i]
            val next = points[(i + 1) % points.size]
            signedAreaSum += current.x * next.y - next.x * current.y
        }
        val area = abs(signedAreaSum) * 0.5
        if (!area.isFinite() || area <= MIN_POLYGON_AREA) {
            return GeometryValidationResult.Invalid("Polygon is degenerate (area=$area)")
        }

        // Check edge pairs for self-intersection or collinear overlap.
        val edgeCount = points.size
        for (i in 0 until edgeCount) {
            val a1 = points[i]
            val a2 = points[(i + 1) % edgeCount]
            for (j in i + 1 until edgeCount) {
                val b1 = points[j]
                val b2 = points[(j + 1) % edgeCount]
                val adjacent = j == i + 1 || (i == 0 && j == edgeCount - 1)
                if (adjacent) {
                    if (adjacentEdgesFoldBackOnEachOther(a1, a2, b1, b2, i == 0 && j == edgeCount - 1)) {
                        return GeometryValidationResult.Invalid(
                            "Polygon has overlapping adjacent edges at indices $i and $j",
                        )
                    }
                } else if (segmentsIntersect(a1, a2, b1, b2)) {
                    return GeometryValidationResult.Invalid(
                        "Polygon has self-intersecting edges at indices $i and $j",
                    )
                }
            }
        }

        return GeometryValidationResult.Valid
    }

    /**
     * Validates a circle in normalized coordinates.
     * [radius] is defined in normalized map-width scale [0..1]; vertical extent in normalized Y
     * is therefore `radius * aspectRatio` where `aspectRatio = mapWidth / mapHeight > 0`.
     */
    fun validateCircle(
        centerX: Double,
        centerY: Double,
        radius: Double,
        aspectRatio: Double = 1.0,
    ): GeometryValidationResult {
        if (!centerX.isFinite() || !centerY.isFinite() || !radius.isFinite() || !aspectRatio.isFinite()) {
            return GeometryValidationResult.Invalid("Circle parameters and aspectRatio must be finite")
        }
        if (aspectRatio <= 0.0) {
            return GeometryValidationResult.Invalid("aspectRatio must be > 0 (was $aspectRatio)")
        }
        if (centerX !in 0.0..1.0 || centerY !in 0.0..1.0) {
            return GeometryValidationResult.Invalid("Circle center ($centerX, $centerY) must be in [0.0, 1.0]")
        }
        if (radius <= 0.0) {
            return GeometryValidationResult.Invalid("Circle radius must be > 0 (was $radius)")
        }
        val verticalRadius = radius * aspectRatio
        val fitsHorizontally = (centerX - radius) >= 0.0 && (centerX + radius) <= 1.0
        val fitsVertically = (centerY - verticalRadius) >= 0.0 && (centerY + verticalRadius) <= 1.0
        if (!fitsHorizontally || !fitsVertically) {
            return GeometryValidationResult.Invalid(
                "Circle ($centerX, $centerY, r=$radius, aspectRatio=$aspectRatio) exceeds map bounds [0.0, 1.0]",
            )
        }
        return GeometryValidationResult.Valid
    }

    fun validatePolyline(points: List<NormalizedPoint>): GeometryValidationResult {
        if (points.size < 2) {
            return GeometryValidationResult.Invalid("Polyline requires at least 2 points")
        }
        points.forEachIndexed { index, point ->
            if (!isValidNormalizedPoint(point)) {
                return GeometryValidationResult.Invalid(
                    "Polyline point[$index] (${point.x}, ${point.y}) must be finite and within [0.0, 1.0]",
                )
            }
        }
        for (i in 0 until points.size - 1) {
            if (distance(points[i], points[i + 1]) <= POINT_EPSILON) {
                return GeometryValidationResult.Invalid(
                    "Polyline contains adjacent identical points at indices $i and ${i + 1}",
                )
            }
        }
        return GeometryValidationResult.Valid
    }

    fun parseAndValidateZoneGeometry(
        shapeTypeRaw: String,
        geometryJson: String,
        centerX: Double? = null,
        centerY: Double? = null,
        radius: Double? = null,
        aspectRatio: Double = 1.0,
    ): Result<ParsedZoneGeometry> = runCatching {
        val shapeType = requireNotNull(GeometryShapeType.fromStorage(shapeTypeRaw)) {
            "Unsupported zone shapeType: $shapeTypeRaw"
        }
        when (shapeType) {
            GeometryShapeType.POLYGON -> {
                val points = parsePointsFromJson(geometryJson)
                requireValid(validatePolygon(points))
                ParsedZoneGeometry(shapeType = shapeType, points = points)
            }
            GeometryShapeType.POLYLINE -> {
                val points = parsePointsFromJson(geometryJson)
                requireValid(validatePolyline(points))
                ParsedZoneGeometry(shapeType = shapeType, points = points)
            }
            GeometryShapeType.CIRCLE -> {
                val resolvedCircle = resolveCircleParams(geometryJson, centerX, centerY, radius)
                requireValid(
                    validateCircle(
                        centerX = resolvedCircle.first,
                        centerY = resolvedCircle.second,
                        radius = resolvedCircle.third,
                        aspectRatio = aspectRatio,
                    ),
                )
                ParsedZoneGeometry(
                    shapeType = shapeType,
                    centerX = resolvedCircle.first,
                    centerY = resolvedCircle.second,
                    radius = resolvedCircle.third,
                )
            }
        }
    }

    fun validateZoneGeometry(
        shapeTypeRaw: String,
        geometryJson: String,
        centerX: Double? = null,
        centerY: Double? = null,
        radius: Double? = null,
        aspectRatio: Double = 1.0,
    ): GeometryValidationResult {
        val result = parseAndValidateZoneGeometry(
            shapeTypeRaw = shapeTypeRaw,
            geometryJson = geometryJson,
            centerX = centerX,
            centerY = centerY,
            radius = radius,
            aspectRatio = aspectRatio,
        )
        return if (result.isSuccess) {
            GeometryValidationResult.Valid
        } else {
            GeometryValidationResult.Invalid(result.exceptionOrNull()?.message ?: "Invalid zone geometry")
        }
    }

    fun requireValid(result: GeometryValidationResult) {
        if (result is GeometryValidationResult.Invalid) {
            throw IllegalArgumentException(result.reason)
        }
    }

    private fun parsePointsFromJson(geometryJson: String): List<NormalizedPoint> {
        val trimmed = geometryJson.trim()
        require(trimmed.isNotEmpty()) { "geometryJson must not be blank" }
        val pointsArray = if (trimmed.startsWith("[")) {
            JSONArray(trimmed)
        } else {
            val obj = JSONObject(trimmed)
            require(obj.has("points") && !obj.isNull("points")) {
                "geometryJson must contain a 'points' array"
            }
            obj.getJSONArray("points")
        }
        return buildList(pointsArray.length()) {
            for (i in 0 until pointsArray.length()) {
                val item = pointsArray.get(i)
                when (item) {
                    is JSONObject -> {
                        require(item.has("x") && item.has("y") && !item.isNull("x") && !item.isNull("y")) {
                            "Point object at index $i must declare x and y"
                        }
                        add(NormalizedPoint(item.getDouble("x"), item.getDouble("y")))
                    }
                    is JSONArray -> {
                        require(item.length() == 2) {
                            "Point array at index $i must have length 2"
                        }
                        add(NormalizedPoint(item.getDouble(0), item.getDouble(1)))
                    }
                    else -> throw IllegalArgumentException("Unsupported point format at index $i")
                }
            }
        }
    }

    private fun resolveCircleParams(
        geometryJson: String,
        centerX: Double?,
        centerY: Double?,
        radius: Double?,
    ): Triple<Double, Double, Double> {
        val trimmed = geometryJson.trim()
        if (trimmed.isNotEmpty()) {
            val obj = JSONObject(trimmed)
            val jsonCx = if (obj.has("cx") && !obj.isNull("cx")) obj.getDouble("cx") else obj.optDouble("centerX", Double.NaN)
            val jsonCy = if (obj.has("cy") && !obj.isNull("cy")) obj.getDouble("cy") else obj.optDouble("centerY", Double.NaN)
            val jsonR = if (obj.has("radius") && !obj.isNull("radius")) obj.getDouble("radius") else obj.optDouble("r", Double.NaN)
            val resolvedCx = centerX ?: jsonCx
            val resolvedCy = centerY ?: jsonCy
            val resolvedR = radius ?: jsonR
            if (centerX != null && !jsonCx.isNaN()) {
                require(abs(centerX - jsonCx) <= INTERSECTION_EPSILON) {
                    "Circle centerX ($centerX) mismatches geometryJson cx ($jsonCx)"
                }
            }
            if (centerY != null && !jsonCy.isNaN()) {
                require(abs(centerY - jsonCy) <= INTERSECTION_EPSILON) {
                    "Circle centerY ($centerY) mismatches geometryJson cy ($jsonCy)"
                }
            }
            if (radius != null && !jsonR.isNaN()) {
                require(abs(radius - jsonR) <= INTERSECTION_EPSILON) {
                    "Circle radius ($radius) mismatches geometryJson radius ($jsonR)"
                }
            }
            require(!resolvedCx.isNaN() && !resolvedCy.isNaN() && !resolvedR.isNaN()) {
                "Circle requires centerX, centerY, and radius"
            }
            return Triple(resolvedCx, resolvedCy, resolvedR)
        }
        require(centerX != null && centerY != null && radius != null) {
            "Circle requires centerX, centerY, and radius"
        }
        return Triple(centerX, centerY, radius)
    }

    private fun isValidNormalizedPoint(point: NormalizedPoint): Boolean =
        point.x.isFinite() && point.y.isFinite() && point.x in 0.0..1.0 && point.y in 0.0..1.0

    private fun distance(a: NormalizedPoint, b: NormalizedPoint): Double =
        hypot(a.x - b.x, a.y - b.y)

    private fun adjacentEdgesFoldBackOnEachOther(
        a1: NormalizedPoint,
        a2: NormalizedPoint,
        b1: NormalizedPoint,
        b2: NormalizedPoint,
        sharedAtStart: Boolean,
    ): Boolean {
        // Shared vertex is either a2 == b1 (when j == i + 1) or a1 == b2 (when i == 0 && j == last).
        val (shared, pOtherA, pOtherB) = if (sharedAtStart) {
            Triple(a1, a2, b1)
        } else {
            Triple(a2, a1, b2)
        }
        val vAx = pOtherA.x - shared.x
        val vAy = pOtherA.y - shared.y
        val vBx = pOtherB.x - shared.x
        val vBy = pOtherB.y - shared.y
        val cross = abs(vAx * vBy - vAy * vBx)
        val dot = vAx * vBx + vAy * vBy
        val scale = hypot(vAx, vAy) * hypot(vBx, vBy)
        return scale > 0.0 && cross <= INTERSECTION_EPSILON * scale && dot > 0.0
    }

    private fun segmentsIntersect(
        p1: NormalizedPoint,
        p2: NormalizedPoint,
        q1: NormalizedPoint,
        q2: NormalizedPoint,
    ): Boolean {
        if (max(p1.x, p2.x) + INTERSECTION_EPSILON < min(q1.x, q2.x) ||
            max(q1.x, q2.x) + INTERSECTION_EPSILON < min(p1.x, p2.x) ||
            max(p1.y, p2.y) + INTERSECTION_EPSILON < min(q1.y, q2.y) ||
            max(q1.y, q2.y) + INTERSECTION_EPSILON < min(p1.y, p2.y)
        ) {
            return false
        }

        val o1 = orientation(p1, p2, q1)
        val o2 = orientation(p1, p2, q2)
        val o3 = orientation(q1, q2, p1)
        val o4 = orientation(q1, q2, p2)

        if (o1 != o2 && o3 != o4) return true
        if (o1 == 0 && onSegment(p1, q1, p2)) return true
        if (o2 == 0 && onSegment(p1, q2, p2)) return true
        if (o3 == 0 && onSegment(q1, p1, q2)) return true
        if (o4 == 0 && onSegment(q1, p2, q2)) return true
        return false
    }

    private fun orientation(a: NormalizedPoint, b: NormalizedPoint, c: NormalizedPoint): Int {
        val cross = (b.y - a.y) * (c.x - b.x) - (b.x - a.x) * (c.y - b.y)
        return when {
            abs(cross) <= INTERSECTION_EPSILON -> 0
            cross > 0.0 -> 1
            else -> 2
        }
    }

    private fun onSegment(a: NormalizedPoint, b: NormalizedPoint, c: NormalizedPoint): Boolean =
        b.x <= max(a.x, c.x) + INTERSECTION_EPSILON &&
            b.x >= min(a.x, c.x) - INTERSECTION_EPSILON &&
            b.y <= max(a.y, c.y) + INTERSECTION_EPSILON &&
            b.y >= min(a.y, c.y) - INTERSECTION_EPSILON
}
