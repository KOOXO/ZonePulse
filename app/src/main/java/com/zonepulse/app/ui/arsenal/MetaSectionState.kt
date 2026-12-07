package com.zonepulse.app.ui.arsenal

import com.zonepulse.app.arsenal.BlueprintMetaEvaluator
import com.zonepulse.app.arsenal.BlueprintMetaVerdict
import com.zonepulse.app.arsenal.CommunityPulse
import com.zonepulse.app.data.prefs.SavedWeaponBlueprint

internal enum class MetaSection {
    OVERVIEW,
    WEAPONS,
    LOADOUTS,
    PATCH_RADAR,
}

internal enum class WeaponTrendFilter {
    ALL,
    BUFFS,
    NERFS,
    STABLE,
    APEX,
}

internal enum class LoadoutSourceFilter {
    ALL,
    CUSTOM,
    OFFICIAL,
}

internal data class WeaponTrendCounts(
    val all: Int,
    val buffs: Int,
    val nerfs: Int,
    val stable: Int,
    val apex: Int,
)

internal data class PartitionedBuilds(
    val roleFilteredCount: Int,
    val customBuilds: List<MetaBuildItem>,
    val officialBuilds: List<MetaBuildItem>,
    val filteredBuilds: List<MetaBuildItem>,
)

internal data class MetaOverviewMetrics(
    val rankedPickCount: Int,
    val buffCount: Int,
    val nerfCount: Int,
    val stableCount: Int,
    val apexCount: Int,
    val buildCount: Int,
    val favoriteBuildCountForMode: Int,
    val vaultCount: Int,
    val metaReadyVaultCount: Int,
    val watchedWeaponCount: Int,
    val totalPulseVotes: Int,
    val totalCommentCount: Int,
)

internal fun computeWeaponTrendCounts(weapons: List<MetaWeaponItem>): WeaponTrendCounts {
    var buffs = 0
    var nerfs = 0
    var stable = 0
    var apex = 0
    weapons.forEach { weapon ->
        val changeType = weapon.latestPatchChange?.changeType
        when {
            changeType.equals("BUFF", ignoreCase = true) -> buffs++
            changeType.equals("NERF", ignoreCase = true) -> nerfs++
            weapon.latestPatchChange == null -> stable++
        }
        if (weapon.compatibleApex.isNotEmpty()) {
            apex++
        }
    }
    return WeaponTrendCounts(
        all = weapons.size,
        buffs = buffs,
        nerfs = nerfs,
        stable = stable,
        apex = apex,
    )
}

internal fun filterWeapons(
    weapons: List<MetaWeaponItem>,
    role: MetaRoleFilter,
    trendFilter: WeaponTrendFilter,
    searchQuery: String,
): List<MetaWeaponItem> {
    val roleFiltered = if (role == MetaRoleFilter.ALL) {
        weapons
    } else {
        weapons.filter { it.defaultRole == role }
    }

    val trendFiltered = when (trendFilter) {
        WeaponTrendFilter.ALL -> roleFiltered
        WeaponTrendFilter.BUFFS -> roleFiltered.filter {
            it.latestPatchChange?.changeType.equals("BUFF", ignoreCase = true)
        }
        WeaponTrendFilter.NERFS -> roleFiltered.filter {
            it.latestPatchChange?.changeType.equals("NERF", ignoreCase = true)
        }
        WeaponTrendFilter.STABLE -> roleFiltered.filter {
            it.latestPatchChange == null
        }
        WeaponTrendFilter.APEX -> roleFiltered.filter {
            it.compatibleApex.isNotEmpty()
        }
    }

    val query = searchQuery.trim()
    if (query.isEmpty()) return trendFiltered

    return trendFiltered.filter { weapon ->
        weapon.name.contains(query, ignoreCase = true) ||
            weapon.weaponClass.contains(query, ignoreCase = true) ||
            weapon.latestPatchChange?.summary?.contains(query, ignoreCase = true) == true ||
            weapon.compatibleApex.any { apex ->
                apex.name.contains(query, ignoreCase = true) ||
                    apex.effect.contains(query, ignoreCase = true)
            } ||
            weapon.compatibleAttachments.any { att ->
                att.name.contains(query, ignoreCase = true)
            }
    }
}

