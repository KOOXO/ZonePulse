package com.zonepulse.app.ui.intel

import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.zonepulse.app.R
import com.zonepulse.app.data.CatalogRepository
import com.zonepulse.app.data.knowledge.BunkerIntelRecord
import com.zonepulse.app.data.knowledge.KnowledgeDataOrigin
import com.zonepulse.app.data.knowledge.KnowledgeRepository
import com.zonepulse.app.data.knowledge.MapZoneRecord
import com.zonepulse.app.data.knowledge.PoiCategory
import com.zonepulse.app.data.knowledge.PoiRecord
import com.zonepulse.app.data.prefs.UserStateRepository
import com.zonepulse.app.events.SeasonEventRepository
import com.zonepulse.app.events.TrackedSeasonEvent
import com.zonepulse.app.scanner.HistoricalScanReevaluator
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.flow.combine
import java.util.Locale

internal enum class IntelCategoryFilter(@StringRes val labelRes: Int) {
    ALL(R.string.intel_cat_all),
    BUNKERS(R.string.intel_cat_bunkers),
    LANDMARKS(R.string.intel_cat_landmarks),
    ZONES(R.string.intel_cat_zones),
}

internal enum class IntelOriginFilter(
    @StringRes val labelRes: Int,
    val origin: KnowledgeDataOrigin?,
) {
    ALL(R.string.intel_origin_all, null),
    OFFICIAL(R.string.trust_origin_official, KnowledgeDataOrigin.OFFICIAL),
    COMMUNITY(R.string.trust_origin_community, KnowledgeDataOrigin.COMMUNITY_CURATED),
    USER_PIN(R.string.trust_origin_user_observation, KnowledgeDataOrigin.USER_OBSERVATION),
    AI_CANDIDATE(R.string.trust_origin_ai_unverified, KnowledgeDataOrigin.AI_UNVERIFIED),
}

internal data class IntelPoiEntry(
    val poi: PoiRecord,
    val bunkerIntel: List<BunkerIntelRecord>,
) {
    val isBunkerRelated: Boolean
        get() = bunkerIntel.isNotEmpty() || poi.category in BUNKER_CATEGORIES

    companion object {
        val BUNKER_CATEGORIES = setOf(
            PoiCategory.BUNKER,
            PoiCategory.ACCESS_SYSTEM,
            PoiCategory.KEYCARD_DOOR,
            PoiCategory.SECRET_ROOM,
        )
    }
}

internal data class IntelHubLiveData(
    val poiEntries: List<IntelPoiEntry> = emptyList(),
    val mapZones: List<MapZoneRecord> = emptyList(),
    val trackedEvents: List<TrackedSeasonEvent> = emptyList(),
)

internal data class FilteredIntelResult(
    val pois: List<IntelPoiEntry>,
    val zones: List<MapZoneRecord>,
)

@EntryPoint
@InstallIn(SingletonComponent::class)
internal interface IntelHubEntryPoint {
    fun knowledgeRepository(): KnowledgeRepository
    fun userStateRepository(): UserStateRepository
    fun historicalScanReevaluator(): HistoricalScanReevaluator
    fun catalogRepository(): CatalogRepository
    fun seasonEventRepository(): SeasonEventRepository
}

@Composable
internal fun rememberIntelHubEntryPoint(): IntelHubEntryPoint? {
    if (LocalInspectionMode.current) return null
    val context = LocalContext.current.applicationContext
    return remember(context) {
        runCatching {
            EntryPointAccessors.fromApplication(
                context,
                IntelHubEntryPoint::class.java,
            )
        }.getOrNull()
    }
}

