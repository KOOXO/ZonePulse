package com.zonepulse.app.ui.arsenal

enum class MuzzleAttachmentStyle {
    NONE,
    SUPPRESSOR,
    COMPENSATOR,
}

enum class OpticAttachmentStyle {
    NONE,
    RED_DOT,
    SCOPE,
}

enum class UnderbarrelAttachmentStyle {
    NONE,
    VERTICAL_GRIP,
    ANGLED_GRIP,
}

enum class MagazineAttachmentStyle {
    STANDARD,
    EXTENDED,
    DRUM,
}

/**
 * Deterministic visual attachment descriptor derived from a loadout's slot/name pairs.
 * Used purely for custom vector Gunsmith blueprints without external assets.
 */
data class WeaponBlueprintAttachments(
    val muzzleStyle: MuzzleAttachmentStyle = MuzzleAttachmentStyle.NONE,
    val opticStyle: OpticAttachmentStyle = OpticAttachmentStyle.NONE,
    val underbarrelStyle: UnderbarrelAttachmentStyle = UnderbarrelAttachmentStyle.NONE,
    val magazineStyle: MagazineAttachmentStyle = MagazineAttachmentStyle.STANDARD,
    val hasLongBarrel: Boolean = false,
    val hasLaser: Boolean = false,
    val hasCustomStock: Boolean = false,
    val hasApexConversion: Boolean = false,
) {
    val activeModuleCount: Int
        get() = listOf(
            muzzleStyle != MuzzleAttachmentStyle.NONE,
            opticStyle != OpticAttachmentStyle.NONE,
            underbarrelStyle != UnderbarrelAttachmentStyle.NONE,
            magazineStyle != MagazineAttachmentStyle.STANDARD,
            hasLongBarrel,
            hasLaser,
            hasCustomStock,
            hasApexConversion,
        ).count { it }

    companion object {
        private val SUPPRESSOR_KEYWORDS = listOf(
            "suppressor",
            "silencer",
            "schalldämpfer",
            "schalldaempfer",
            "monolithic",
            "spiritfire",
            "whisper",
            "shadowstrike",
            "sonic",
        )

        private val SCOPE_KEYWORDS = listOf(
            "scope",
            "vlk",
            "zoom",
            "sniper",
            "thermal",
            "variable",
            "hybrid",
            "magnif",
            "3.4x",
            "4x",
            "6x",
            "8x",
            "10x",
            "12x",
            "13x",
            "rangefinder",
            "zielfernrohr",
        )

        private val ANGLED_GRIP_KEYWORDS = listOf(
            "angled",
            "angle",
            "handstop",
            "skewed",
            "brace",
            "bipod",
            "zweibein",
            "schräg",
            "schraeg",
            "kimura",
            "dr-6",
            "phantom",
        )

        private val DRUM_MAG_KEYWORDS = listOf(
            "drum",
            "trommel",
            "box",
            "belt",
            "60",
            "75",
            "100",
            "150",
            "200",
        )

        fun fromAttachments(attachments: List<Pair<String, String>>): WeaponBlueprintAttachments {
            if (attachments.isEmpty()) return WeaponBlueprintAttachments()

            var muzzleStyle = MuzzleAttachmentStyle.NONE
            var opticStyle = OpticAttachmentStyle.NONE
            var underbarrelStyle = UnderbarrelAttachmentStyle.NONE
            var magazineStyle = MagazineAttachmentStyle.STANDARD
            var hasLongBarrel = false
            var hasLaser = false
            var hasCustomStock = false
            var hasApexConversion = false

            attachments.forEach { (rawSlot, rawName) ->
                val slot = rawSlot.trim().uppercase()
                val name = rawName.trim()
                val lowerName = name.lowercase()
                if (slot.isEmpty() || name.isEmpty()) return@forEach

                when {
                    slot == "APEX" || lowerName.contains("apex") || lowerName.contains("conversion") -> {
                        hasApexConversion = true
                    }

                    slot == "MUZZLE" || slot == "MÜNDUNG" -> {
                        muzzleStyle = if (SUPPRESSOR_KEYWORDS.any { it in lowerName }) {
                            MuzzleAttachmentStyle.SUPPRESSOR
                        } else {
                            MuzzleAttachmentStyle.COMPENSATOR
                        }
                    }

                    slot == "OPTIC" || slot == "VISIER" -> {
                        opticStyle = if (SCOPE_KEYWORDS.any { it in lowerName }) {
                            OpticAttachmentStyle.SCOPE
                        } else {
                            OpticAttachmentStyle.RED_DOT
                        }
                    }

                    slot == "UNDERBARREL" || slot == "UNTERLAUF" -> {
                        underbarrelStyle = if (ANGLED_GRIP_KEYWORDS.any { it in lowerName }) {
                            UnderbarrelAttachmentStyle.ANGLED_GRIP
                        } else {
                            UnderbarrelAttachmentStyle.VERTICAL_GRIP
                        }
                    }

                    slot == "MAGAZINE" || slot == "MAGAZIN" -> {
                        magazineStyle = if (DRUM_MAG_KEYWORDS.any { it in lowerName }) {
                            MagazineAttachmentStyle.DRUM
                        } else {
                            MagazineAttachmentStyle.EXTENDED
                        }
                    }

                    slot == "BARREL" || slot == "LAUF" -> {
                        if (!lowerName.contains("short") && !lowerName.contains("kurz")) {
                            hasLongBarrel = true
                        }
                    }

                    slot == "LASER" -> {
                        hasLaser = true
                    }

                    slot == "STOCK" || slot == "SCHAFT" -> {
                        if (!lowerName.contains("no stock") && !lowerName.contains("ohne schaft")) {
                            hasCustomStock = true
                        }
                    }
                }
            }

            return WeaponBlueprintAttachments(
                muzzleStyle = muzzleStyle,
                opticStyle = opticStyle,
                underbarrelStyle = underbarrelStyle,
                magazineStyle = magazineStyle,
                hasLongBarrel = hasLongBarrel,
                hasLaser = hasLaser,
                hasCustomStock = hasCustomStock,
                hasApexConversion = hasApexConversion,
            )
        }

        internal fun fromBuildAttachments(
            attachments: List<MetaBuildAttachmentItem>,
        ): WeaponBlueprintAttachments {
            if (attachments.isEmpty()) return WeaponBlueprintAttachments()
            val mapped = fromAttachments(
                attachments.map { it.slotId to it.attachmentName },
            )
            return if (!mapped.hasApexConversion && attachments.any(MetaBuildAttachmentItem::isApex)) {
                mapped.copy(hasApexConversion = true)
            } else {
                mapped
            }
        }
    }
}
