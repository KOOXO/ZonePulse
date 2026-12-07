package com.zonepulse.app.arsenal

import com.zonepulse.app.data.prefs.SavedWeaponBlueprint
import java.util.Locale
import kotlin.math.roundToInt

enum class BlueprintMetaVerdict {
    META_READY,
    SOLID_BASE,
    COSMETIC_ONLY,
    NO_META_REFERENCE,
}

data class BlueprintMetaReference(
    val buildId: String,
    val buildLabel: String,
    val weaponId: String,
    val slots: Map<String, String>,
)

data class BlueprintSlotMatch(
    val slotId: String,
    val attachmentName: String,
)

data class BlueprintSwapRecommendation(
    val slotId: String,
    val currentAttachment: String?,
    val recommendedAttachment: String,
)

data class BlueprintMetaEvaluation(
    val baseWeaponId: String,
    val referenceBuildLabel: String?,
    val matchedSlotCount: Int,
    val totalEvaluatedSlots: Int,
    val matchPercent: Int,
    val matchingSlots: List<BlueprintSlotMatch>,
    val swapRecommendations: List<BlueprintSwapRecommendation>,
    val verdict: BlueprintMetaVerdict,
)

/**
 * Deterministic Meta comparison engine for weapon blueprints.
 * Strict safety rule: if no current Meta reference loadout exists for [baseWeaponId],
 * always returns [BlueprintMetaVerdict.NO_META_REFERENCE] without guessing or inventing values.
 */
object BlueprintMetaEvaluator {

    private val NON_ALNUM_REGEX = Regex("[^a-z0-9]+")
    private val MULTI_SPACE_REGEX = Regex("\\s+")

    fun evaluate(
        blueprint: SavedWeaponBlueprint,
        reference: BlueprintMetaReference?,
    ): BlueprintMetaEvaluation = evaluate(
        attachments = blueprint.attachments,
        baseWeaponId = blueprint.baseWeaponId,
        reference = reference,
    )

    fun evaluate(
        attachments: Map<String, String>,
        baseWeaponId: String,
        reference: BlueprintMetaReference?,
    ): BlueprintMetaEvaluation {
        val cleanWeaponId = baseWeaponId.trim()
        if (
            reference == null ||
            cleanWeaponId.isEmpty() ||
            !reference.weaponId.trim().equals(cleanWeaponId, ignoreCase = true)
        ) {
            return noMetaReferenceResult(cleanWeaponId)
        }

        val normalizedRefSlots = linkedMapOf<String, String>()
        reference.slots.forEach { (rawSlot, rawAttachment) ->
            val slot = normalizeSlotId(rawSlot)
            val attachment = rawAttachment.trim()
            if (slot.isNotEmpty() && attachment.isNotEmpty()) {
                normalizedRefSlots.putIfAbsent(slot, attachment)
            }
        }

        if (normalizedRefSlots.isEmpty()) {
            return noMetaReferenceResult(cleanWeaponId)
        }

        val normalizedBlueprintSlots = linkedMapOf<String, String>()
        attachments.forEach { (rawSlot, rawAttachment) ->
            val slot = normalizeSlotId(rawSlot)
            val attachment = rawAttachment.trim()
            if (slot.isNotEmpty() && attachment.isNotEmpty()) {
                normalizedBlueprintSlots.putIfAbsent(slot, attachment)
            }
        }

        val matches = mutableListOf<BlueprintSlotMatch>()
        val swaps = mutableListOf<BlueprintSwapRecommendation>()

        normalizedRefSlots.forEach { (slotId, recommendedRaw) ->
            val currentRaw = normalizedBlueprintSlots[slotId]
            val recommendedNorm = normalizeAttachmentName(recommendedRaw)
            val currentNorm = currentRaw?.let(::normalizeAttachmentName).orEmpty()

            if (currentNorm.isNotEmpty() && currentNorm == recommendedNorm) {
                matches += BlueprintSlotMatch(
                    slotId = slotId,
                    attachmentName = recommendedRaw,
                )
            } else {
                swaps += BlueprintSwapRecommendation(
                    slotId = slotId,
                    currentAttachment = currentRaw,
                    recommendedAttachment = recommendedRaw,
                )
            }
        }

        val totalSlots = normalizedRefSlots.size
        val matchedCount = matches.size
        val matchPercent = ((matchedCount * 100.0) / totalSlots)
            .roundToInt()
            .coerceIn(0, 100)

        val verdict = when {
            matchPercent >= 80 -> BlueprintMetaVerdict.META_READY
            matchPercent >= 40 -> BlueprintMetaVerdict.SOLID_BASE
            else -> BlueprintMetaVerdict.COSMETIC_ONLY
        }

        return BlueprintMetaEvaluation(
            baseWeaponId = cleanWeaponId,
            referenceBuildLabel = reference.buildLabel.trim().ifEmpty { null },
            matchedSlotCount = matchedCount,
            totalEvaluatedSlots = totalSlots,
            matchPercent = matchPercent,
            matchingSlots = matches,
            swapRecommendations = swaps,
            verdict = verdict,
        )
    }

    fun normalizeSlotId(rawSlot: String): String {
        val compact = rawSlot.trim()
            .uppercase(Locale.ROOT)
            .replace('-', '_')
            .replace(' ', '_')
        return when (compact) {
            "MÜNDUNG", "MUENDUNG", "MUZZLE" -> "MUZZLE"
            "VISIER", "OPTIK", "OPTIC" -> "OPTIC"
            "LAUF", "BARREL" -> "BARREL"
            "UNTERLAUF", "UNDERBARREL" -> "UNDERBARREL"
            "MAGAZIN", "MAG", "MAGAZINE" -> "MAGAZINE"
            "HECKGRIFF", "REAR_GRIP", "REARGRIP" -> "REAR_GRIP"
            "SCHAFT", "STOCK" -> "STOCK"
            "LASER" -> "LASER"
            "MUNITION", "AMMO", "AMMUNITION" -> "AMMUNITION"
            "FEUERMODUS", "FIRE_MOD", "FIREMOD" -> "FIRE_MOD"
            "APEX", "UMBAU", "CONVERSION" -> "APEX"
            else -> compact
        }
    }

    fun normalizeAttachmentName(rawName: String): String {
        val lower = rawName.trim()
            .lowercase(Locale.ROOT)
            .replace("ä", "ae")
            .replace("ö", "oe")
            .replace("ü", "ue")
            .replace("ß", "ss")
        return NON_ALNUM_REGEX
            .replace(lower, " ")
            .let { MULTI_SPACE_REGEX.replace(it, " ") }
            .trim()
    }

    private fun noMetaReferenceResult(baseWeaponId: String): BlueprintMetaEvaluation =
        BlueprintMetaEvaluation(
            baseWeaponId = baseWeaponId,
            referenceBuildLabel = null,
            matchedSlotCount = 0,
            totalEvaluatedSlots = 0,
            matchPercent = 0,
            matchingSlots = emptyList(),
            swapRecommendations = emptyList(),
            verdict = BlueprintMetaVerdict.NO_META_REFERENCE,
        )
}
