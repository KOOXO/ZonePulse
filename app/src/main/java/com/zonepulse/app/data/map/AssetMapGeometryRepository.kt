package com.zonepulse.app.data.map

import android.content.Context
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class AssetMapGeometryRepository @Inject constructor(
    @ApplicationContext private val context: Context,
    private val parser: MapGeometryJsonParser,
) : MapGeometryRepository {

    private val mutex = Mutex()
    private var cachedPackages: List<MapGeometryPackage>? = null

    override suspend fun loadGeometry(mapId: String, modeId: String): MapGeometryPackage? {
        val cleanMapId = mapId.trim()
        val normalizedMode = modeId.trim().uppercase(Locale.ROOT)
        return getAllGeometries().firstOrNull { pkg ->
            pkg.mapId == cleanMapId && pkg.modeId == normalizedMode
        }
    }

    override suspend fun getRenderableGeometry(mapId: String, modeId: String): MapGeometryPackage? =
        loadGeometry(mapId, modeId)?.toRenderableOrGridFallback()

    override suspend fun getAllGeometries(): List<MapGeometryPackage> {
        cachedPackages?.let { return it }
        return mutex.withLock {
            cachedPackages?.let { return it }
            val loaded = withContext(Dispatchers.IO) {
                val rawJson = context.assets.open(MapGeometryJsonParser.ASSET_PATH)
                    .bufferedReader(Charsets.UTF_8)
                    .use { it.readText() }
                parser.parseCatalog(rawJson, failOnUnapprovedVectorLayers = false)
            }
            cachedPackages = loaded
            loaded
        }
    }
}
