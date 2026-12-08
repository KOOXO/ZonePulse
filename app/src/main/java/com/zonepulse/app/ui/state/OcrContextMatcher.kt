package com.zonepulse.app.ui.state

import com.zonepulse.app.data.GameCatalog
import com.zonepulse.app.data.GameMap
import com.zonepulse.app.data.GameMode

internal data class OcrContextMatch(
    val suggestedMode: GameMode?,
    val suggestedMap: GameMap?,
    val matchedLabel: String,
)

/**
 * Matches confirmed or user-corrected literal OCR text against verified [GameCatalog] maps and modes.
 *
 * Strict anti-hallucination rules:
 * - Only matches explicit word-boundary tokens from verified official maps and modes.
 * - Returns null on conflicting mode keywords (e.g. menu lists showing BR + Resurgence) or multiple maps.
 * - Never guesses a mode for shared map names (like Hajin in BR + DMZ) unless a mode keyword disambiguates it.
 */
internal object OcrContextMatcher {

    fun match(
        ocrText: String,
        availableMaps: List<GameMap> = GameCatalog.maps,
    ): OcrContextMatch? {
        val cleaned = ocrText.trim()
        if (cleaned.isEmpty()) return null
        if (UNSUPPORTED_MODE_REGEXES.any { it.containsMatchIn(cleaned) }) return null

        val matchedModes = buildList {
            if (BATTLE_ROYALE_REGEX.containsMatchIn(cleaned)) add(GameMode.BattleRoyale)
            if (DMZ_REGEX.containsMatchIn(cleaned)) add(GameMode.Dmz)
        }
        if (matchedModes.size > 1) return null
        val singleMode = matchedModes.singleOrNull()

        val matchedMapTokens = availableMaps
            .groupBy { mapMatchToken(it) }
            .filter { (token, _) -> buildWordBoundaryRegex(token).containsMatchIn(cleaned) }

        if (matchedMapTokens.size > 1) return null

        val matchingMaps = matchedMapTokens.values.singleOrNull().orEmpty()
        if (matchingMaps.isNotEmpty()) {
            val resolvedMap = if (singleMode != null) {
                matchingMaps.firstOrNull { it.mode == singleMode } ?: return null
            } else {
                matchingMaps.singleOrNull() ?: return null
            }
            return OcrContextMatch(
                suggestedMode = resolvedMap.mode,
                suggestedMap = resolvedMap,
                matchedLabel = "${resolvedMap.name} · ${resolvedMap.mode.label}",
            )
        }

        if (singleMode != null) {
            return OcrContextMatch(
                suggestedMode = singleMode,
                suggestedMap = null,
                matchedLabel = singleMode.label,
            )
        }

        return null
    }

    private fun mapMatchToken(map: GameMap): String = when (map.id) {
        "x01-dmz" -> "X01"
        else -> map.name
    }

    private fun buildWordBoundaryRegex(token: String): Regex {
        val parts = token.trim().split(WHITESPACE).filter { it.isNotEmpty() }
        val pattern = parts.joinToString("\\s+") { Regex.escape(it) }
        return Regex("(?<![A-Za-z0-9])$pattern(?![A-Za-z0-9])", RegexOption.IGNORE_CASE)
    }

    private val WHITESPACE = Regex("\\s+")
    private val BATTLE_ROYALE_REGEX = buildWordBoundaryRegex("BATTLE ROYALE")
    private val UNSUPPORTED_MODE_REGEXES = listOf(
        buildWordBoundaryRegex("RESURGENCE"),
        buildWordBoundaryRegex("REBIRTH ISLAND"),
        buildWordBoundaryRegex("ZODIAC"),
    )
    private val DMZ_REGEX = buildWordBoundaryRegex("DMZ")
}
