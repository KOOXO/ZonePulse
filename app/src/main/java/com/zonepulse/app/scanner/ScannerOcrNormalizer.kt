package com.zonepulse.app.scanner

/**
 * Pure, deterministic, offline OCR text normalizer, numeric-code extractor,
 * and tactical category classifier for the Scanner Intelligence Engine.
 *
 * Anti-hallucination guarantees:
 * - Never fabricates missing digits or unreadable characters.
 * - Filters out common telemetry numbers (FPS, Hz, ms, dates, timestamps, resolutions).
 * - Flags uncertain, noisy, blurry, or multi-code reads explicitly.
 */
object ScannerOcrNormalizer {

    fun normalize(rawText: String): NormalizedOcrResult {
        val unifiedDashes = rawText
            .replace('\u2013', '-')
            .replace('\u2014', '-')
            .replace('\u2212', '-')
            .replace('\u2010', '-')
            .replace('\u00A0', ' ')

        val normalizedLines = unifiedDashes
            .lineSequence()
            .map { line -> line.replace(HORIZONTAL_SPACE, " ").trim() }
            .filter { line -> line.any { it.isLetterOrDigit() } }
            .toList()

        val normalizedText = normalizedLines.joinToString("\n")
        if (normalizedText.isEmpty()) {
            return NormalizedOcrResult(
                rawText = rawText,
                normalizedText = "",
                normalizedLines = emptyList(),
                searchTokens = emptyList(),
                readQuality = ScannerReadQuality.UNREADABLE,
                extractedCodes = emptyList(),
                inferredCategories = listOf(ScannerObjectCategory.UNKNOWN),
                noiseRatio = if (rawText.isBlank()) 0.0 else 1.0,
            )
        }

        val nonWhitespaceChars = rawText.filterNot { it.isWhitespace() }
        val alnumCount = nonWhitespaceChars.count { it.isLetterOrDigit() }
        val severeNoiseChars = nonWhitespaceChars.count { ch ->
            !ch.isLetterOrDigit() && ch !in ALLOWED_OCR_PUNCTUATION
        }
        val noiseRatio = if (nonWhitespaceChars.isEmpty()) {
            0.0
        } else {
            severeNoiseChars.toDouble() / nonWhitespaceChars.length.toDouble()
        }

        val rawExtractedCodes = extractCodes(normalizedLines, hasHighNoise = noiseRatio >= UNCERTAIN_NOISE_THRESHOLD)
        val hasUsableWord = normalizedLines.any { line ->
            WORD_TOKEN_REGEX.findAll(line).any { match ->
                val token = match.value
                token.length >= 3 || (token.length >= 2 && token.any { it.isDigit() } && token.any { it.isLetter() })
            }
        }
        val hasUncertainMarker = AMBIGUOUS_GLYPH_MARKER_REGEX.containsMatchIn(normalizedText)

        val readQuality = when {
            alnumCount < 2 -> ScannerReadQuality.UNREADABLE
            noiseRatio > UNREADABLE_NOISE_THRESHOLD -> ScannerReadQuality.UNREADABLE
            !hasUsableWord && rawExtractedCodes.isEmpty() -> ScannerReadQuality.UNREADABLE
            noiseRatio >= UNCERTAIN_NOISE_THRESHOLD ||
                hasUncertainMarker ||
                rawExtractedCodes.any { it.isUncertain } -> ScannerReadQuality.UNCERTAIN
            else -> ScannerReadQuality.GOOD
        }

        val finalizedCodes = if (readQuality == ScannerReadQuality.UNREADABLE) {
            emptyList()
        } else {
            val multipleCodes = rawExtractedCodes.size > 1
            rawExtractedCodes.map { candidate ->
                if (multipleCodes || readQuality == ScannerReadQuality.UNCERTAIN) {
                    candidate.copy(isUncertain = true)
                } else {
                    candidate
                }
            }
        }

        val categories = if (readQuality == ScannerReadQuality.UNREADABLE) {
            listOf(ScannerObjectCategory.UNKNOWN)
        } else {
            classifyCategories(normalizedText, finalizedCodes)
        }

        val searchTokens = if (readQuality == ScannerReadQuality.UNREADABLE) {
            emptyList()
        } else {
            buildSearchTokens(normalizedLines, finalizedCodes)
        }

        return NormalizedOcrResult(
            rawText = rawText,
            normalizedText = normalizedText,
            normalizedLines = normalizedLines,
            searchTokens = searchTokens,
            readQuality = readQuality,
            extractedCodes = finalizedCodes,
            inferredCategories = categories,
            noiseRatio = noiseRatio,
        )
    }

