package com.zonepulse.app.data

enum class GameMode(val label: String) {
    BattleRoyale("Battle Royale"),
    Resurgence("Resurgence"),
    Dmz("DMZ"),
}

data class GameMap(
    val id: String,
    val name: String,
    val mode: GameMode,
    val detail: String,
    val sourceUrl: String,
    val checkedAt: String = "04.12.2026",
)

object GameCatalog {
    private const val SEASON_URL =
        "https://www.callofduty.com/en/blog/2026/11/call-of-duty-modern-warfare-4-warzone-season-1"
    private const val DMZ_URL =
        "https://www.callofduty.com/guides/modernwarfare4/dmz-maps/hajin"
    private const val RELOADED_URL =
        "https://www.callofduty.com/patchnotes/2026/12/call-of-duty-mw4-warzone-season-1-reloaded-patch-notes"

    val maps = listOf(
        GameMap("hajin-br", "Hajin", GameMode.BattleRoyale, "Battle Royale", SEASON_URL),
        GameMap("verdansk-br", "Verdansk", GameMode.BattleRoyale, "Returning in Season 1", SEASON_URL),
        GameMap("zodiac-res", "Zodiac", GameMode.Resurgence, "Resurgence", SEASON_URL),
        GameMap("rebirth-res", "Rebirth Island", GameMode.Resurgence, "Returning in Season 1", SEASON_URL),
        GameMap("hajin-dmz", "Hajin", GameMode.Dmz, "DMZ operations in Hajin", DMZ_URL),
        GameMap("x01-dmz", "X01", GameMode.Dmz, "Underground facility beneath Hajin", RELOADED_URL),
    )
}
