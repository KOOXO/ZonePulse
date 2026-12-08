package com.zonepulse.app.data.map

import com.zonepulse.app.data.knowledge.GeometryValidator
import com.zonepulse.app.data.knowledge.NormalizedPoint
import org.json.JSONArray
import org.json.JSONObject
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class MapGeometryJsonParser @Inject constructor() {

    fun parseCatalog(
        rawJson: String,
        failOnUnapprovedVectorLayers: Boolean = false,
    ): List<MapGeometryPackage> {
        val root = JSONObject(rawJson)
        val schemaVersion = root.getInt("schemaVersion")
        require(schemaVersion == SUPPORTED_SCHEMA_VERSION) {
            "Unsupported map geometry schemaVersion: $schemaVersion"
        }
        val mapsArray = root.getJSONArray("maps")
        return buildList(mapsArray.length()) {
            for (i in 0 until mapsArray.length()) {
                add(
                    parseSingleMapPackage(
                        obj = mapsArray.getJSONObject(i),
                        schemaVersion = schemaVersion,
                        failOnUnapprovedVectorLayers = failOnUnapprovedVectorLayers,
                    ),
                )
            }
        }
    }

    private fun parseSingleMapPackage(
        obj: JSONObject,
        schemaVersion: Int,
        failOnUnapprovedVectorLayers: Boolean,
    ): MapGeometryPackage {
        val mapId = obj.getString("mapId").trim()
        val modeId = obj.getString("modeId").trim().uppercase()
        require(mapId.isNotEmpty() && modeId.isNotEmpty()) {
            "MapGeometryPackage mapId and modeId must not be blank"
        }
        val rotationStatus = if (obj.has("rotationStatus") && !obj.isNull("rotationStatus")) {
            val rawStatus = obj.getString("rotationStatus")
            requireNotNull(MapRotationStatus.fromStorage(rawStatus)) {
                "Unsupported map geometry rotationStatus: $rawStatus"
            }
        } else {
            MapRotationStatus.ACTIVE
        }

        val provenanceObj = obj.getJSONObject("provenance")
        val originRaw = provenanceObj.getString("originType")
        val originType = requireNotNull(MapGeometryOriginType.fromStorage(originRaw)) {
            "Unsupported map geometry originType: $originRaw"
        }
        val gateRaw = provenanceObj.getString("releaseGateStatus")
        val releaseGateStatus = requireNotNull(MapGeometryReleaseGateStatus.fromStorage(gateRaw)) {
            "Unsupported map geometry releaseGateStatus: $gateRaw"
        }
        val provenance = MapGeometryProvenance(
            originType = originType,
            licenseType = provenanceObj.optString("licenseType", "").trim(),
            licenseReference = provenanceObj.optString("licenseReference", "").trim(),
            createdBy = provenanceObj.optString("createdBy", "").trim(),
            reviewedBy = provenanceObj.optString("reviewedBy", "").trim(),
            approvedAtUtc = provenanceObj.optString("approvedAtUtc", "").trim(),
            releaseGateStatus = releaseGateStatus,
        )

        val calObj = obj.getJSONObject("calibration")
        val gridColumns = calObj.getInt("gridColumns")
        val gridRows = calObj.getInt("gridRows")
        val aspectRatio = calObj.getDouble("aspectRatio")
        require(gridColumns >= 1 && gridRows >= 1) {
            "Calibration gridColumns/gridRows must be >= 1 on $mapId"
        }
        require(aspectRatio.isFinite() && aspectRatio > 0.0) {
            "Calibration aspectRatio must be finite and > 0 on $mapId"
        }
        val contentBounds = if (calObj.has("contentBounds") && !calObj.isNull("contentBounds")) {
            val boundsObj = calObj.getJSONObject("contentBounds")
            NormalizedContentBounds(
                left = boundsObj.optDouble("left", 0.0),
                top = boundsObj.optDouble("top", 0.0),
                right = boundsObj.optDouble("right", 1.0),
                bottom = boundsObj.optDouble("bottom", 1.0),
            )
        } else {
            NormalizedContentBounds.FULL
        }
        val worldWidthMeters = if (calObj.has("worldWidthMeters") && !calObj.isNull("worldWidthMeters")) {
            calObj.getDouble("worldWidthMeters")
        } else {
            null
        }
        val worldHeightMeters = if (calObj.has("worldHeightMeters") && !calObj.isNull("worldHeightMeters")) {
            calObj.getDouble("worldHeightMeters")
        } else {
            null
        }
        val calibration = MapCalibrationMetadata(
            gridColumns = gridColumns,
            gridRows = gridRows,
            aspectRatio = aspectRatio,
            originNote = calObj.optString("originNote", "").trim(),
            contentBounds = contentBounds,
            worldWidthMeters = worldWidthMeters,
            worldHeightMeters = worldHeightMeters,
        )

        val layersArray = obj.optJSONArray("layers")
        val layers = if (layersArray != null) {
            buildList(layersArray.length()) {
                for (i in 0 until layersArray.length()) {
                    val layerObj = layersArray.getJSONObject(i)
                    val id = layerObj.getString("id").trim()
                    val label = layerObj.getString("label").trim()
                    require(id.isNotEmpty() && label.isNotEmpty()) {
                        "Layer definition id and label must not be blank on $mapId"
                    }
                    add(
                        MapLayerDefinition(
                            id = id,
                            label = label,
                            order = layerObj.optInt("order", i),
                        ),
                    )
                }
            }
        } else {
            emptyList()
        }

        val vectorArray = obj.optJSONArray("vectorLayers")
        val parsedVectors = if (vectorArray != null) {
            buildList(vectorArray.length()) {
                for (i in 0 until vectorArray.length()) {
                    add(parseVectorLayer(vectorArray.getJSONObject(i), aspectRatio))
                }
            }
        } else {
            emptyList()
        }

        if (failOnUnapprovedVectorLayers && parsedVectors.isNotEmpty()) {
            require(provenance.isFormallyApproved) {
                "Map $mapId contains non-empty vectorLayers without formal release approval"
            }
        }

        val effectiveVectors = if (provenance.isFormallyApproved) parsedVectors else emptyList()

        return MapGeometryPackage(
            mapId = mapId,
            modeId = modeId,
            schemaVersion = schemaVersion,
            provenance = provenance,
            calibration = calibration,
            layers = layers,
            vectorLayers = effectiveVectors,
            rotationStatus = rotationStatus,
        )
    }

    private fun parseVectorLayer(
        obj: JSONObject,
        aspectRatio: Double,
    ): MapVectorLayer {
        val id = obj.getString("id").trim()
        val layerId = obj.optString("layerId", "surface").trim().ifEmpty { "surface" }
        val category = obj.getString("category").trim().uppercase()
        val label = obj.optString("label", id).trim()
        require(id.isNotEmpty() && category.isNotEmpty()) {
            "VectorLayer id and category must not be blank"
        }

        val featuresArray = obj.getJSONArray("features")
        val features = buildList(featuresArray.length()) {
            for (i in 0 until featuresArray.length()) {
                add(parseVectorFeature(featuresArray.getJSONObject(i), aspectRatio))
            }
        }
        return MapVectorLayer(
            id = id,
            layerId = layerId,
            category = category,
            label = label,
            features = features,
        )
    }

    private fun parseVectorFeature(
        obj: JSONObject,
        aspectRatio: Double,
    ): MapVectorFeature {
        val id = obj.getString("id").trim()
        val shapeType = obj.getString("shapeType").trim().uppercase()
        require(id.isNotEmpty()) { "VectorFeature id must not be blank" }
        return when (shapeType) {
            "POLYGON" -> {
                val points = parsePoints(obj.getJSONArray("points"))
                GeometryValidator.requireValid(GeometryValidator.validatePolygon(points))
                MapVectorFeature.PolygonFeature(id = id, points = points)
            }
            "POLYLINE" -> {
                val points = parsePoints(obj.getJSONArray("points"))
                GeometryValidator.requireValid(GeometryValidator.validatePolyline(points))
                MapVectorFeature.PolylineFeature(id = id, points = points)
            }
            "CIRCLE" -> {
                val cx = obj.getDouble("cx")
                val cy = obj.getDouble("cy")
                val radius = obj.getDouble("radius")
                GeometryValidator.requireValid(
                    GeometryValidator.validateCircle(
                        centerX = cx,
                        centerY = cy,
                        radius = radius,
                        aspectRatio = aspectRatio,
                    ),
                )
                MapVectorFeature.CircleFeature(id = id, centerX = cx, centerY = cy, radius = radius)
            }
            else -> throw IllegalArgumentException("Unsupported vector feature shapeType: $shapeType")
        }
    }

    private fun parsePoints(array: JSONArray): List<NormalizedPoint> =
        buildList(array.length()) {
            for (i in 0 until array.length()) {
                val item = array.get(i)
                when (item) {
                    is JSONObject -> add(NormalizedPoint(item.getDouble("x"), item.getDouble("y")))
                    is JSONArray -> {
                        require(item.length() == 2) { "Point array at index $i must have length 2" }
                        add(NormalizedPoint(item.getDouble(0), item.getDouble(1)))
                    }
                    else -> throw IllegalArgumentException("Unsupported point format at index $i")
                }
            }
        }

    companion object {
        const val SUPPORTED_SCHEMA_VERSION = 1
        const val ASSET_PATH = "maps/map_geometries.json"
    }
}
