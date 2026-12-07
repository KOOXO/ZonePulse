package com.zonepulse.app.scanner

data class DemoScanStep(
    val stepIndex: Int,
    val title: String,
    val readoutText: String,
    val isComplete: Boolean,
    val speechAnnouncement: String? = null,
)

data class DemoScanResult(
    val weaponName: String,
    val sectorName: String,
    val metaScore: Int,
    val recommendation: String,
    val isSimulation: Boolean = true,
)

object ScannerDemoScenario {

    val STEPS: List<DemoScanStep> = stepsForMap("Hajin")

    fun stepsForMap(mapName: String): List<DemoScanStep> {
        val cleanMap = mapName.trim().ifEmpty { "Hajin" }
        return listOf(
            DemoScanStep(
                stepIndex = 1,
                title = "ZIELERFASSUNG",
                readoutText = "Initialisiere optischen Scanner… Erfasse Bildschirm-Segment ($cleanMap)…",
                isComplete = false,
                speechAnnouncement = "Scanner aktiv. Erfasse Display.",
            ),
            DemoScanStep(
                stepIndex = 2,
                title = "DEKODIERUNG",
                readoutText = "OCR Match: RAM-7 // Sektor D4 ($cleanMap)",
                isComplete = false,
                speechAnnouncement = "Waffe identifiziert: RAM-7. Sektor D4.",
            ),
            DemoScanStep(
                stepIndex = 3,
                title = "TAKTIK-BEURTEILUNG",
                readoutText = "Meta Score 92 // S-Tier Mündungs-Empfehlung: VT-7 Spiritfire",
                isComplete = true,
                speechAnnouncement = "Tactical Intel verifiziert. Meta Score 92. Empfehlung geladen.",
            ),
        )
    }

    fun getFinalResult(): DemoScanResult {
        return DemoScanResult(
            weaponName = "RAM-7",
            sectorName = "SEKTOR D4",
            metaScore = 92,
            recommendation = "VT-7 Spiritfire Suppressor L • JAK Glassless Optic",
            isSimulation = true,
        )
    }
}
