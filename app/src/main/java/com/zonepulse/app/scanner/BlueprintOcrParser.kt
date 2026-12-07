package com.zonepulse.app.scanner

import com.zonepulse.app.arsenal.BlueprintMetaEvaluator
import java.util.Locale

data class CatalogWeaponHint(
    val id: String,
    val name: String,
    val weaponClass: String,
)

data class CatalogAttachmentHint(
    val id: String,
    val name: String,
    val slotId: String,
)

data class BlueprintOcrParseResult(
    val blueprintName: String,
    val matchedWeapon: CatalogWeaponHint?,
    val detectedAttachments: Map<String, String>,
    val unrecognizedLines: List<String>,
)

/**
 * Extracts weapon, Gunsmith slot attachments, and a suggested blueprint title from OCR text.
 * Pure Kotlin so it runs identically in unit tests and Compose UI.
 */
object BlueprintOcrParser {

    private val SEGMENT_SPLIT_REGEX = Regex("[\\r\\n•|]+|//")
    private val NOISE_PREFIX_REGEX = Regex("^(?:OCR MATCH|META SCORE \\d+|SEKTOR [A-Z0-9]+|SECTOR [A-Z0-9]+)\\s*[:\\-]?\\s*", RegexOption.IGNORE_CASE)

    fun parse(
        rawText: String,
        weapons: List<CatalogWeaponHint>,
        catalogAttachments: List<CatalogAttachmentHint>,
    ): BlueprintOcrParseResult {
        val segments = rawText
            .split(SEGMENT_SPLIT_REGEX)
            .map { NOISE_PREFIX_REGEX.replace(it.trim(), "").trim() }
            .filter { it.isNotEmpty() }

        val normalizedFullText = BlueprintMetaEvaluator.normalizeAttachmentName(rawText)

        // Match longest weapon name first to avoid partial collisions.
        val matchedWeapon = weapons
            .sortedByDescending { it.name.length }
            .firstOrNull { weapon ->
                val normWeapon = BlueprintMetaEvaluator.normalizeAttachmentName(weapon.name)
                normWeapon.isNotEmpty() && containsPhrase(normalizedFullText, normWeapon)
            }

        val detectedAttachments = linkedMapOf<String, String>()
        val matchedSegments = mutableSetOf<String>()

        // 1. Match explicit slot: value lines like "MUZZLE: Bruen R12 Gen. 4"
        segments.forEach { segment ->
            val colonIdx = segment.indexOf(':')
            if (colonIdx in 2..20) {
                val left = segment.substring(0, colonIdx).trim()
                val right = segment.substring(colonIdx + 1).trim()
                val canonicalSlot = inferExplicitSlot(left)
                if (canonicalSlot != null && right.isNotEmpty()) {
                    detectedAttachments.putIfAbsent(canonicalSlot, right)
                    matchedSegments += segment
                }
            }
        }

        // 2. Match known catalog attachments inside the text or per segment
        val sortedAttachments = catalogAttachments.sortedByDescending { it.name.length }
        segments.forEach { segment ->
            if (segment in matchedSegments) return@forEach
            val normSegment = BlueprintMetaEvaluator.normalizeAttachmentName(segment)
            val matchedCatalogAttachment = sortedAttachments.firstOrNull { att ->
                val normAtt = BlueprintMetaEvaluator.normalizeAttachmentName(att.name)
                normAtt.isNotEmpty() && containsPhrase(normSegment, normAtt)
            }
            if (matchedCatalogAttachment != null) {
                val slot = BlueprintMetaEvaluator.normalizeSlotId(matchedCatalogAttachment.slotId)
                detectedAttachments.putIfAbsent(slot, matchedCatalogAttachment.name)
                matchedSegments += segment
            }
        }

        // 3. Heuristic slot inference for non-catalog attachment names in OCR lines
        val unrecognized = mutableListOf<String>()
        segments.forEach { segment ->
            if (segment in matchedSegments) return@forEach
            val normSegment = BlueprintMetaEvaluator.normalizeAttachmentName(segment)
            if (matchedWeapon != null) {
                val normWeapon = BlueprintMetaEvaluator.normalizeAttachmentName(matchedWeapon.name)
                if (normSegment == normWeapon) return@forEach
            }
            val inferredSlot = inferSlotFromAttachmentKeywords(segment)
            if (inferredSlot != null) {
                detectedAttachments.putIfAbsent(inferredSlot, segment)
                matchedSegments += segment
            } else if (!isNoiseToken(normSegment)) {
                unrecognized += segment
            }
        }

        val suggestedName = unrecognized.firstOrNull { candidate ->
            val clean = candidate.trim()
            clean.length in 3..42 &&
                !clean.all { it.isDigit() } &&
                (matchedWeapon == null || !clean.equals(matchedWeapon.name, ignoreCase = true))
        } ?: matchedWeapon?.let { "${it.name} Blueprint" }
            ?: "Custom Blueprint"

        return BlueprintOcrParseResult(
            blueprintName = suggestedName,
            matchedWeapon = matchedWeapon,
            detectedAttachments = detectedAttachments,
            unrecognizedLines = unrecognized,
        )
    }