    internal fun extractCodes(
        lines: List<String>,
        hasHighNoise: Boolean = false,
    ): List<ExtractedCodeCandidate> {
        val candidates = LinkedHashMap<String, ExtractedCodeCandidate>()
        for (line in lines) {
            val sanitizedForCodes = stripNonCodeTelemetry(line)
            if (sanitizedForCodes.isBlank()) continue

            // 1. 4-to-8 digit codes (compact or grouped with spaces/hyphens, e.g. 27495810, 2749-5810, 12 34 56)
            CODE_GROUP_REGEX.findAll(sanitizedForCodes).forEach { match ->
                val raw = match.value.trim()
                val digits = raw.filter { it.isDigit() }
                if (digits.length in 4..8) {
                    val hasAdjacentMaskChar = hasAdjacentMask(line, match.range)
                    candidates.putIfAbsent(
                        digits,
                        ExtractedCodeCandidate(
                            rawMatch = raw,
                            normalizedDigits = digits,
                            isUncertain = hasHighNoise || hasAdjacentMaskChar,
                            contextLine = line,
                        ),
                    )
                }
            }

            // 2. Explicit labeled 3-digit fragment (e.g. "CODE: 739" or "PIN 412") -> always uncertain
            LABELED_THREE_DIGIT_REGEX.findAll(sanitizedForCodes).forEach { match ->
                val digits = match.groupValues[1]
                if (digits.length == 3 && !candidates.keys.any { it.contains(digits) }) {
                    candidates.putIfAbsent(
                        digits,
                        ExtractedCodeCandidate(
                            rawMatch = match.value.trim(),
                            normalizedDigits = digits,
                            isUncertain = true,
                            contextLine = line,
                        ),
                    )
                }
            }
        }
        return candidates.values.toList()
    }

    internal fun classifyCategories(
        normalizedText: String,
        extractedCodes: List<ExtractedCodeCandidate>,
    ): List<ScannerObjectCategory> {
        if (normalizedText.isBlank()) return listOf(ScannerObjectCategory.UNKNOWN)

        val found = linkedSetOf<ScannerObjectCategory>()
        if (BUNKER_REGEX.containsMatchIn(normalizedText)) {
            found += ScannerObjectCategory.BUNKER
        }
        if (KEYPAD_REGEX.containsMatchIn(normalizedText)) {
            found += ScannerObjectCategory.KEYPAD
        }
        if (KEYCARD_REGEX.containsMatchIn(normalizedText)) {
            found += ScannerObjectCategory.KEYCARD_DOOR
        }
        if (SECRET_ROOM_REGEX.containsMatchIn(normalizedText)) {
            found += ScannerObjectCategory.SECRET_ROOM
        }
        if (WRITTEN_HINT_REGEX.containsMatchIn(normalizedText)) {
            found += ScannerObjectCategory.WRITTEN_HINT
        }
        if (TACTICAL_OBJECT_REGEX.containsMatchIn(normalizedText)) {
            found += ScannerObjectCategory.TACTICAL_OBJECT
        }
        if (extractedCodes.isNotEmpty()) {
            found += ScannerObjectCategory.CODE_SEQUENCE
        }

        return if (found.isEmpty()) {
            listOf(ScannerObjectCategory.UNKNOWN)
        } else {
            found.toList()
        }
    }

    private fun buildSearchTokens(
        lines: List<String>,
        codes: List<ExtractedCodeCandidate>,
    ): List<String> {
        val tokens = LinkedHashSet<String>()
        for (line in lines) {
            val cleanedLine = line.trim(' ', ':', '-', '|', '/', '·', '[', ']')
            if (cleanedLine.length >= 3) {
                tokens += cleanedLine
            }
            cleanedLine.split(SUBPHRASE_SPLIT_REGEX).forEach { part ->
                val trimmed = part.trim(' ', ':', '-', '|', '/', '·', '[', ']')
                if (trimmed.length >= 3) {
                    tokens += trimmed
                }
            }
        }
        codes.forEach { code ->
            if (code.normalizedDigits.length >= 3) {
                tokens += code.normalizedDigits
            }
        }
        return tokens
            .filter { token -> token.any { it.isLetterOrDigit() } }
            .take(MAX_SEARCH_TOKENS)
    }

    private fun stripNonCodeTelemetry(line: String): String =
        line
            .replace(ISO_DATE_REGEX, " ")
            .replace(DOT_DATE_REGEX, " ")
            .replace(TIME_HMS_REGEX, " ")
            .replace(RESOLUTION_REGEX, " ")
            .replace(TELEMETRY_UNIT_REGEX, " ")

    private fun hasAdjacentMask(line: String, range: IntRange): Boolean {
        val before = line.getOrNull(range.first - 1)
        val after = line.getOrNull(range.last + 1)
        return (before != null && before in UNCERTAIN_MASK_CHARS) ||
            (after != null && after in UNCERTAIN_MASK_CHARS)
    }

