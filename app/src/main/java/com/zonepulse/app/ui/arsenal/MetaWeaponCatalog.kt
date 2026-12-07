package com.zonepulse.app.ui.arsenal

import java.time.LocalDate
import java.time.temporal.ChronoUnit

internal data class MetaWeaponPick(
    val id: String,
    val name: String,
    val weaponClass: String,
    val snapshotRank: Int,
    val roles: Set<MetaRoleFilter>,
    val zonePulseScore: Int? = null,
)

internal data class MetaWeaponSnapshot(
    val publisher: String,
    val checkedAt: String,
    val sourceUpdatedAtUtc: String,
    val patchLabel: String,
    val sampleSize: Int,
    val sourceUrl: String,
    val weapons: List<MetaWeaponPick>,
)

internal data class MetaWeaponBoard(
    val topFive: List<MetaWeaponPick>,
    val remaining: List<MetaWeaponPick>,
    val snapshot: MetaWeaponSnapshot?,
) {
    val hasCurrentSnapshot: Boolean
        get() = snapshot?.let { isMetaSnapshotFresh(it.checkedAt, LocalDate.now()) } == true
}

internal fun isMetaSnapshotFresh(
    checkedAt: String,
    today: LocalDate = LocalDate.now(),
): Boolean {
    val snapshotDate = runCatching { LocalDate.parse(checkedAt) }.getOrNull() ?: return false
    val ageInDays = ChronoUnit.DAYS.between(snapshotDate, today)
    return ageInDays in 0..2
}
