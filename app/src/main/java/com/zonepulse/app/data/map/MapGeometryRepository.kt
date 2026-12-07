package com.zonepulse.app.data.map

interface MapGeometryRepository {
    suspend fun loadGeometry(mapId: String, modeId: String): MapGeometryPackage?
    suspend fun getRenderableGeometry(mapId: String, modeId: String): MapGeometryPackage?
    suspend fun getAllGeometries(): List<MapGeometryPackage>
}
