package com.zonepulse.app.ui.dashboard

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.zonepulse.app.arsenal.WeaponPatchAlert
import com.zonepulse.app.arsenal.WeaponPatchWatcher
import com.zonepulse.app.data.CatalogRepository
import com.zonepulse.app.data.CatalogStateEntity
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
import com.zonepulse.app.data.sync.CatalogBootstrapState
import com.zonepulse.app.data.sync.CatalogSyncRepository
import com.zonepulse.app.data.sync.CatalogSyncSnapshot
import com.zonepulse.app.data.sync.CatalogSyncStatus
import com.zonepulse.app.events.SeasonEventRepository
import com.zonepulse.app.events.TrackedSeasonEvent
import com.zonepulse.app.scanner.toStorageModeId
import com.zonepulse.app.ui.state.CompanionUiState
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.launch

internal enum class DashboardMetaStatus {
    LOADING,
    READY,
    EMPTY_FOR_MODE,
    ERROR,
}

internal data class DashboardMetaWeaponItem(
    val rank: Int,
    val weaponId: String,
    val weaponName: String,
    val weaponClass: String,
    val hintText: String?,
    val patchChangeType: String?,
)

internal data class DashboardGlobalMetaPreview(
    val status: DashboardMetaStatus = DashboardMetaStatus.LOADING,
    val mode: GameMode = GameMode.BattleRoyale,
    val patchLabel: String = "",
    val catalogVersion: Int = 0,
    val isOfflineCache: Boolean = false,
    val topWeapons: List<DashboardMetaWeaponItem> = emptyList(),
    val errorMessage: String? = null,
)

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
    val globalMetaPreview: DashboardGlobalMetaPreview = DashboardGlobalMetaPreview(),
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

private data class GlobalMetaSnapshot(
    val catalogState: CatalogStateEntity?,
    val rankings: List<MetaRankingEntity>,
    val builds: List<WeaponBuildEntity>,
    val patchChanges: List<PatchChangeEntryEntity>,
    val bootstrapState: CatalogBootstrapState,
    val syncSnapshot: CatalogSyncSnapshot?,
)

