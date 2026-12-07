package com.zonepulse.app.ui.dashboard

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.zonepulse.app.data.CatalogRepository
import com.zonepulse.app.data.GameCatalog
import com.zonepulse.app.data.GameMap
import com.zonepulse.app.data.WeaponBuildEntity
import com.zonepulse.app.data.WeaponEntity
import com.zonepulse.app.data.knowledge.BunkerWithPoi
import com.zonepulse.app.data.knowledge.KnowledgeDataOrigin
import com.zonepulse.app.data.knowledge.KnowledgeRepository
import com.zonepulse.app.data.knowledge.PoiRecord
import com.zonepulse.app.scanner.toStorageModeId
import com.zonepulse.app.ui.state.CompanionUiState
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.flow.combine

internal data class DashboardLiveData(
    val activeMapPois: List<PoiRecord> = emptyList(),
    val activeMapBunkers: List<BunkerWithPoi> = emptyList(),
    val favoritePois: List<PoiRecord> = emptyList(),
    val favoriteBuilds: List<WeaponBuildEntity> = emptyList(),
    val recentWeapons: List<WeaponEntity> = emptyList(),
    val recentMaps: List<GameMap> = emptyList(),
) {
    val officialActivePoiCount: Int
        get() = activeMapPois.count { it.isOfficialVerified }

    val userPinActivePoiCount: Int
        get() = activeMapPois.count { it.dataOrigin == KnowledgeDataOrigin.USER_OBSERVATION }

    val userPinBunkerCount: Int
        get() = activeMapBunkers.count { it.poi.dataOrigin == KnowledgeDataOrigin.USER_OBSERVATION }
}

@EntryPoint
@InstallIn(SingletonComponent::class)
internal interface DashboardEntryPoint {
    fun knowledgeRepository(): KnowledgeRepository
    fun catalogRepository(): CatalogRepository
}

@Composable
internal fun rememberDashboardLiveData(
    state: CompanionUiState,
): DashboardLiveData {
    val recentMaps = remember(state.recentMapIds) {
        val byId = GameCatalog.maps.associateBy(GameMap::id)
        state.recentMapIds.mapNotNull { byId[it] }
    }

    if (LocalInspectionMode.current) {
        return remember(recentMaps) { DashboardLiveData(recentMaps = recentMaps) }
    }

    val context = LocalContext.current.applicationContext
    val entryPoint = remember(context) {
        runCatching {
            EntryPointAccessors.fromApplication(
                context,
                DashboardEntryPoint::class.java,
            )
        }.getOrNull()
    } ?: return remember(recentMaps) { DashboardLiveData(recentMaps = recentMaps) }

    val knowledgeRepository = entryPoint.knowledgeRepository()
    val catalogRepository = entryPoint.catalogRepository()
    val activeMapId = state.selectedMapId
    val activeModeId = state.selectedMode.toStorageModeId()
    val patchId = state.gameContext.effectivePatchId.orEmpty()

    val liveFlow = remember(
        knowledgeRepository,
        catalogRepository,
        activeMapId,
        activeModeId,
        patchId,
        state.favorites,
        state.recentWeaponIds,
        recentMaps,
    ) {
        combine(
            knowledgeRepository.observeAllPois(),
            knowledgeRepository.observeBunkerIntelForMap(
                mapId = activeMapId,
                modeId = activeModeId,
                activePatchId = patchId.ifBlank { null },
            ),
            catalogRepository.observeBuilds(activeModeId, patchId),
            catalogRepository.observeWeapons(),
        ) { allPois, activeBunkers, modeBuilds, allWeapons ->
            val activePois = allPois.filter {
                it.mapId == activeMapId && it.modeId.equals(activeModeId, ignoreCase = true)
            }
            val favPois = allPois.filter { it.id in state.favorites.favoritePoiIds }
            val favBuilds = modeBuilds.filter { it.id in state.favorites.favoriteBuildIds }
            val weaponsById = allWeapons.associateBy(WeaponEntity::id)
            val recWeapons = state.recentWeaponIds.mapNotNull { weaponsById[it] }
            DashboardLiveData(
                activeMapPois = activePois,
                activeMapBunkers = activeBunkers,
                favoritePois = favPois,
                favoriteBuilds = favBuilds,
                recentWeapons = recWeapons,
                recentMaps = recentMaps,
            )
        }
    }

    val data by liveFlow.collectAsStateWithLifecycle(
        initialValue = DashboardLiveData(recentMaps = recentMaps),
    )
    return data
}