@Composable
internal fun rememberIntelHubLiveData(
    activePatchId: String?,
    entryPoint: IntelHubEntryPoint? = rememberIntelHubEntryPoint(),
): IntelHubLiveData {
    if (LocalInspectionMode.current || entryPoint == null) {
        return remember { IntelHubLiveData() }
    }
    val knowledgeRepository = entryPoint.knowledgeRepository()
    val seasonEventRepository = entryPoint.seasonEventRepository()
    val liveFlow = remember(knowledgeRepository, seasonEventRepository, activePatchId) {
        combine(
            knowledgeRepository.observeAllPois(),
            knowledgeRepository.observeAllBunkersWithPoi(activePatchId = activePatchId),
            knowledgeRepository.observeAllMapZones(),
            seasonEventRepository.observeEvents(),
        ) { allPois, bunkers, zones, trackedEvents ->
            val intelByPoi = bunkers.associate { bunker ->
                bunker.poi.id to (
                    bunker.intel.officialVerified +
                        bunker.intel.communityCurated +
                        bunker.intel.unverifiedObservations
                    )
            }
            IntelHubLiveData(
                poiEntries = allPois.map { poi ->
                    IntelPoiEntry(
                        poi = poi,
                        bunkerIntel = intelByPoi[poi.id].orEmpty(),
                    )
                },
                mapZones = zones,
                trackedEvents = trackedEvents,
            )
        }
    }
    val data by liveFlow.collectAsStateWithLifecycle(initialValue = IntelHubLiveData())
    return data
}

internal fun filterIntelEntries(
    data: IntelHubLiveData,
    query: String,
    activeMapOnly: Boolean,
    activeMapId: String,
    activeModeId: String,
    categoryFilter: IntelCategoryFilter,
    originFilter: IntelOriginFilter,
): FilteredIntelResult {
    val cleanQuery = query.trim().lowercase(Locale.ROOT)
    val requiredOrigin = originFilter.origin

    val filteredPois = if (categoryFilter == IntelCategoryFilter.ZONES) {
        emptyList()
    } else {
        data.poiEntries.filter { entry ->
            val poi = entry.poi
            if (activeMapOnly && (poi.mapId != activeMapId || !poi.modeId.equals(activeModeId, ignoreCase = true))) {
                return@filter false
            }
            when (categoryFilter) {
                IntelCategoryFilter.ALL -> Unit
                IntelCategoryFilter.BUNKERS -> if (!entry.isBunkerRelated) return@filter false
                IntelCategoryFilter.LANDMARKS -> if (entry.isBunkerRelated) return@filter false
                IntelCategoryFilter.ZONES -> return@filter false
            }
            if (requiredOrigin != null) {
                val poiMatchesOrigin = poi.dataOrigin == requiredOrigin
                val intelMatchesOrigin = entry.bunkerIntel.any { it.dataOrigin == requiredOrigin }
                if (!poiMatchesOrigin && !intelMatchesOrigin) return@filter false
            }
            if (cleanQuery.isNotEmpty()) {
                val matchesPoi = poi.name.lowercase(Locale.ROOT).contains(cleanQuery) ||
                    poi.sector.lowercase(Locale.ROOT).contains(cleanQuery) ||
                    poi.category.name.lowercase(Locale.ROOT).contains(cleanQuery) ||
                    poi.notes.lowercase(Locale.ROOT).contains(cleanQuery)
                val matchesIntel = entry.bunkerIntel.any { intel ->
                    intel.accessCode.lowercase(Locale.ROOT).contains(cleanQuery) ||
                        intel.instructions.lowercase(Locale.ROOT).contains(cleanQuery) ||
                        intel.accessType.name.lowercase(Locale.ROOT).contains(cleanQuery)
                }
                if (!matchesPoi && !matchesIntel) return@filter false
            }
            true
        }
    }

    val filteredZones = if (categoryFilter != IntelCategoryFilter.ALL && categoryFilter != IntelCategoryFilter.ZONES) {
        emptyList()
    } else {
        data.mapZones.filter { zone ->
            if (activeMapOnly && (zone.mapId != activeMapId || !zone.modeId.equals(activeModeId, ignoreCase = true))) {
                return@filter false
            }
            if (requiredOrigin != null && zone.dataOrigin != requiredOrigin) {
                return@filter false
            }
            if (cleanQuery.isNotEmpty()) {
                val matchesZone = zone.name.lowercase(Locale.ROOT).contains(cleanQuery) ||
                    zone.zoneType.name.lowercase(Locale.ROOT).contains(cleanQuery) ||
                    zone.notes.lowercase(Locale.ROOT).contains(cleanQuery)
                if (!matchesZone) return@filter false
            }
            true
        }
    }

    return FilteredIntelResult(
        pois = filteredPois,
        zones = filteredZones,
    )
}