internal fun buildDashboardGlobalMetaPreview(
    selectedMode: GameMode,
    catalogState: CatalogStateEntity?,
    weapons: List<WeaponEntity>,
    rankings: List<MetaRankingEntity>,
    builds: List<WeaponBuildEntity>,
    patchChanges: List<PatchChangeEntryEntity>,
    bootstrapState: CatalogBootstrapState,
    syncSnapshot: CatalogSyncSnapshot?,
    fallbackPatchLabel: String = "",
): DashboardGlobalMetaPreview {
    val resolvedPatchLabel = catalogState?.patchLabel?.takeIf { it.isNotBlank() }
        ?: (bootstrapState as? CatalogBootstrapState.Ready)?.patchLabel?.takeIf { it.isNotBlank() }
        ?: fallbackPatchLabel
    val resolvedVersion = catalogState?.version
        ?: (bootstrapState as? CatalogBootstrapState.Ready)?.catalogVersion
        ?: 0
    val isOfflineCache = syncSnapshot == null || (
        syncSnapshot.status != CatalogSyncStatus.UPDATED &&
            syncSnapshot.status != CatalogSyncStatus.UP_TO_DATE
        )

    val weaponsById = weapons.associateBy(WeaponEntity::id)
    val buildsById = builds.associateBy(WeaponBuildEntity::id)
    val buildsByWeaponId = builds
        .filter { !it.evidenceType.equals("USER_CUSTOM", ignoreCase = true) }
        .groupBy(WeaponBuildEntity::weaponId)
    val patchByWeaponId = patchChanges
        .filter { !it.weaponId.isNullOrBlank() }
        .groupBy { it.weaponId!! }

    val topWeapons = rankings
        .sortedBy(MetaRankingEntity::rank)
        .mapNotNull { ranking ->
            val weapon = weaponsById[ranking.weaponId] ?: return@mapNotNull null
            val primaryBuild = ranking.primaryBuildId?.let(buildsById::get)
                ?: buildsByWeaponId[ranking.weaponId]?.firstOrNull()
            val weaponPatches = patchByWeaponId[ranking.weaponId].orEmpty()
            val matchingPatch = catalogState?.patchId?.let { activePatch ->
                weaponPatches.firstOrNull { it.patchId == activePatch }
            } ?: weaponPatches.firstOrNull()
            val changeType = matchingPatch?.changeType?.uppercase()?.takeIf {
                it == "BUFF" || it == "NERF"
            }
            val hint = ranking.badgeLabel.trim().ifBlank {
                primaryBuild?.focusLabel?.trim().orEmpty().ifBlank {
                    ranking.tierLabel.trim()
                }
            }.ifBlank { null }

            DashboardMetaWeaponItem(
                rank = ranking.rank,
                weaponId = weapon.id,
                weaponName = weapon.name,
                weaponClass = weapon.weaponClass,
                hintText = hint,
                patchChangeType = changeType,
            )
        }
        .take(3)

    if (topWeapons.isNotEmpty()) {
        return DashboardGlobalMetaPreview(
            status = DashboardMetaStatus.READY,
            mode = selectedMode,
            patchLabel = resolvedPatchLabel,
            catalogVersion = resolvedVersion,
            isOfflineCache = isOfflineCache,
            topWeapons = topWeapons,
        )
    }

    if (weapons.isNotEmpty()) {
        return DashboardGlobalMetaPreview(
            status = DashboardMetaStatus.EMPTY_FOR_MODE,
            mode = selectedMode,
            patchLabel = resolvedPatchLabel,
            catalogVersion = resolvedVersion,
            isOfflineCache = isOfflineCache,
        )
    }

    return when (bootstrapState) {
        is CatalogBootstrapState.Failed -> DashboardGlobalMetaPreview(
            status = DashboardMetaStatus.ERROR,
            mode = selectedMode,
            patchLabel = resolvedPatchLabel,
            catalogVersion = resolvedVersion,
            isOfflineCache = isOfflineCache,
            errorMessage = bootstrapState.reason,
        )

        is CatalogBootstrapState.Ready -> DashboardGlobalMetaPreview(
            status = DashboardMetaStatus.ERROR,
            mode = selectedMode,
            patchLabel = resolvedPatchLabel,
            catalogVersion = resolvedVersion,
            isOfflineCache = isOfflineCache,
            errorMessage = "Catalog reported ready with zero weapons.",
        )

        CatalogBootstrapState.Seeding -> DashboardGlobalMetaPreview(
            status = DashboardMetaStatus.LOADING,
            mode = selectedMode,
            patchLabel = resolvedPatchLabel,
            catalogVersion = resolvedVersion,
            isOfflineCache = isOfflineCache,
        )
    }
}

@EntryPoint
@InstallIn(SingletonComponent::class)
internal interface DashboardEntryPoint {
    fun knowledgeRepository(): KnowledgeRepository
    fun catalogRepository(): CatalogRepository
    fun seasonEventRepository(): SeasonEventRepository
    fun catalogSeeder(): OfficialCatalogSeeder
    fun catalogSyncRepository(): CatalogSyncRepository
}

@Composable
internal fun rememberDashboardRetryCatalogSeed(): () -> Unit {
    if (LocalInspectionMode.current) return {}
    val context = LocalContext.current.applicationContext
    val scope = rememberCoroutineScope()
    val seeder = remember(context) {
        runCatching {
            EntryPointAccessors.fromApplication(
                context,
                DashboardEntryPoint::class.java,
            ).catalogSeeder()
        }.getOrNull()
    } ?: return {}
    return remember(seeder, scope) {
        {
            scope.launch {
                seeder.retrySeed()
            }
        }
    }
}

