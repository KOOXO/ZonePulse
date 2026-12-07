package com.zonepulse.app.ui.arsenal

import com.zonepulse.app.data.GameMode

private const val BATTLE_ROYALE_URL =
    "https://ggranked.com/games/call-of-duty-warzone/modes/battle-royale/meta?slice=br&sort=rank"
private const val RESURGENCE_URL =
    "https://ggranked.com/games/call-of-duty-warzone/modes/resurgence/meta?slice=resurgence&sort=tier"

// Non-commercial development sample only. Do not copy this dataset into release sources.
private val snapshots = mapOf(
    GameMode.BattleRoyale to snapshot(
        checkedAt = "2026-12-04",
        sourceUpdatedAtUtc = "2026-12-04T03:06:00Z",
        sampleSize = 3_491,
        sourceUrl = BATTLE_ROYALE_URL,
        weapons = listOf(
            "Axion" to "AR", "PPSh-41" to "SMG", "Cronen Osprey" to "AR",
            "WZ.55 Striga" to "SMG", "Krait P68" to "Pistol", "CSG-35" to "SMG",
            "KG-7 Vulcan" to "Sniper", "Patriot XMR" to "AR", "M4" to "AR",
            "HAN 86" to "AR", "VEL 46" to "SMG", "ISO Nightshade" to "SMG",
            "X-58 Nyx" to "SMG", "Mosin-Nagant" to "Marksman", "Sang 9mm" to "Pistol",
            "Kastov 762" to "AR", "Cronen Squall" to "AR", "Hyeon Burst" to "AR",
            "Astaroth .57" to "Sniper", "Rezi 12" to "Shotgun", "JAK 12" to "Shotgun",
            "FiNN LMG" to "LMG", "Oden" to "AR", "Signal 50" to "Sniper",
        ),
    ),
    GameMode.Resurgence to snapshot(
        checkedAt = "2026-12-04",
        sourceUpdatedAtUtc = "2026-12-04T20:06:00Z",
        sampleSize = 7_293,
        sourceUrl = RESURGENCE_URL,
        weapons = listOf(
            "Axion" to "AR", "PPSh-41" to "SMG", "CSG-35" to "SMG",
            "Cronen Osprey" to "AR", "VEL 46" to "SMG", "WZ.55 Striga" to "SMG",
            "Patriot XMR" to "AR", "ISO Nightshade" to "SMG", "M4" to "AR",
            "HAN 86" to "AR", "Mosin-Nagant" to "Marksman", "X-58 Nyx" to "SMG",
            "Sang 9mm" to "Pistol", "Kastov 762" to "AR", "Krait P68" to "Pistol",
            "KG-7 Vulcan" to "Sniper", "Cronen Squall" to "AR", "Hyeon Burst" to "AR",
            "Rezi 12" to "Shotgun", "JAK 12" to "Shotgun", "FiNN LMG" to "LMG",
            "Oden" to "AR", "APOC-338" to "LMG", "Astaroth .57" to "Sniper",
        ),
    ),
)

internal fun metaWeaponBoard(mode: GameMode, role: MetaRoleFilter): MetaWeaponBoard {
    val snapshot = snapshots[mode] ?: return MetaWeaponBoard(emptyList(), emptyList(), null)
    val eligible = if (role == MetaRoleFilter.ALL) snapshot.weapons
    else snapshot.weapons.filter { role in it.roles }
    return MetaWeaponBoard(eligible.take(5), eligible.drop(5), snapshot)
}

private fun snapshot(
    checkedAt: String,
    sourceUpdatedAtUtc: String,
    sampleSize: Int,
    sourceUrl: String,
    weapons: List<Pair<String, String>>,
) = MetaWeaponSnapshot(
    publisher = "GGRanked community snapshot",
    checkedAt = checkedAt,
    sourceUpdatedAtUtc = sourceUpdatedAtUtc,
    patchLabel = "Season 1 Reloaded",
    sampleSize = sampleSize,
    sourceUrl = sourceUrl,
    weapons = weapons.mapIndexed { index, (name, weaponClass) ->
        MetaWeaponPick(
            id = "${name.lowercase().replace(' ', '-')}-${index + 1}",
            name = name,
            weaponClass = weaponClass,
            snapshotRank = index + 1,
            roles = when (weaponClass) {
                "AR", "LMG" -> setOf(MetaRoleFilter.LONG_RANGE)
                "SMG", "Shotgun", "Pistol" -> setOf(MetaRoleFilter.CLOSE)
                "Sniper", "Marksman" -> setOf(MetaRoleFilter.SNIPER_SUPPORT)
                else -> emptySet()
            },
        )
    },
)
