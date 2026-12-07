package com.zonepulse.app.arsenal

import com.zonepulse.app.data.MetaRankingEntity
import com.zonepulse.app.data.MetaScoreMeasurementEntity
import com.zonepulse.app.data.PatchChangeEntryEntity
import com.zonepulse.app.data.WeaponBuildEntity
import com.zonepulse.app.data.WeaponEntity

enum class WeaponPatchAlertType {
    NERF,
    BUFF,
}

data class WatchedWeaponStatus(
    val weaponId: String,
    val weaponName: String,
    val weaponClass: String,
    val latestChangeType: String? = null,
    val patchId: String? = null,
    val patchLabel: String? = null,
    val summary: String? = null,
    val metaScore: Int? = null,
    val tierLabel: String? = null,
    val rank: Int? = null,
    val previousMetaScore: Int? = null,
    val previousTierLabel: String? = null,
)

data class WeaponReplacementRecommendation(
    val weaponId: String,
    val weaponName: String,
    val weaponClass: String,
    val metaScore: Int?,
    val tierLabel: String?,
    val latestChangeType: String?,
)

data class WeaponPatchAlert(
    val weaponId: String,
    val weaponName: String,
    val weaponClass: String,
    val alertType: WeaponPatchAlertType,
    val patchId: String,
    val patchLabel: String,
    val summary: String,
    val currentScore: Int?,
    val previousScore: Int?,
    val currentTier: String?,
    val replacement: WeaponReplacementRecommendation? = null,
)

object WeaponPatchWatcher {

    fun evaluateWatchedWeapons(
        watchedWeaponIds: Set<String>,
        allWeaponStatuses: List<WatchedWeaponStatus>,
    ): List<WeaponPatchAlert> {
        if (watchedWeaponIds.isEmpty() || allWeaponStatuses.isEmpty()) return emptyList()

        val watchedClean = watchedWeaponIds.map { it.trim() }.filter { it.isNotEmpty() }.toSet()
        if (watchedClean.isEmpty()) return emptyList()

        return allWeaponStatuses
            .asSequence()
            .filter { it.weaponId in watchedClean }
            .mapNotNull { status ->
                val alertType = detectAlertType(status) ?: return@mapNotNull null
                val replacement = if (alertType == WeaponPatchAlertType.NERF) {
                    findBestReplacement(status, allWeaponStatuses)
                } else {
                    null
                }
                WeaponPatchAlert(
                    weaponId = status.weaponId,
                    weaponName = status.weaponName,
                    weaponClass = status.weaponClass,
                    alertType = alertType,
                    patchId = status.patchId.orEmpty(),
                    patchLabel = status.patchLabel.orEmpty(),
                    summary = status.summary.orEmpty(),
                    currentScore = status.metaScore,
                    previousScore = status.previousMetaScore,
                    currentTier = status.tierLabel,
                    replacement = replacement,
                )
            }
            .sortedWith(
                compareBy<WeaponPatchAlert>(
                    { if (it.alertType == WeaponPatchAlertType.NERF) 0 else 1 },
                    { it.weaponName.lowercase() },
                ),
            )
            .toList()
    }

    fun findBestReplacement(
        nerfedWeapon: WatchedWeaponStatus,
        allWeaponStatuses: List<WatchedWeaponStatus>,
    ): WeaponReplacementRecommendation? {
        val candidates = allWeaponStatuses.filter { candidate ->
            candidate.weaponId != nerfedWeapon.weaponId &&
                candidate.weaponClass.equals(nerfedWeapon.weaponClass, ignoreCase = true) &&
                !isNerfStatus(candidate)
        }
        val best = candidates.minWithOrNull(
            compareByDescending<WatchedWeaponStatus> { it.metaScore ?: Int.MIN_VALUE }
                .thenBy { if (it.latestChangeType.equals("BUFF", ignoreCase = true)) 0 else 1 }
                .thenBy { it.rank ?: Int.MAX_VALUE }
                .thenBy { it.weaponName.lowercase() },
        ) ?: return null

        return WeaponReplacementRecommendation(
            weaponId = best.weaponId,
            weaponName = best.weaponName,
            weaponClass = best.weaponClass,
            metaScore = best.metaScore,
            tierLabel = best.tierLabel,
            latestChangeType = best.latestChangeType,
        )
    }