@OptIn(ExperimentalCoroutinesApi::class)
@Composable
internal fun rememberDashboardLiveData(
    state: CompanionUiState,
): DashboardLiveData {
    val recentMaps = remember(state.recentMapIds) {
        val byId = GameCatalog.maps.associateBy(GameMap::id)
        state.recentMapIds.mapNotNull { byId[it] }
    }

    if (LocalInspectionMode.current) {
        return remember(recentMaps, state.selectedMode, state.gameContext.effectivePatchLabel) {
            DashboardLiveData(
                recentMaps = recentMaps,
                globalMetaPreview = DashboardGlobalMetaPreview(
                    status = DashboardMetaStatus.READY,
                    mode = state.selectedMode,
                    patchLabel = state.gameContext.effectivePatchLabel ?: "Season 1 Reloaded",
                    catalogVersion = OfficialCatalogSeeder.VERSION,
                    isOfflineCache = true,
                    topWeapons = listOf(
                        DashboardMetaWeaponItem(1, "axion", "Axion", "AR", "Long-Range · S-Tier", "BUFF"),
                        DashboardMetaWeaponItem(2, "ppsh-41", "PPSh-41", "SMG", "Close-Range · S-Tier", "BUFF"),
                        DashboardMetaWeaponItem(3, "patriot-xmr", "Patriot XMR", "AR", "All-Round · A-Tier", "BUFF"),
                    ),
                ),
            )
        }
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
    val catalogSeeder = entryPoint.catalogSeeder()
    val catalogSyncRepository = entryPoint.catalogSyncRepository()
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
        catalogSeeder,
        catalogSyncRepository,
        activeMapId,
        activeModeId,
        state.selectedMode,
        patchId,
        effectiveWatchPatchId,
        effectiveWatchModeId,
        state.favorites,
        state.recentWeaponIds,
        state.gameContext.effectivePatchLabel,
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

        val globalMetaFlow = catalogRepository.observeCatalogState().flatMapLatest { catalogState ->
            val targetPatchId = patchId.ifBlank {
                catalogState?.patchId?.takeIf { it.isNotBlank() } ?: OfficialCatalogSeeder.CURRENT_PATCH_ID
            }
            combine(
                catalogRepository.observeRankings(activeModeId, targetPatchId),
                catalogRepository.observeBuilds(activeModeId, targetPatchId),
                catalogRepository.observePatchChanges(),
                catalogSeeder.bootstrapState,
                catalogSyncRepository.observeSyncSnapshot(),
            ) { rankings, builds, patchChanges, bootstrapState, syncSnapshot ->
                GlobalMetaSnapshot(
                    catalogState = catalogState,
                    rankings = rankings,
                    builds = builds,
                    patchChanges = patchChanges,
                    bootstrapState = bootstrapState,
                    syncSnapshot = syncSnapshot,
                )
            }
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
                globalMetaPreview = buildDashboardGlobalMetaPreview(
                    selectedMode = state.selectedMode,
                    catalogState = null,
                    weapons = allWeapons,
                    rankings = emptyList(),
                    builds = emptyList(),
                    patchChanges = metaWatch.patchChanges,
                    bootstrapState = CatalogBootstrapState.Seeding,
                    syncSnapshot = null,
                    fallbackPatchLabel = state.gameContext.effectivePatchLabel.orEmpty(),
                ),
            )
        }

        combine(
            coreFlow,
            seasonEventRepository.observeEvents(),
            globalMetaFlow,
        ) { live, trackedEvents, globalMeta ->
            val weapons = live.weaponsById.values.toList()
            live.copy(
                trackedEvents = trackedEvents,
                globalMetaPreview = buildDashboardGlobalMetaPreview(
                    selectedMode = state.selectedMode,
                    catalogState = globalMeta.catalogState,
                    weapons = weapons,
                    rankings = globalMeta.rankings,
                    builds = globalMeta.builds,
                    patchChanges = globalMeta.patchChanges,
                    bootstrapState = globalMeta.bootstrapState,
                    syncSnapshot = globalMeta.syncSnapshot,
                    fallbackPatchLabel = state.gameContext.effectivePatchLabel.orEmpty(),
                ),
            )
        }
    }

    val data by liveFlow.collectAsStateWithLifecycle(
        initialValue = DashboardLiveData(recentMaps = recentMaps),
    )
    return data
}
