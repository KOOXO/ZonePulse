package com.zonepulse.app.ui.map

import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.zonepulse.app.R
import com.zonepulse.app.data.CatalogRepository
import com.zonepulse.app.data.GameCatalog
import com.zonepulse.app.data.GameMap
import com.zonepulse.app.data.GameMode
import com.zonepulse.app.data.SourceBackedCatalog
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent

internal data class MapRotationItem(
    val id: String,
    val name: String,
    val mode: GameMode,
    val detail: String,
    val sourcePublisher: String,
    val sourceUrl: String,
    val checkedAt: String,
) {
    fun toGameMap(): GameMap =
        GameCatalog.maps.firstOrNull { it.id == id }
            ?: GameMap(
                id = id,
                name = name,
                mode = mode,
                detail = detail,
                sourceUrl = sourceUrl,
                checkedAt = checkedAt,
            )
}

internal data class MapCatalogUiData(
    val maps: List<MapRotationItem>,
    val latestCheckedAt: String?,
    val isFromRoom: Boolean,
)

@EntryPoint
@InstallIn(SingletonComponent::class)
internal interface MapCatalogEntryPoint {
    fun catalogRepository(): CatalogRepository
}

@Composable
internal fun rememberMapCatalogData(): MapCatalogUiData {
    if (LocalInspectionMode.current) {
        return remember { previewMapCatalogData() }
    }

    val context = LocalContext.current.applicationContext
    val repository = remember(context) {
        runCatching {
            EntryPointAccessors.fromApplication(
                context,
                MapCatalogEntryPoint::class.java,
            ).catalogRepository()
        }.getOrNull()
    } ?: return remember { previewMapCatalogData() }

    val emptyCatalog = remember {
        SourceBackedCatalog(
            maps = emptyList(),
            apexAttachments = emptyList(),
            sources = emptyList(),
        )
    }
    val catalog by repository.observeCatalog().collectAsStateWithLifecycle(initialValue = emptyCatalog)

    return remember(catalog) {
        catalog.toMapCatalogUiData()
    }
}

@StringRes
internal fun verifiedModeRuleRes(mode: GameMode): Int = when (mode) {
    GameMode.BattleRoyale -> R.string.map_ext_rule_br
    GameMode.Resurgence -> R.string.map_ext_rule_resurgence
    GameMode.Dmz -> R.string.map_ext_rule_dmz
}

@StringRes
internal fun verifiedModeBriefingDescRes(mode: GameMode): Int = when (mode) {
    GameMode.BattleRoyale -> R.string.map_briefing_mode_desc_br
    GameMode.Resurgence -> R.string.map_briefing_mode_desc_resurgence
    GameMode.Dmz -> R.string.map_briefing_mode_desc_dmz
}

@Composable
internal fun localizedMapDescription(mapId: String, fallback: String): String {
    val resId = when (mapId) {
        "hajin-br" -> R.string.map_desc_hajin_br
        "verdansk-br" -> R.string.map_desc_verdansk_br
        "zodiac-res" -> R.string.map_desc_zodiac_res
        "rebirth-res" -> R.string.map_desc_rebirth_res
        "hajin-dmz" -> R.string.map_desc_hajin_dmz
        "x01-dmz" -> R.string.map_desc_x01_dmz
        else -> null
    }
    return if (resId != null) androidx.compose.ui.res.stringResource(resId) else fallback
}

private fun SourceBackedCatalog.toMapCatalogUiData(): MapCatalogUiData {
    val items = maps.mapNotNull { entity ->
        val mode = modeFromId(entity.modeId) ?: return@mapNotNull null
        val source = sourceFor(entity.sourceId)
        MapRotationItem(
            id = entity.id,
            name = entity.name,
            mode = mode,
            detail = entity.description,
            sourcePublisher = source?.publisher ?: "Call of Duty",
            sourceUrl = source?.url ?: "",
            checkedAt = source?.checkedAt ?: "",
        )
    }
    val latest = (items.map { it.checkedAt.trim() } + sources.map { it.checkedAt.trim() })
        .filter { it.isNotEmpty() }
        .maxOrNull()

    return MapCatalogUiData(
        maps = items,
        latestCheckedAt = latest,
        isFromRoom = items.isNotEmpty() || sources.isNotEmpty(),
    )
}

private fun modeFromId(modeId: String): GameMode? = when (modeId.uppercase()) {
    "BATTLE_ROYALE" -> GameMode.BattleRoyale
    "RESURGENCE" -> GameMode.Resurgence
    "DMZ" -> GameMode.Dmz
    else -> null
}

private fun previewMapCatalogData(): MapCatalogUiData {
    val items = GameCatalog.maps.map { map ->
        MapRotationItem(
            id = map.id,
            name = map.name,
            mode = map.mode,
            detail = map.detail,
            sourcePublisher = "Call of Duty",
            sourceUrl = map.sourceUrl,
            checkedAt = map.checkedAt,
        )
    }
    val latest = items.map { it.checkedAt.trim() }
        .filter { it.isNotEmpty() }
        .maxOrNull()
    return MapCatalogUiData(
        maps = items,
        latestCheckedAt = latest,
        isFromRoom = false,
    )
}