    private fun keywordRegex(vararg phrases: String): Regex {
        val body = phrases.joinToString("|") { phrase ->
            val words = phrase.trim().split(HORIZONTAL_SPACE).filter { it.isNotEmpty() }
            words.joinToString("\\s+") { Regex.escape(it) }
        }
        return Regex("(?<![\\p{L}\\p{N}])($body)(?![\\p{L}\\p{N}])", RegexOption.IGNORE_CASE)
    }

    private const val UNCERTAIN_NOISE_THRESHOLD = 0.20
    private const val UNREADABLE_NOISE_THRESHOLD = 0.45
    private const val MAX_SEARCH_TOKENS = 12

    private val ALLOWED_OCR_PUNCTUATION = setOf('.', ':', '/', '-', '_', '·', ',', '!', '?', '(', ')', '[', ']', '+', '*', '#', '\'', '"')
    private val UNCERTAIN_MASK_CHARS = setOf('?', '*', '#', '_')

    private val HORIZONTAL_SPACE = Regex("[ \\t]+")
    private val SUBPHRASE_SPLIT_REGEX = Regex("[:|/·]+")
    private val WORD_TOKEN_REGEX = Regex("[\\p{L}\\p{N}]{2,}")
    private val AMBIGUOUS_GLYPH_MARKER_REGEX = Regex("\\?{2,}|\\*{2,}|#{2,}|\\d+\\?+|\\?+\\d+")

    private val CODE_GROUP_REGEX = Regex(
        "(?<!\\d)(?:\\d{4}[ \\-]\\d{4}|\\d{3}[ \\-]\\d{3}|\\d{2}(?: \\d{2}){2,3}|\\d{2,4}(?:-\\d{2,4}){1,2}|\\d{4,8})(?!\\d)",
    )
    private val LABELED_THREE_DIGIT_REGEX = Regex(
        "(?i)\\b(?:code|pin|passcode|keypad|zahlencode|kennwort)\\b\\s*[:\\-#]?\\s*(\\d{3})(?!\\d)",
    )

    private val ISO_DATE_REGEX = Regex("\\b\\d{4}-\\d{2}-\\d{2}\\b")
    private val DOT_DATE_REGEX = Regex("\\b\\d{1,2}\\.\\d{1,2}\\.\\d{2,4}\\b")
    private val TIME_HMS_REGEX = Regex("\\b\\d{1,2}:\\d{2}(?::\\d{2})?\\b")
    private val RESOLUTION_REGEX = Regex("(?i)\\b\\d{3,4}\\s*[x×]\\s*\\d{3,4}\\b")
    private val TELEMETRY_UNIT_REGEX = Regex("(?i)\\b\\d{1,5}\\s*(?:fps|hz|ms|km|m|%|mbps|kbps)\\b")

    private val BUNKER_REGEX = keywordRegex(
        "bunker", "bunkertür", "bunkereingang", "bunker door", "bunker entrance",
        "redacted bunker", "hatch", "silo",
    )
    private val KEYPAD_REGEX = keywordRegex(
        "keypad", "numpad", "pinpad", "zahlenschloss", "zahlenfeld",
        "enter code", "code eingeben", "access panel", "terminal", "passcode", "access code",
    )
    private val KEYCARD_REGEX = keywordRegex(
        "keycard", "key card", "access card", "schlüsselkarte", "zugangskarte",
        "red keycard", "blue keycard", "black keycard", "gold keycard", "biometric", "biometrie",
    )
    private val SECRET_ROOM_REGEX = keywordRegex(
        "secret room", "geheimraum", "hidden room", "versteckter raum",
        "vault", "tresor", "easter egg", "locked room", "bioweapons",
    )
    private val WRITTEN_HINT_REGEX = keywordRegex(
        "note", "notiz", "hinweis", "document", "dokument", "intel",
        "akte", "memo", "whiteboard", "clipboard", "briefing", "tagebuch", "journal", "log",
    )
    private val TACTICAL_OBJECT_REGEX = keywordRegex(
        "buy station", "vorratsstation", "kaufstation", "uav", "drohne",
        "loadout", "ausrüstung", "ammo", "munition", "contract", "auftrag",
        "exfil", "laptop", "server", "power", "strom", "generator",
    )

    internal fun containsWordOrPhrase(haystack: String, needle: String): Boolean {
        val parts = needle.trim().split(HORIZONTAL_SPACE).filter { it.isNotEmpty() }
        if (parts.isEmpty()) return false
        val pattern = parts.joinToString("\\s+") { Regex.escape(it) }
        return Regex("(?<![\\p{L}\\p{N}])$pattern(?![\\p{L}\\p{N}])", RegexOption.IGNORE_CASE)
            .containsMatchIn(haystack)
    }
}
