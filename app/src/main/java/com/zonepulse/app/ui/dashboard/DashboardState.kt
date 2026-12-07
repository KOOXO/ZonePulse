package com.zonepulse.app.ui.dashboard

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.zonepulse.app.arsenal.WeaponPatchAlert
import com.zonepulse.app.arsenal.WeaponPatchWatcher
import com.zonepulse.app.data.CatalogRepository
import com.zonepulse.app.data.GameCatalog
import com.zonepulse.app.data.GameMap
import com.zonepulse.app.data.GameMode
import com.zonepulse.app.data.MetaRankingEntity
import com.zonepulse.app.data.MetaScoreMeasurementEntity
import com.zonepulse.app.data.OfficialCatalogSeeder
import com.zonepulse.app.data.PatchChangeEntryEntity
import com.zonepulse.app.data.WeaponBuildEntity
import com.zonepulse.app.data.WeaponEntity
import com.zonepulse.app.data.knowledge.BunkerWithPoi
import com.zonepulse.app.data.knowledge.KnowledgeDataOrigin
import com.zonepulse.app.data.knowledge.KnowledgeRepository
import com.zonepulse.app.data.knowledge.PoiRecord
import com.zonepulse.app.events.SeasonEventRepository
import com.zonepulse.app.events.TrackedSeasonEvent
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
    val weaponsById: Map<String, WeaponEntity> = emptyMap(),
    val recentWeapons: List<WeaponEntity> = emptyList(),
    val recentMaps: List<GameMap> = emptyList(),
    val watchedWeaponAlerts: List<WeaponPatchAlert> = emptyList(),
    val trackedEvents: List<TrackedSeasonEvent> = emptyList(),
) {
    val officialActivePoiCount: Int
        get() = activeMapPois.count { it.isOfficialVerified }

    val userPinActivePoiCount: Int
        get() = activeMapPois.count { it.dataOrigin == KnowledgeDataOrigin.USER_OBSERVATION }

    val userPinBunkerCount: Int
        get() = activeMapBunkers.count { it.poi.dataOrigin == KnowledgeDataOrigin.USER_OBSERVATION }
}

private data class MetaWatchSnapshot(
    val patchChanges: List<PatchChangeEntryEntity>,
    val rankings: List<MetaRankingEntity>,
    val metaBuilds: List<WeaponBuildEntity>,
    val measurements: List<MetaScoreMeasurementEntity>,
)

@EntryPoint
@InstallIn(SingletonComponent::class)
internal interface DashboardEntryPoint {
    fun knowledgeRepository(): KnowledgeRepository
    fun catalogRepository(): CatalogRepository
    fun seasonEventRepository(): SeasonEventRepository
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
    val seasonEventRepository = entryPoint.seasonEventRepository()
    val activeMapId = state.selectedMapId
    val activeModeId = state.selectedMode.toStorageModeId()
    val patchId = state.gameContext.effectivePatchId.orEmpty()
    val effectiveWatchPatchId = patchId.ifBlank { OfficialCatalogSeeder.CURRENT_PATCH_ID }
    val effectiveWatchModeId = if (state.selectedMode == GameMode.Dmz) {
        "BATTLE_ROYALE"
    } else {
        activeModeId
    }

    val liveFlow = remember(
        knowledgeRepository,
        catalogRepository,
        seasonEventRepository,
        activeMapId,
        activeModeId,
        patchId,
        effectiveWatchPatchId,
        effectiveWatchModeId,
        state.favorites,
        state.recentWeaponIds,
        recentMaps,
    ) {
        val metaWatchFlow = combine(
            catalogRepository.observePatchChanges(),
            catalogRepository.observeRankings(effectiveWatchModeId, effectiveWatchPatchId),
            catalogRepository.observeBuilds(effectiveWatchModeId, effectiveWatchPatchId),
            catalogRepository.observeMeasurementsForMode(effectiveWatchModeId, effectiveWatchPatchId),
        ) { patchChanges, rankings, metaBuilds, measurements ->
            MetaWatchSnapshot(
                patchChanges = patchChanges,
                rankings = rankings,
                metaBuilds = metaBuilds,
                measurements = measurements,
            )
        }

        val coreFlow = combine(
            knowledgeRepository.observeAllPois(),
            knowledgeRepository.observeBunkerIntelForMap(
                mapId = activeMapId,
                modeId = activeModeId,
                activePatchId = patchId.ifBlank { null },
            ),
            catalogRepository.observeAllActiveBuilds(),
            catalogRepository.observeWeapons(),
            metaWatchFlow,
        ) { allPois, activeBunkers, allActiveBuilds, allWeapons, metaWatch ->
            val activePois = allPois.filter {
                it.mapId == activeMapId && it.modeId.equals(activeModeId, ignoreCase = true)
            }
            val favPois = allPois.filter { it.id in state.favorites.favoritePoiIds }
            val favBuilds = allActiveBuilds
                .filter { it.id in state.favorites.favoriteBuildIds }
                .distinctBy(WeaponBuildEntity::id)
            val weaponsById = allWeapons.associateBy(WeaponEntity::id)
            val recWeapons = state.recentWeaponIds.mapNotNull { weaponsById[it] }
            val watchAlerts = WeaponPatchWatcher.evaluateFromEntities(
                watchedWeaponIds = state.favorites.watchedWeaponIds,
                weapons = allWeapons,
                patchChanges = metaWatch.patchChanges,
                rankings = metaWatch.rankings,
                builds = metaWatch.metaBuilds,
                measurements = metaWatch.measurements,
                targetPatchId = effectiveWatchPatchId,
            )
            DashboardLiveData(
                activeMapPois = activePois,
                activeMapBunkers = activeBunkers,
                favoritePois = favPois,
                favoriteBuilds = favBuilds,
                weaponsById = weaponsById,
                recentWeapons = recWeapons,
                recentMaps = recentMaps,
                watchedWeaponAlerts = watchAlerts,
            )
        }

        combine(coreFlow, seasonEventRepository.observeEvents()) { live, trackedEvents ->
            live.copy(trackedEvents = trackedEvents)
        }
    }

    val data by liveFlow.collectAsStateWithLifecycle(
        initialValue = DashboardLiveData(recentMaps = recentMaps),
    )
    return data
}