internal fun partitionBuilds(
    builds: List<MetaBuildItem>,
    role: MetaRoleFilter,
    sourceFilter: LoadoutSourceFilter,
): PartitionedBuilds {
    val roleBuilds = if (role == MetaRoleFilter.ALL) {
        builds
    } else {
        builds.filter { it.roleFilter == role }
    }
    val customBuilds = roleBuilds.filter(MetaBuildItem::isUserCustom)
    val officialBuilds = roleBuilds.filterNot(MetaBuildItem::isUserCustom)
    val filteredBuilds = when (sourceFilter) {
        LoadoutSourceFilter.ALL -> roleBuilds
        LoadoutSourceFilter.CUSTOM -> customBuilds
        LoadoutSourceFilter.OFFICIAL -> officialBuilds
    }
    return PartitionedBuilds(
        roleFilteredCount = roleBuilds.size,
        customBuilds = customBuilds,
        officialBuilds = officialBuilds,
        filteredBuilds = filteredBuilds,
    )
}

internal fun computeMetaOverviewMetrics(
    catalogData: MetaCatalogUiData,
    savedBlueprints: List<SavedWeaponBlueprint>,
    favoriteBuildIds: Set<String>,
    watchedWeaponIds: Set<String>,
    weaponPulseVotes: Map<String, Int>,
    weaponComments: Map<String, List<CommunityComment>>,
): MetaOverviewMetrics {
    val counts = computeWeaponTrendCounts(catalogData.weapons)
    val modeBuildIds = catalogData.builds.mapTo(mutableSetOf(), MetaBuildItem::id)
    val favoriteCountForMode = favoriteBuildIds.count { it in modeBuildIds }
    val metaReadyVaultCount = savedBlueprints.count { blueprint ->
        val ref = findTopMetaReferenceForWeapon(blueprint.baseWeaponId, catalogData.builds)
        BlueprintMetaEvaluator.evaluate(blueprint, ref).verdict == BlueprintMetaVerdict.META_READY
    }
    val totalPulseVotes = catalogData.weapons.sumOf { weapon ->
        CommunityPulse.evaluate(weapon.id, weaponPulseVotes).totalVotes
    }
    val totalComments = weaponComments.values.sumOf(List<CommunityComment>::size)

    return MetaOverviewMetrics(
        rankedPickCount = catalogData.rankedWeapons.size,
        buffCount = counts.buffs,
        nerfCount = counts.nerfs,
        stableCount = counts.stable,
        apexCount = counts.apex,
        buildCount = catalogData.builds.size,
        favoriteBuildCountForMode = favoriteCountForMode,
        vaultCount = savedBlueprints.size,
        metaReadyVaultCount = metaReadyVaultCount,
        watchedWeaponCount = watchedWeaponIds.size,
        totalPulseVotes = totalPulseVotes,
        totalCommentCount = totalComments,
    )
}

internal fun rankWeaponsWithCommunityFeedback(
    weapons: List<MetaWeaponItem>,
    weaponComments: Map<String, List<CommunityComment>>,
    weaponPulseVotes: Map<String, Int>,
): List<MetaWeaponItem> {
    return weapons.sortedWith(
        compareByDescending<MetaWeaponItem> { weapon ->
            weaponComments[weapon.id].orEmpty().size
        }.thenByDescending { weapon ->
            CommunityPulse.evaluate(weapon.id, weaponPulseVotes).totalVotes
        }.thenByDescending { weapon ->
            if (weapon.latestPatchChange != null) 1 else 0
        },
    )
}
