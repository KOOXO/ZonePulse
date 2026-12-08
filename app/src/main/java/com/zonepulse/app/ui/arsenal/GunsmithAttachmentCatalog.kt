package com.zonepulse.app.ui.arsenal

internal enum class WeaponGunsmithClass {
    AR,
    SMG,
    LMG,
    SNIPER,
    DMR,
    SHOTGUN,
    PISTOL,
}

internal data class GunsmithDropdownOption(
    val name: String,
    val slotId: String,
    val effect: String,
    val existingAttachmentId: String? = null,
)

/**
 * Provides exclusively Modern Warfare 4 (MW4) Gunsmith attachment options sourced from
 * the verified project catalog and official MW4 Season 1 / Season 1 Reloaded presets.
 * Weapon-specific catalog attachments are always listed first (preserving their catalog ID),
 * followed by matching preset and MW4 weapon-class catalog attachments.
 */
internal object GunsmithAttachmentCatalog {

    private val slotDisplayOrder = listOf(
        GunsmithSlot.MUZZLE,
        GunsmithSlot.BARREL,
        GunsmithSlot.OPTIC,
        GunsmithSlot.UNDERBARREL,
        GunsmithSlot.MAGAZINE,
        GunsmithSlot.STOCK,
        GunsmithSlot.REAR_GRIP,
        GunsmithSlot.LASER,
        GunsmithSlot.AMMUNITION,
        GunsmithSlot.FIRE_MOD,
    )

    fun normalizeWeaponClass(weaponClass: String): WeaponGunsmithClass {
        val normalized = weaponClass.trim().uppercase()
        return when {
            normalized.contains("SMG") ||
                normalized.contains("SUBMACHINE") ||
                normalized == "MP" -> WeaponGunsmithClass.SMG
            normalized.contains("LMG") ||
                normalized.contains("LIGHT MACHINE") -> WeaponGunsmithClass.LMG
            normalized.contains("SNIPER") -> WeaponGunsmithClass.SNIPER
            normalized.contains("DMR") ||
                normalized.contains("MARKSMAN") ||
                normalized.contains("BATTLE") -> WeaponGunsmithClass.DMR
            normalized.contains("SHOTGUN") ||
                normalized.contains("SCHROT") -> WeaponGunsmithClass.SHOTGUN
            normalized.contains("PISTOL") ||
                normalized.contains("HANDGUN") -> WeaponGunsmithClass.PISTOL
            else -> WeaponGunsmithClass.AR
        }
    }

    fun slotsForWeapon(
        weapon: MetaWeaponItem?,
        extraPresetAttachments: List<MetaBuildAttachmentItem> = emptyList(),
    ): List<GunsmithSlot> {
        val extraCatalogSlots = weapon?.compatibleAttachments
            .orEmpty()
            .filterNot(MetaAttachmentOption::isApex)
            .mapNotNull { att ->
                GunsmithSlot.entries.firstOrNull { it.id.equals(att.slotId, ignoreCase = true) }
            }
        val extraBuildSlots = extraPresetAttachments
            .filterNot(MetaBuildAttachmentItem::isApex)
            .mapNotNull { att ->
                GunsmithSlot.entries.firstOrNull { it.id.equals(att.slotId, ignoreCase = true) }
            }
        return (slotDisplayOrder + extraCatalogSlots + extraBuildSlots)
            .distinct()
            .filter { slot ->
                optionsForWeaponSlot(weapon, slot, extraPresetAttachments).isNotEmpty()
            }
    }

