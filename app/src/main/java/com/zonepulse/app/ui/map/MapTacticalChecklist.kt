package com.zonepulse.app.ui.map

import com.zonepulse.app.data.knowledge.BunkerIntelRecord
import com.zonepulse.app.data.knowledge.CodeValidityScope
import com.zonepulse.app.data.knowledge.PoiCategory
import com.zonepulse.app.data.knowledge.PoiRecord

data class TacticalChecklistStep(
    val id: String,
    val title: String,
    val detail: String,
    val isDone: Boolean = false,
)

data class TacticalChecklist(
    val poiId: String,
    val title: String,
    val category: String, // BUNKER, KEYCARD, EASTER EGG, ROTATION
    val steps: List<TacticalChecklistStep>,
) {
    val completedCount: Int get() = steps.count { it.isDone }
    val totalCount: Int get() = steps.size
    val progressPercent: Float get() = if (totalCount == 0) 0f else completedCount.toFloat() / totalCount.toFloat()
    val isFullyCompleted: Boolean get() = totalCount > 0 && completedCount == totalCount
    val nextOpenStep: TacticalChecklistStep? get() = steps.firstOrNull { !it.isDone }

    fun toggleStep(stepId: String): TacticalChecklist {
        val updatedSteps = steps.map { step ->
            if (step.id == stepId) step.copy(isDone = !step.isDone) else step
        }
        return copy(steps = updatedSteps)
    }

    fun reset(): TacticalChecklist {
        val resetSteps = steps.map { it.copy(isDone = false) }
        return copy(steps = resetSteps)
    }

    fun mergeStepStatesFrom(saved: TacticalChecklist?): TacticalChecklist {
        if (saved == null || saved.steps.isEmpty()) return this
        val doneById = saved.steps.associate { it.id to it.isDone }
        return copy(
            steps = steps.map { step ->
                step.copy(isDone = doneById[step.id] ?: step.isDone)
            },
        )
    }

    fun getSpeechAnnouncement(languageCode: String = "de"): String {
        val isGerman = languageCode.startsWith("de", ignoreCase = true)
        val open = nextOpenStep
        return if (open != null) {
            if (isGerman) {
                "Nächster Schritt: ${open.title}. ${open.detail}"
            } else {
                "Next step: ${open.title}. ${open.detail}"
            }
        } else {
            if (isGerman) {
                "Checkliste für $title vollständig abgeschlossen."
            } else {
                "Checklist for $title completed."
            }
        }
    }

    fun getBriefingAnnouncement(languageCode: String = "de"): String {
        val isGerman = languageCode.startsWith("de", ignoreCase = true)
        val openSteps = steps.filter { !it.isDone }
        if (openSteps.isEmpty()) {
            return getSpeechAnnouncement(languageCode)
        }
        val summary = openSteps.joinToString(separator = ". ") { it.title }
        return if (isGerman) {
            "Kurz-Briefing $title: $summary."
        } else {
            "Briefing for $title: $summary."
        }
    }
}

object MapTacticalChecklistBuilder {

    const val CATEGORY_BUNKER = "BUNKER"
    const val CATEGORY_KEYCARD = "KEYCARD"
    const val CATEGORY_EASTER_EGG = "EASTER EGG"
    const val CATEGORY_ROTATION = "ROTATION"

    fun checklistKey(
        mapId: String,
        modeId: String,
        targetId: String,
    ): String {
        val cleanMap = mapId.trim().lowercase().ifEmpty { "unknown-map" }
        val cleanMode = modeId.trim().uppercase().ifEmpty { "UNKNOWN" }
        val cleanTarget = targetId.trim().ifEmpty { "default" }
        return "$cleanMap::$cleanMode::$cleanTarget"
    }