    fun evaluateFromEntities(
        watchedWeaponIds: Set<String>,
        weapons: List<WeaponEntity>,
        patchChanges: List<PatchChangeEntryEntity>,
        rankings: List<MetaRankingEntity>,
        builds: List<WeaponBuildEntity>,
        measurements: List<MetaScoreMeasurementEntity>,
        targetPatchId: String? = null,
    ): List<WeaponPatchAlert> {
        if (watchedWeaponIds.isEmpty() || weapons.isEmpty()) return emptyList()

        val measurementsByBuildId = measurements.associateBy(MetaScoreMeasurementEntity::buildId)
        val buildsByWeaponId = builds
            .filterNot { it.evidenceType.equals("USER_CUSTOM", ignoreCase = true) }
            .groupBy(WeaponBuildEntity::weaponId)
        val rankingsByWeaponId = rankings
            .sortedBy(MetaRankingEntity::rank)
            .associateBy(MetaRankingEntity::weaponId)

        val scopedPatches = if (!targetPatchId.isNullOrBlank()) {
            val matching = patchChanges.filter { it.patchId == targetPatchId }
            matching.ifEmpty { patchChanges }
        } else {
            patchChanges
        }
        val latestPatchByWeaponId = scopedPatches
            .filter { !it.weaponId.isNullOrBlank() }
            .groupBy { it.weaponId!! }
            .mapValues { (_, entries) -> entries.first() }

        val statuses = weapons.map { weapon ->
            val ranking = rankingsByWeaponId[weapon.id]
            val primaryBuild = ranking?.primaryBuildId?.let { primaryId ->
                buildsByWeaponId[weapon.id]?.firstOrNull { it.id == primaryId }
            } ?: buildsByWeaponId[weapon.id]?.firstOrNull()

            val bestScore = buildsByWeaponId[weapon.id]
                .orEmpty()
                .mapNotNull { build ->
                    measurementsByBuildId[build.id]?.let { m ->
                        calculateMetaScore(
                            MetaScoreInputs(
                                damagePressure = m.damagePressure,
                                control = m.control,
                                handling = m.handling,
                                magazineUptime = m.magazineUptime,
                                roleFit = m.roleFit,
                            ),
                        )
                    }
                }
                .maxOrNull()
                ?: primaryBuild?.let { build ->
                    measurementsByBuildId[build.id]?.let { m ->
                        calculateMetaScore(
                            MetaScoreInputs(
                                damagePressure = m.damagePressure,
                                control = m.control,
                                handling = m.handling,
                                magazineUptime = m.magazineUptime,
                                roleFit = m.roleFit,
                            ),
                        )
                    }
                }

            val patch = latestPatchByWeaponId[weapon.id]
            WatchedWeaponStatus(
                weaponId = weapon.id,
                weaponName = weapon.name,
                weaponClass = weapon.weaponClass,
                latestChangeType = patch?.changeType,
                patchId = patch?.patchId,
                patchLabel = patch?.patchLabel,
                summary = patch?.summary,
                metaScore = bestScore,
                tierLabel = ranking?.tierLabel,
                rank = ranking?.rank,
            )
        }

        return evaluateWatchedWeapons(watchedWeaponIds, statuses)
    }

    private fun detectAlertType(status: WatchedWeaponStatus): WeaponPatchAlertType? {
        if (isNerfStatus(status)) return WeaponPatchAlertType.NERF
        if (isBuffStatus(status)) return WeaponPatchAlertType.BUFF
        return null
    }

    private fun isNerfStatus(status: WatchedWeaponStatus): Boolean {
        if (status.latestChangeType.equals("NERF", ignoreCase = true)) return true
        if (status.previousMetaScore != null && status.metaScore != null && status.metaScore < status.previousMetaScore) {
            return true
        }
        val prevTierRank = tierRank(status.previousTierLabel)
        val currTierRank = tierRank(status.tierLabel)
        return prevTierRank != null && currTierRank != null && currTierRank > prevTierRank
    }

    private fun isBuffStatus(status: WatchedWeaponStatus): Boolean {
        if (status.latestChangeType.equals("BUFF", ignoreCase = true)) return true
        if (status.previousMetaScore != null && status.metaScore != null && status.metaScore > status.previousMetaScore) {
            return true
        }
        val prevTierRank = tierRank(status.previousTierLabel)
        val currTierRank = tierRank(status.tierLabel)
        return prevTierRank != null && currTierRank != null && currTierRank < prevTierRank
    }

    private fun tierRank(rawTier: String?): Int? {
        val clean = rawTier?.trim()?.uppercase()?.takeIf { it.isNotEmpty() } ?: return null
        return when {
            clean.startsWith("S") -> 0
            clean.startsWith("A") -> 1
            clean.startsWith("B") -> 2
            clean.startsWith("C") -> 3
            clean.startsWith("D") -> 4
            else -> null
        }
    }
}