    fun optionsForWeaponSlot(
        weapon: MetaWeaponItem?,
        slot: GunsmithSlot,
        extraPresetAttachments: List<MetaBuildAttachmentItem> = emptyList(),
    ): List<GunsmithDropdownOption> {
        val catalogOptions = weapon?.compatibleAttachments
            .orEmpty()
            .filter { !it.isApex && it.slotId.equals(slot.id, ignoreCase = true) }
            .map { att ->
                GunsmithDropdownOption(
                    name = att.name,
                    slotId = slot.id,
                    effect = att.effect,
                    existingAttachmentId = att.id,
                )
            }
        val presetOptions = extraPresetAttachments
            .filter { !it.isApex && it.slotId.equals(slot.id, ignoreCase = true) }
            .map { att ->
                GunsmithDropdownOption(
                    name = att.attachmentName,
                    slotId = slot.id,
                    effect = att.effect,
                    existingAttachmentId = att.attachmentId.takeIf { it.isNotBlank() },
                )
            }
        val gunsmithClass = normalizeWeaponClass(weapon?.weaponClass.orEmpty())
        val classPool = classAttachmentPool[gunsmithClass]?.get(slot).orEmpty()
        val seenNames = mutableSetOf<String>()
        val merged = mutableListOf<GunsmithDropdownOption>()
        (catalogOptions + presetOptions + classPool).forEach { option ->
            val key = option.name.trim().lowercase()
            if (key.isNotEmpty() && seenNames.add(key)) {
                merged += option
            }
        }
        return merged
    }

    private fun opt(
        slot: GunsmithSlot,
        name: String,
        effect: String,
        attachmentId: String,
    ): GunsmithDropdownOption =
        GunsmithDropdownOption(
            name = name,
            slotId = slot.id,
            effect = effect,
            existingAttachmentId = attachmentId,
        )

    private val sharedMw4Optics = listOf(
        opt(GunsmithSlot.OPTIC, "VLK Trimmer", "Offizielles MW4 Gunsmith-Visier", "vlk-trimmer"),
        opt(GunsmithSlot.OPTIC, "SZ Prima-4 Dot", "Offizielles MW4 Präzisions-Punktvisier", "sz-prima-4-dot"),
        opt(GunsmithSlot.OPTIC, "ZLR Type C", "Offizielles MW4 Gunsmith-Visier", "zlr-type-c"),
    )

    private val xrkClutchLaser = listOf(
        opt(GunsmithSlot.LASER, "XRK Clutch-LS", "Offizieller MW4 Gunsmith-Laser", "xrk-clutch-ls"),
    )