    fun buildChecklistForPoi(
        poiId: String,
        poiName: String,
        categoryName: String,
        sector: String,
        hasDynamicCode: Boolean = false,
        hasStaticVerifiedCode: Boolean = false,
        languageCode: String = "de",
    ): TacticalChecklist {
        val catUpper = categoryName.uppercase()
        val nameUpper = poiName.uppercase()
        val isGerman = languageCode.startsWith("de", ignoreCase = true)
        val sectorLabel = when {
            sector.isNotBlank() && isGerman -> "Sektor $sector"
            sector.isNotBlank() -> "Sector $sector"
            isGerman -> "Zielgebiet"
            else -> "target zone"
        }

        val categoryTag = when {
            catUpper.contains("EASTER") || catUpper.contains("EGG") || catUpper.contains("PUZZLE") ->
                CATEGORY_EASTER_EGG

            catUpper.contains("KEYCARD") || catUpper.contains("KEY_LOCATION") ||
                catUpper.contains("ACCESS_SYSTEM") || catUpper.contains("SECRET_ROOM") ->
                CATEGORY_KEYCARD

            catUpper.contains("BUNKER") || catUpper.contains("VAULT") ->
                CATEGORY_BUNKER

            nameUpper.contains("EASTER") || nameUpper.contains("SECRET") ->
                CATEGORY_EASTER_EGG

            nameUpper.contains("KEYCARD") ->
                CATEGORY_KEYCARD

            nameUpper.contains("BUNKER") || nameUpper.contains("VAULT") ->
                CATEGORY_BUNKER

            else -> CATEGORY_ROTATION
        }

        val steps = when (categoryTag) {
            CATEGORY_BUNKER -> buildBunkerSteps(
                sectorLabel = sectorLabel,
                hasDynamicCode = hasDynamicCode,
                hasStaticVerifiedCode = hasStaticVerifiedCode,
                isGerman = isGerman,
            )

            CATEGORY_KEYCARD -> buildKeycardSteps(
                sectorLabel = sectorLabel,
                isGerman = isGerman,
            )

            CATEGORY_EASTER_EGG -> buildEasterEggSteps(
                sectorLabel = sectorLabel,
                isGerman = isGerman,
            )

            else -> buildRotationSteps(
                sectorLabel = sectorLabel,
                isGerman = isGerman,
            )
        }

        return TacticalChecklist(
            poiId = poiId,
            title = poiName,
            category = categoryTag,
            steps = steps,
        )
    }

    fun buildChecklistForMapOrSector(
        mapId: String,
        mapName: String,
        modeId: String,
        sector: String?,
        poisInScope: List<PoiRecord>,
        bunkerIntelByPoi: Map<String, List<BunkerIntelRecord>> = emptyMap(),
        languageCode: String = "de",
    ): TacticalChecklist {
        val cleanSector = sector?.trim().orEmpty()
        val matchingSectorPois = if (cleanSector.isNotBlank()) {
            poisInScope.filter { it.sector.equals(cleanSector, ignoreCase = true) }
        } else {
            poisInScope
        }

        val prioritizedPoi = matchingSectorPois.firstOrNull { it.category == PoiCategory.BUNKER }
            ?: matchingSectorPois.firstOrNull {
                it.category == PoiCategory.KEYCARD_DOOR ||
                    it.category == PoiCategory.ACCESS_SYSTEM ||
                    it.category == PoiCategory.KEY_LOCATION ||
                    it.category == PoiCategory.SECRET_ROOM
            }
            ?: matchingSectorPois.firstOrNull()

        if (prioritizedPoi != null) {
            val intelList = bunkerIntelByPoi[prioritizedPoi.id].orEmpty()
            val hasDynamic = intelList.any {
                it.validityType == CodeValidityScope.DYNAMIC || it.requiresInMatchVerification
            }
            val hasStatic = intelList.any { it.isPermanent }
            return buildChecklistForPoi(
                poiId = prioritizedPoi.id,
                poiName = prioritizedPoi.name,
                categoryName = prioritizedPoi.category.name,
                sector = prioritizedPoi.sector.ifBlank { cleanSector },
                hasDynamicCode = hasDynamic,
                hasStaticVerifiedCode = hasStatic,
                languageCode = languageCode,
            )
        }

        val isUndergroundFacility = mapId.contains("x01", ignoreCase = true) ||
            mapId.contains("bunker", ignoreCase = true)
        val fallbackCategory = if (isUndergroundFacility) CATEGORY_BUNKER else CATEGORY_ROTATION
        val isGerman = languageCode.startsWith("de", ignoreCase = true)
        val title = if (cleanSector.isNotBlank()) {
            if (isGerman) "$mapName · Sektor $cleanSector" else "$mapName · Sector $cleanSector"
        } else {
            "$mapName · $modeId"
        }

        return buildChecklistForPoi(
            poiId = "briefing-$mapId-${cleanSector.ifBlank { "all" }}",
            poiName = title,
            categoryName = fallbackCategory,
            sector = cleanSector,
            languageCode = languageCode,
        )
    }

