package com.zonepulse.app.data

data class ApexAttachment(
    val name: String,
    val weapon: String,
    val effect: String,
    val availability: String,
    val sourceUrl: String,
    val blockedSlots: List<String> = emptyList(),
    val checkedAt: String = "04.12.2026",
) {
    val isApexConversion: Boolean
        get() = true
}

object ApexCatalog {
    private const val SEASON_1_URL =
        "https://www.callofduty.com/patchnotes/2026/11/call-of-duty-mw4-warzone-season-1-patch-notes"
    private const val RELOADED_URL =
        "https://www.callofduty.com/patchnotes/2026/12/call-of-duty-mw4-warzone-season-1-reloaded-patch-notes"

    val currentAdditions = listOf(
        ApexAttachment(
            name = "Hyeon Auto",
            weapon = "Hyeon Burst",
            effect = "Umbau auf vollautomatisches Feuer; höheres Dauerfeuer-Tempo, weniger Präzision.",
            availability = "In Season · Wager-Match-Event",
            sourceUrl = SEASON_1_URL,
        ),
        ApexAttachment(
            name = "Kastov 545",
            weapon = "Kastov 762",
            effect = "Umbau auf 5,45×39-mm-Munition mit ruhigerem Handling und schnellen Folgeschüssen.",
            availability = "In Season · Wager-Match-Event",
            sourceUrl = SEASON_1_URL,
        ),
        ApexAttachment(
            name = "CSG Crossfire",
            weapon = "CSG-35",
            effect = "Akimbo-Umbau für zwei CSG-35 MPs mit erhöhter Nahkampf-Feuerdichte.",
            availability = "Season 1 · Battle Pass",
            sourceUrl = SEASON_1_URL,
        ),
        ApexAttachment(
            name = "JAK Barrage",
            weapon = "JAK 12",
            effect = "Haftet Sprengladungen an Oberflächen und Zielen; blockiert Laseraufsätze.",
            availability = "In Season · War-on-Christmas-Eventpass",
            sourceUrl = RELOADED_URL,
            blockedSlots = listOf("LASER"),
        ),
        ApexAttachment(
            name = "M16 Burst",
            weapon = "M4",
            effect = "Tauscht Vollautomatik gegen kontrollierte Salven für mittlere bis lange Distanzen.",
            availability = "In Season · War-on-Christmas-Eventpass",
            sourceUrl = RELOADED_URL,
        ),
    )
}