    private val classAttachmentPool: Map<WeaponGunsmithClass, Map<GunsmithSlot, List<GunsmithDropdownOption>>> =
        mapOf(
            WeaponGunsmithClass.AR to mapOf(
                GunsmithSlot.MUZZLE to listOf(
                    opt(GunsmithSlot.MUZZLE, "Bruen R12 Gen. 4", "Offizielle MW4 Patriot XMR Mündung", "bruen-r12-gen4"),
                ),
                GunsmithSlot.BARREL to listOf(
                    opt(GunsmithSlot.BARREL, "SO 898F 19", "Rückstoßkontrolle 10 % → 18 % (Season 1 Reloaded)", "so-898f-19"),
                    opt(GunsmithSlot.BARREL, "EXP Raid Tac 18.5\"", "Offizieller Breacher- / Assault-Lauf", "exp-raid-tac-18-5"),
                    opt(GunsmithSlot.BARREL, "18\" LE Crosswind", "Offizieller Assault-M4-Lauf", "barrel-18-le-crosswind"),
                ),
                GunsmithSlot.OPTIC to listOf(
                    opt(GunsmithSlot.OPTIC, "VLK Trimmer", "Offizielles MW4 Gunsmith-Visier", "vlk-trimmer"),
                    opt(GunsmithSlot.OPTIC, "Cronen R808", "Offizielles MW4 Assault-Visier", "cronen-r808"),
                    opt(GunsmithSlot.OPTIC, "SZ Prima-4 Dot", "Offizielles MW4 Präzisions-Punktvisier", "sz-prima-4-dot"),
                    opt(GunsmithSlot.OPTIC, "ZLR Type C", "Offizielles MW4 Gunsmith-Visier", "zlr-type-c"),
                ),
                GunsmithSlot.MAGAZINE to listOf(
                    opt(GunsmithSlot.MAGAZINE, "50 Round Drum Mag", "Erweitertes 50-Schuss-Trommelmagazin", "mag-50-drum"),
                    opt(GunsmithSlot.MAGAZINE, "60 Round Drum", "Erweitertes 60-Schuss-Trommelmagazin", "mag-60-drum"),
                ),
                GunsmithSlot.STOCK to listOf(
                    opt(GunsmithSlot.STOCK, "PF1 Fixed Stock", "Offizieller Assault-M4-Schaft", "pf1-fixed-stock"),
                ),
                GunsmithSlot.REAR_GRIP to listOf(
                    opt(GunsmithSlot.REAR_GRIP, "Schlager Attack-7 Grip", "Offizieller Patriot XMR Heckgriff", "schlager-attack-7-grip"),
                ),
                GunsmithSlot.LASER to xrkClutchLaser,
            ),
            WeaponGunsmithClass.SMG to mapOf(
                GunsmithSlot.MUZZLE to listOf(
                    opt(GunsmithSlot.MUZZLE, "1/2x28 Dual Port", "Offizielle Demolition PPSh-41 Mündung", "dual-port-1-2x28"),
                    opt(GunsmithSlot.MUZZLE, "212 LC40 Comp", "Offizieller Stalker-Kompensator", "comp-212-lc40"),
                    opt(GunsmithSlot.MUZZLE, "L980-S Comp", "Offizieller Sniper-Support-Kompensator", "l980-s-comp"),
                ),
                GunsmithSlot.OPTIC to listOf(
                    opt(GunsmithSlot.OPTIC, "SZ Prima-4 Dot", "Offizielles MW4 Präzisions-Punktvisier", "sz-prima-4-dot"),
                    opt(GunsmithSlot.OPTIC, "VLK Trimmer", "Offizielles MW4 Gunsmith-Visier", "vlk-trimmer"),
                    opt(GunsmithSlot.OPTIC, "ZLR Type C", "Offizielles MW4 Gunsmith-Visier", "zlr-type-c"),
                ),
                GunsmithSlot.MAGAZINE to listOf(
                    opt(GunsmithSlot.MAGAZINE, "50 Round Drum Mag", "Erweitertes 50-Schuss-Trommelmagazin", "mag-50-drum"),
                ),
                GunsmithSlot.STOCK to listOf(
                    opt(GunsmithSlot.STOCK, "MT-I5 Jinhwa", "Offizieller Demolition PPSh-41 Schaft", "mt-i5-jinhwa"),
                    opt(GunsmithSlot.STOCK, "Wire Stock", "Offizieller Sniper-Support-Schaft", "wire-stock"),
                ),
                GunsmithSlot.REAR_GRIP to listOf(
                    opt(GunsmithSlot.REAR_GRIP, "FSS Fireline Grip", "Offizieller Stalker-Heckgriff", "fss-fireline-grip"),
                ),
                GunsmithSlot.LASER to xrkClutchLaser,
            ),
            WeaponGunsmithClass.SNIPER to mapOf(
                GunsmithSlot.MUZZLE to listOf(
                    opt(GunsmithSlot.MUZZLE, "TT Solgae F7", "Offizielle MW4 Sniper-Mündung", "tt-solgae-f7"),
                ),
                GunsmithSlot.OPTIC to listOf(
                    opt(GunsmithSlot.OPTIC, "ZLR Type C", "Offizielles MW4 Gunsmith-Visier", "zlr-type-c"),
                    opt(GunsmithSlot.OPTIC, "VLK Trimmer", "Offizielles MW4 Gunsmith-Visier", "vlk-trimmer"),
                ),
                GunsmithSlot.STOCK to listOf(
                    opt(GunsmithSlot.STOCK, "TT G76-RP Stock", "Offizieller MW4 Sniper-Schaft", "tt-g76-rp-stock"),
                ),
                GunsmithSlot.LASER to xrkClutchLaser,
                GunsmithSlot.AMMUNITION to listOf(
                    opt(GunsmithSlot.AMMUNITION, "7.62x54mmR High Velocity", "Offizielle Sniper-High-Velocity-Munition", "ammo-762x54mmr-hv"),
                ),
            ),
            WeaponGunsmithClass.LMG to mapOf(
                GunsmithSlot.MUZZLE to listOf(
                    opt(GunsmithSlot.MUZZLE, "Bruen R12 Gen. 4", "Offizielle MW4 Mündungsbremse", "bruen-r12-gen4"),
                ),
                GunsmithSlot.OPTIC to listOf(
                    opt(GunsmithSlot.OPTIC, "Cronen R808", "Offizielles MW4 Assault-Visier", "cronen-r808"),
                    opt(GunsmithSlot.OPTIC, "VLK Trimmer", "Offizielles MW4 Gunsmith-Visier", "vlk-trimmer"),
                    opt(GunsmithSlot.OPTIC, "ZLR Type C", "Offizielles MW4 Gunsmith-Visier", "zlr-type-c"),
                ),
                GunsmithSlot.MAGAZINE to listOf(
                    opt(GunsmithSlot.MAGAZINE, "60 Round Drum", "Erweitertes 60-Schuss-Trommelmagazin", "mag-60-drum"),
                    opt(GunsmithSlot.MAGAZINE, "50 Round Drum Mag", "Erweitertes 50-Schuss-Trommelmagazin", "mag-50-drum"),
                ),
                GunsmithSlot.STOCK to listOf(
                    opt(GunsmithSlot.STOCK, "PF1 Fixed Stock", "Offizieller MW4 Stabilitäts-Schaft", "pf1-fixed-stock"),
                ),
                GunsmithSlot.REAR_GRIP to listOf(
                    opt(GunsmithSlot.REAR_GRIP, "Schlager Attack-7 Grip", "Offizieller MW4 Heckgriff", "schlager-attack-7-grip"),
                ),
                GunsmithSlot.LASER to xrkClutchLaser,
            ),
            WeaponGunsmithClass.DMR to mapOf(
                GunsmithSlot.MUZZLE to listOf(
                    opt(GunsmithSlot.MUZZLE, "TT Solgae F7", "Offizielle MW4 Präzisions-Mündung", "tt-solgae-f7"),
                    opt(GunsmithSlot.MUZZLE, "Bruen R12 Gen. 4", "Offizielle MW4 Mündungsbremse", "bruen-r12-gen4"),
                ),
                GunsmithSlot.OPTIC to listOf(
                    opt(GunsmithSlot.OPTIC, "ZLR Type C", "Offizielles MW4 Gunsmith-Visier", "zlr-type-c"),
                    opt(GunsmithSlot.OPTIC, "Cronen R808", "Offizielles MW4 Assault-Visier", "cronen-r808"),
                    opt(GunsmithSlot.OPTIC, "VLK Trimmer", "Offizielles MW4 Gunsmith-Visier", "vlk-trimmer"),
                ),
                GunsmithSlot.STOCK to listOf(
                    opt(GunsmithSlot.STOCK, "PF1 Fixed Stock", "Offizieller MW4 Stabilitäts-Schaft", "pf1-fixed-stock"),
                ),
                GunsmithSlot.REAR_GRIP to listOf(
                    opt(GunsmithSlot.REAR_GRIP, "Schlager Attack-7 Grip", "Offizieller MW4 Heckgriff", "schlager-attack-7-grip"),
                ),
                GunsmithSlot.LASER to xrkClutchLaser,
                GunsmithSlot.AMMUNITION to listOf(
                    opt(GunsmithSlot.AMMUNITION, "7.62x54mmR High Velocity", "Offizielle High-Velocity-Munition", "ammo-762x54mmr-hv"),
                ),
            ),
            WeaponGunsmithClass.SHOTGUN to mapOf(
                GunsmithSlot.OPTIC to sharedMw4Optics,
                GunsmithSlot.LASER to xrkClutchLaser,
            ),
            WeaponGunsmithClass.PISTOL to mapOf(
                GunsmithSlot.OPTIC to sharedMw4Optics,
                GunsmithSlot.LASER to xrkClutchLaser,
            ),
        )
}