    private fun buildBunkerSteps(
        sectorLabel: String,
        hasDynamicCode: Boolean,
        hasStaticVerifiedCode: Boolean,
        isGerman: Boolean,
    ): List<TacticalChecklistStep> = if (isGerman) {
        val step1Detail = when {
            hasDynamicCode -> "Dynamischen Match-Code im $sectorLabel erst im Spiel verifizieren."
            hasStaticVerifiedCode -> "Bestätigten Zugangscode oder Keycard-Status im $sectorLabel prüfen."
            else -> "Zugangsart (Keycard, Schalter oder Terminal) im $sectorLabel ohne Code-Raten prüfen."
        }
        listOf(
            TacticalChecklistStep("1", "Zugang & Status prüfen", step1Detail),
            TacticalChecklistStep("2", "Eingang & Umfeld sichern", "Zugangspunkt im $sectorLabel auf Gegner und Fallen prüfen."),
            TacticalChecklistStep("3", "Bunker-Loot & Exfil planen", "Versorgungskisten bergen und sichere Ausstiegsroute festlegen."),
        )
    } else {
        val step1Detail = when {
            hasDynamicCode -> "Verify the dynamic match code in $sectorLabel in-game before breach."
            hasStaticVerifiedCode -> "Confirm stored access status or keycard readiness in $sectorLabel."
            else -> "Check access method (keycard, switch, or terminal) in $sectorLabel without guessing codes."
        }
        listOf(
            TacticalChecklistStep("1", "Verify access status", step1Detail),
            TacticalChecklistStep("2", "Secure entry & perimeter", "Clear approach angles and traps around $sectorLabel."),
            TacticalChecklistStep("3", "Loot vault & plan exfil", "Secure high-tier caches and lock in your extraction route."),
        )
    }

    private fun buildKeycardSteps(
        sectorLabel: String,
        isGerman: Boolean,
    ): List<TacticalChecklistStep> = if (isGerman) {
        listOf(
            TacticalChecklistStep("1", "Keycard-Bedarf prüfen", "Prüfe im $sectorLabel, ob eine Keycard im Squad verfügbar ist."),
            TacticalChecklistStep("2", "Zugangstür & Winkel sichern", "Halte Deckung am Eingang und prüfe umliegende Sichtlinien."),
            TacticalChecklistStep("3", "High-Tier Loot & Rotation", "Sichere Ausrüstung aus dem Raum und rotiere frühzeitig."),
        )
    } else {
        listOf(
            TacticalChecklistStep("1", "Check keycard readiness", "Confirm whether your squad holds the required keycard in $sectorLabel."),
            TacticalChecklistStep("2", "Secure door & sightlines", "Cover the access point and check nearby angles before unlocking."),
            TacticalChecklistStep("3", "Grab gear & rotate", "Collect high-tier supplies inside and rotate early."),
        )
    }

    private fun buildEasterEggSteps(
        sectorLabel: String,
        isGerman: Boolean,
    ): List<TacticalChecklistStep> = if (isGerman) {
        listOf(
            TacticalChecklistStep("1", "Schalter / Terminal aktivieren", "Finde das versteckte Terminal oder Panel im $sectorLabel."),
            TacticalChecklistStep("2", "Funk-Frequenz synchronisieren", "Warte auf das akustische Bestätigungssignal der Sequenz."),
            TacticalChecklistStep("3", "Geheime Belohnung bergen", "Sichere das Blueprint- oder Secret-Package vor der Exfiltration."),
        )
    } else {
        listOf(
            TacticalChecklistStep("1", "Activate switch / terminal", "Locate the hidden terminal or trigger panel in $sectorLabel."),
            TacticalChecklistStep("2", "Sync radio sequence", "Wait for the audio confirmation cue before advancing."),
            TacticalChecklistStep("3", "Secure secret reward", "Claim the secret blueprint or reward package before exfil."),
        )
    }

    private fun buildRotationSteps(
        sectorLabel: String,
        isGerman: Boolean,
    ): List<TacticalChecklistStep> = if (isGerman) {
        listOf(
            TacticalChecklistStep("1", "Landezone & Starter-Loot", "Sichere das $sectorLabel und sammle Platten sowie Starter-Waffen."),
            TacticalChecklistStep("2", "Buy Station & Setup laden", "Kaufe Loadout-Drop, Drohne oder fehlende Panzerplatten."),
            TacticalChecklistStep("3", "Rotation & Extraktion", "Plane die nächste Zonen-Rotation oder sichere den Exfil-Pfad."),
        )
    } else {
        listOf(
            TacticalChecklistStep("1", "Drop zone & starter loot", "Secure $sectorLabel and gather plates and baseline weapons."),
            TacticalChecklistStep("2", "Buy Station & loadout check", "Purchase loadout, UAV, or missing armor plates."),
            TacticalChecklistStep("3", "Tactical rotation & exfil", "Prepare early zone rotation or secure your extraction path."),
        )
    }
}