    private fun containsPhrase(haystack: String, needle: String): Boolean {
        if (haystack == needle) return true
        return " $haystack ".contains(" $needle ")
    }

    private fun inferExplicitSlot(label: String): String? {
        val normalized = BlueprintMetaEvaluator.normalizeSlotId(label)
        return if (normalized in KNOWN_SLOTS) normalized else null
    }

    private fun inferSlotFromAttachmentKeywords(text: String): String? {
        val lower = text.lowercase(Locale.ROOT)
        return when {
            lower.contains("rear grip") || lower.contains("heckgriff") || lower.contains("attack-7") || lower.contains("fireline") -> "REAR_GRIP"
            lower.contains("suppressor") || lower.contains("silencer") || lower.contains("schalldämpfer") ||
                lower.contains("comp") || lower.contains("brake") || lower.contains("muzzle") ||
                lower.contains("mündung") || lower.contains("dual port") || lower.contains("spiritfire") -> "MUZZLE"
            lower.contains("optic") || lower.contains("sight") || lower.contains("scope") ||
                lower.contains("dot") || lower.contains("visier") || lower.contains("trimmer") ||
                lower.contains("glassless") -> "OPTIC"
            lower.contains("barrel") || lower.contains("lauf") || lower.contains("crosswind") ||
                lower.contains("tac 18") || lower.contains("so 898f") -> "BARREL"
            lower.contains("underbarrel") || lower.contains("unterlauf") || lower.contains("foregrip") ||
                lower.contains("handstop") || lower.contains("angled") || lower.contains("vertical grip") ||
                lower.contains("bipod") -> "UNDERBARREL"
            lower.contains("drum") || lower.contains("mag") || lower.contains("round") ||
                lower.contains("trommel") -> "MAGAZINE"
            lower.contains("stock") || lower.contains("schaft") -> "STOCK"
            lower.contains("laser") -> "LASER"
            lower.contains("ammo") || lower.contains("velocity") || lower.contains("munition") ||
                lower.contains("54mmr") -> "AMMUNITION"
            lower.contains("apex") || lower.contains("conversion") -> "APEX"
            else -> null
        }
    }

    private fun isNoiseToken(normalized: String): Boolean =
        normalized.isEmpty() ||
            normalized.startsWith("sektor ") ||
            normalized.startsWith("sector ") ||
            normalized.startsWith("meta score") ||
            normalized.startsWith("caldera") ||
            normalized.startsWith("verdansk") ||
            normalized.startsWith("rebirth")

    private val KNOWN_SLOTS = setOf(
        "MUZZLE",
        "OPTIC",
        "BARREL",
        "UNDERBARREL",
        "MAGAZINE",
        "REAR_GRIP",
        "STOCK",
        "LASER",
        "AMMUNITION",
        "FIRE_MOD",
        "APEX",
    )
}
