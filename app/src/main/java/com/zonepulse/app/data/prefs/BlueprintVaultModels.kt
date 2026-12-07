package com.zonepulse.app.data.prefs

enum class BlueprintSource {
    SHOP,
    BATTLE_PASS,
    EVENT,
    CUSTOM,
    ;

    companion object {
        fun fromName(raw: String?): BlueprintSource =
            entries.firstOrNull { it.name.equals(raw?.trim(), ignoreCase = true) } ?: CUSTOM
    }
}

/**
 * Saved weapon blueprint stored in the operator's vault ("Mein Tresor").
 * [attachments] maps normalized Gunsmith slot IDs (e.g., "MUZZLE", "OPTIC") to attachment names.
 */
data class SavedWeaponBlueprint(
    val id: String,
    val blueprintName: String,
    val baseWeaponId: String,
    val baseWeaponName: String,
    val weaponClass: String,
    val source: BlueprintSource = BlueprintSource.CUSTOM,
    val attachments: Map<String, String> = emptyMap(),
    val savedAtEpochMs: Long = 0L,
)
