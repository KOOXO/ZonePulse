# ZonePulse – Umsetzungsplan: Meta-Tab, Personalisierung & Store-Schliff

Stand: 5. Dezember 2026  
Referenz-Spezifikation: [meta-arsenal-screen-spec.md](file:///D:/ZonePuls/docs/meta-arsenal-screen-spec.md) · Terminologie: [warzone-terminology.md](file:///D:/ZonePuls/docs/warzone-terminology.md)  
Status: Umsetzung läuft; dieser Plan ist eine historische Delta-Analyse. Den heutigen Stand und die Release-Gates führt [release-readiness.md](release-readiness.md).

> **Wichtige Leitplanke:** Bis zur Prüfung dieses Plans durch Codex werden **weder Anwendungscode noch `meta-arsenal-screen-spec.md`** geändert. Alle genannten Beispiele sind Schema-Platzhalter, keine erfundenen Builds oder Messwerte.

---

## 1. Neue Produkt- & Benennungsvorgaben (Delta zur bisherigen Spec/UI)

1. **Sichtbarer Tab- & Screen-Name „Meta“ statt „Arsenal“ (Tab-String & Loadout-Status bereits umgesetzt):**
   - Die sichtbare Bezeichnung des dritten Tabs und des zugehörigen Screens lautet durchgängig **`Meta`**, nicht `Arsenal`.
   - **Bereits umgesetzt:** `tab_arsenal` steht in [values/strings.xml](file:///D:/ZonePuls/app/src/main/res/values/strings.xml#L11), [values-en/strings.xml](file:///D:/ZonePuls/app/src/main/res/values-en/strings.xml#L11) und [values-de/strings.xml](file:///D:/ZonePuls/app/src/main/res/values-de/strings.xml#L11) auf `"Meta"`; die drei sichtbaren Loadout-Statuszeilen sind in Englisch als Basis und Deutsch als Übersetzung vorhanden. Türkisch ist entfernt.
   - *Code-Hygiene:* Technische Paket-/Dateinamen (`ui/arsenal/`, `ArsenalScreen`, `CompanionTab.Arsenal`, `tab_arsenal`) können zunächst stabil bleiben, um unnötige Refactoring-Diffs zu vermeiden; für Nutzer sichtbare Texte (inkl. neuer Screen-Kopfzeile `Meta`) verwenden durchgängig **Meta**.
   - *Offener Spec-Abgleich (nach Freigabe):* In [meta-arsenal-screen-spec.md](file:///D:/ZonePuls/docs/meta-arsenal-screen-spec.md#L41) steht aktuell noch Titel `Arsenal` – nach Freigabe dieses Plans dort konsistent auf `Meta` nachziehen.
2. **Aktuelle Meta-Loadouts direkt auf der ersten Ansicht:**
   - Sobald geprüfte (`APPROVED`) Builds für den gewählten Modus existieren, stehen die empfohlenen **Meta-Loadouts** sofort ganz oben auf der ersten Ansicht des `Meta`-Screens (nach Rolle gruppiert, max. 1 `Empfohlen` + max. 1 `Alternative`).
   - Die bestehende Leeransicht (`EmptyIntelState` / `0 Loadouts`) bleibt **ausschließlich** als ehrlicher Übergangs-/Leerzustand erhalten, solange für den Modus noch keine geprüften Loadouts existieren.
3. **Klare CoD-/Warzone-Spielersprache statt künstlicher Produktwörter:**
   - In UI-Labels werden ausschließlich im Spiel und bei Spielern etablierte Begriffe genutzt: **Meta**, **Loadout**, **Aufsätze**, **TTK** *(Time to Kill)*, **ADS** *(Aim Down Sights / Anvisierzeit)*, **Recoil** *(Rückstoß)*, **Bullet Velocity**, **Mag**, **Plates / Armor Plates**, **Apex-Aufsatz**, **Battle Royale**, **Resurgence / Wiederauferstehung**, **DMZ**.
   - Künstlich klingende Produkt- oder UI-Wörter werden gestrichen bzw. ersetzt (z. B. *„Waffen-Loadouts“* statt *„Waffen-Builds & Vergleich“*, *„Aufsätze“* statt *„Slot-Komponenten“*, *„Noch keine geprüften Loadouts“* statt abstrakter Statusfloskeln).
   - Jede Abkürzung (`TTK`, `ADS`, `Apex`, `DMZ`) erhält eine knappe 1-Satz-Erklärung im `Quellen & Vertrauen`-Sheet.
4. **Automatische Systemsprache, offene Übersetzungslücke & COD-Glossar:**
   - Die Oberfläche folgt automatisch der Handy-Systemsprache für **alle zum Release angebotenen Sprachen** (Standard-Android-Ressourcenauflösung über `values/` + `values-<lang>/`, ohne manuellen App-Sprachumschalter).
   - **Offene Übersetzungslücke:** Englisch ist der Basistext in `values/`, Deutsch liegt in [values-de/strings.xml](file:///D:/ZonePuls/app/src/main/res/values-de/strings.xml). Weitere Play-Store-Sprachen fehlen noch und müssen vor ihrer Bewerbung vollständig übersetzt und geprüft werden.
   - **COD-Glossar als Pflichtbasis:** Die Übersetzung aller bestehenden und fehlenden Sprachen muss mit einem verbindlichen **COD-Glossar** (aufbauend auf [warzone-terminology.md](file:///D:/ZonePuls/docs/warzone-terminology.md)) geplant werden, damit feste Spielbegriffe und Abkürzungen (`Meta`, `Loadout`, `Buy Station`, `Resurgence`, `Gulag`, `TTK`, `ADS`, `Recoil`, `Bullet Velocity`, `Mag`, `Plates`, `Apex`, `DMZ`) in jeder Release-Sprache konsistent bleiben.
5. **Zwei einfache Personalisierungen** (Abschnitt 5) und **wenige priorisierte Play-Store-Vorteile** (Abschnitt 6).

---

## 2. Ursprüngliche Delta-Analyse (Ausgangspunkt, nicht aktueller Code-Stand)

| Bereich | Soll-Zustand (Spec + neue Vorgaben) | Aktueller Code-Stand | Konkretes Delta |
| :--- | :--- | :--- | :--- |
| **Tab, Screen-Titel & Einstieg** | Screen- und Tab-Bezeichnung **`Meta`** (nicht `Arsenal`); Build-Statuszeilen in `Loadout(s)`; aktuelle Meta-Loadouts direkt auf Ansicht 1 (Leeransicht nur bei 0 geprüften Loadouts) | `tab_arsenal` = `"Meta"` und die Loadout-Statuszeilen sind im englischen Basistext und in Deutsch vorhanden; [ArsenalScreen.kt](file:///D:/ZonePuls/app/src/main/java/com/zonepulse/app/ui/arsenal/ArsenalScreen.kt#L81-L110) hat noch keinen Screen-Header `Meta` und zeigt fest die 0-Loadouts-Leeransicht oben | Screen-Header **`Meta`** ergänzen; sobald geprüfte Loadouts vorliegen, Loadout-Liste an Position 1 setzen und `EmptyIntelState` nur als Fallback bei `builds.isEmpty()` rendern |
| **Datenquelle UI** | Einheitlich über Room/[CatalogRepository](file:///D:/ZonePuls/app/src/main/java/com/zonepulse/app/data/CatalogRepository.kt#L19) mit getrennter Herkunft & Vertrauen | [ArsenalScreen.kt](file:///D:/ZonePuls/app/src/main/java/com/zonepulse/app/ui/arsenal/ArsenalScreen.kt#L80-L84) liest statisches [ApexCatalog.kt](file:///D:/ZonePuls/app/src/main/java/com/zonepulse/app/data/ApexCatalog.kt); [ZonePulseApp.kt](file:///D:/ZonePuls/app/src/main/java/com/zonepulse/app/ui/ZonePulseApp.kt#L575) übergibt keine Parameter | `ArsenalViewModel` + `@AndroidEntryPoint` in [MainActivity.kt](file:///D:/ZonePuls/app/src/main/java/com/zonepulse/app/MainActivity.kt#L9) ergänzen; `selectedMode` synchronisieren |
| **Kopfzeile, Modus & Status** | Header `Meta` + `Vergleich` + `Quellen & Vertrauen`; Modus-Control (`Battle Royale`, `Resurgence`, `DMZ`); 1-zeiliger Patch-/Cache-Stand | Kein Header/Modusfilter im Tab; [CatalogStateEntity](file:///D:/ZonePuls/app/src/main/java/com/zonepulse/app/data/Entities.kt#L18-L21) hat nur `version: Int` | Kompakte Kopfzeile + `SingleChoiceSegmentedButtonRow` (analog [MapScreen.kt](file:///D:/ZonePuls/app/src/main/java/com/zonepulse/app/ui/map/MapScreen.kt#L91-L119)) + Statuszeile aus `CatalogStateEntity` |
| **Rollen & Apex-Slot** | Rollen-Chips (`Alle`, `Nahkampf`, `Long Range`, `Sniper / Support`); `APEX`-Badge statt drittem Filter; strukturiertes `blockedSlots` | `Slot-Sperren`-Chip filtert per `effect.contains("blockiert")` ([ArsenalScreen.kt](file:///D:/ZonePuls/app/src/main/java/com/zonepulse/app/ui/arsenal/ArsenalScreen.kt#L361-L362)) | Rollen-Chips einbauen; [ApexAttachmentEntity.blockedSlots](file:///D:/ZonePuls/app/src/main/java/com/zonepulse/app/data/Entities.kt#L63) strukturiert auswerten; [SourceStampRow](file:///D:/ZonePuls/app/src/main/java/com/zonepulse/app/ui/components/TacticalComponents.kt#L218) klickbar machen |
| **Meta Score UI** | Kompakte Zahl/Vertrauen (oder `—`) auf Loadout-Karte; Formel-Aufschlüsselung im Info-Sheet / Detail | Große Top-Level-Karte `ZONEPULSE META SCORE · V1` auf der Hauptansicht | [MetaScore.kt](file:///D:/ZonePuls/app/src/main/java/com/zonepulse/app/arsenal/MetaScore.kt)-Logik beibehalten; ausführliche Formel ins `Quellen & Vertrauen`-Sheet verschieben |
| **Detail, Vergleich & Historie** | Push/Sheet für Loadout-Aufsätze + Apex-Slot + Messwerte (`TTK`, `ADS`, `Velocity`, bedingtes `One-shot`) + Patchnotes; Vergleich (2 Loadouts) | Nicht vorhanden | Nach Schema-Migration & ersten `APPROVED`-Loadouts stufenweise ergänzen |
| **Personalisierung 1: Akzentfarbe** | Kontrastgeprüfte COD-Akzent-Presets in Einstellungen | Feste Farben in [ZonePulseTheme.kt](file:///D:/ZonePuls/app/src/main/java/com/zonepulse/app/ui/theme/ZonePulseTheme.kt#L8-L47) und [TacticalTokens.kt](file:///D:/ZonePuls/app/src/main/java/com/zonepulse/app/ui/theme/TacticalTokens.kt#L25-L42) | `AccentPreset` in Theme + `SettingsProfileSheet` in [CompanionSheets.kt](file:///D:/ZonePuls/app/src/main/java/com/zonepulse/app/ui/sheets/CompanionSheets.kt#L555) |
| **Personalisierung 2: Kamera-Reticle** | Einstellbares Fadenkreuz (Form, Farbe, Größe, Deckkraft) im Scanner-Viewfinder | [OpticalReticleOverlay](file:///D:/ZonePuls/app/src/main/java/com/zonepulse/app/ui/scanner/ScannerScreen.kt#L965-L1045) zeichnet nur Suchrahmen + Scan-Strahl | Fadenkreuz-Parameter als `ReticleConfig` in `CompanionUiState` + Drawing in `OpticalReticleOverlay` |
| **Sprache & Lokalisierung** | Oberfläche folgt automatisch der Handy-Systemsprache; Englisch ist der Rückfall, Deutsch die weitere gepflegte Sprache; weitere Store-Sprachen nur nach vollständiger Übersetzung und Glossarprüfung | Ressourcen liegen in `values/` und `values-en/` auf Englisch sowie in `values-de/` auf Deutsch; Türkisch ist entfernt; einzelne Code-Labels ([GameMode](file:///D:/ZonePuls/app/src/main/java/com/zonepulse/app/data/GameCatalog.kt#L3-L7), `GameCatalog`) sind noch hartcodiert | **Offene Übersetzungslücke:** COD-Glossar erstellen, weitere gewünschte Store-Sprachen ergänzen und verbleibende Hardcodings auf `@StringRes` umstellen |

---

## 3. Abgrenzung: Sofort ohne Meta-Datensatz vs. erst mit Daten — und was sichtbar bleibt

### A. UI, die schon ohne Meta-Datensatz sinnvoll ist (Phase 1–2)
- Screen-Bezeichnung **`Meta`** (nicht `Arsenal`; `tab_arsenal` und Loadout-Statuszeilen sind in Englisch und Deutsch vorhanden), Synchronisation mit `CompanionUiState.selectedMode` und Room-Anbindung über `CatalogRepository`.
- Verbindliches **COD-Glossar** als Basis für die automatische Systemsprachen-Lokalisierung; weitere Release-Sprachen nach vollständiger Übersetzung ergänzen.
- Kompakte Kopfzeile (`Meta` + `Quellen & Vertrauen`), Modus-Auswahl (`Battle Royale` | `Resurgence / Wiederauferstehung` | `DMZ`), 1-zeilige lokale Datenstand-Leiste und Rollen-Chips (`Alle` | `Nahkampf` | `Long Range` | `Sniper / Support`).
- `Quellen & Vertrauen`-Sheet mit Erklärung der 3 Datenebenen (Offiziell / Redaktion / Messung), Abkürzungen (`TTK`, `ADS`, `Apex`, `DMZ`) und Score-v1-Gewichtung (35/25/20/15/5 %).
- Klickbare Primärquellen (`SourceStampRow` → Browser).
- Beide Personalisierungen (App-Akzent-Presets + Scanner-Fadenkreuz/Reticle) — vollständig unabhängig von Loadout-Daten sofort nutzbar.

### B. UI, die erst mit echten freigegebenen (`APPROVED`) Daten erscheint (Phase 3–5)
- Meta-Loadout-Karten auf der ersten Ansicht (max. 1 `Empfohlen` + max. 1 `Alternative` je Rolle, max. 3 kompakte Zeilen, optional `APEX`-Badge).
- Detailansicht (`Aufsätze` inkl. Apex-Slot, `Messwerte & Testszenario` mit `TTK`/`ADS`/`Bullet Velocity`/`Mag`/`Recoil`, streng gegatedes `One-shot`, `Patchnotes / Änderungshistorie`).
- Zwei-Loadout-Vergleich (`0/2`–`2/2`) inkl. Szenario-/Patch-Abgleichwarnung und Share-Karte.

### C. Was bis zu echten freigegebenen Builds sichtbar bleiben muss
1. **Der ehrliche Leerzustand (`EmptyIntelState` / `0 Loadouts`):** Solange `approvedBuilds` für den gewählten Modus leer ist, bleibt die klare Meldung sichtbar (keine Platzhalter- oder Demo-Loadouts auf der Meta-Liste).
2. **`—` / `Noch keine Messdaten` (`Vertrauen: Keine Daten`):** Bleibt aktiv, bis echte Messwerte mit Szenario-Header vorliegen.
3. **Die 4 verifizierten offiziellen Apex-Aufsätze aus [OfficialCatalogSeeder.kt](file:///D:/ZonePuls/app/src/main/java/com/zonepulse/app/data/OfficialCatalogSeeder.kt#L54-L95):** Bleiben unterhalb der Leeransicht sichtbar, da es belegte offizielle Fakten mit Primärquelle sind. Sobald echte Meta-Loadouts vorliegen, rücken die Loadouts an Position 1 und die Apex-Aufsätze werden direkt als **Apex-Slot** in der jeweiligen Waffen-/Loadout-Detailansicht angezeigt.

---

## 4. Benötigte Datenmodell-Felder & Schema-Deltas

### 4.1 Domain ([MetaScore.kt](file:///D:/ZonePuls/app/src/main/java/com/zonepulse/app/arsenal/MetaScore.kt))
- `enum class TrustLevel { A, B, C, NONE }`
- `const val META_SCORE_VERSION = "v1"`
- `data class MetaScoreResult(val score: Int?, val scoreVersion: String, val trustLevel: TrustLevel, val modeId: String, val patchVersion: String, val armorProfile: String, val testProtocol: String)`
- Strenges Gate: Fehlt ein Input oder Szenario-Pflichtfeld, liefert die Berechnung `score = null` und `TrustLevel.NONE`.

### 4.2 Room-Schema ([Entities.kt](file:///D:/ZonePuls/app/src/main/java/com/zonepulse/app/data/Entities.kt) & [ZonePulseDatabase.kt](file:///D:/ZonePuls/app/src/main/java/com/zonepulse/app/data/ZonePulseDatabase.kt))
- **Erweitern:**
  - `CatalogStateEntity`: `+ patchVersionLabel: String`, `+ lastCheckedAt: String`, `+ syncStatus: String` (`"LOCAL" | "SYNCED" | "OFFLINE"`).
  - `ApexAttachmentEntity`: `+ weaponId: String?`, `+ availabilityStatus: String` (`"LIVE" | "EVENT" | "IN_SEASON_LOCKED"`), `+ patchVersion: String`; `blockedSlots` per Komma splitten.
  - `MetaScoreMeasurementEntity` → erweitern auf `WeaponMeasurementSetEntity` mit `measurementId`, `buildId`, `modeId`, `patchVersion`, `armorProfile`, `testProtocol`, `sampleCount`, `trustLevel`, `scoreVersion`, `approvedBy`, `measuredAt`, `sourceId`, `ttkStepsJson?`, `adsMs?`, `bulletVelocityMps?`, `magazineSize?`, `recoilNote?` sowie 6 nullable `oneShot*`-Pflichtfeldern (zusätzlich zu `modeId`).
- **Neu:**
  - `WeaponEntity`: `weaponId`, `displayName`, `category`, `gameOrigin`, `isLegacyPreset`, `officialSourceId`, `lastOfficialPatchVersion`, `retrievedAt`.
  - `ArsenalBuildEntity` *(Tabelle `meta_loadouts` / `arsenal_builds`)*: `buildId`, `weaponId`, `modeId`, `role` (`"CLOSE" | "LONG_RANGE" | "SNIPER_SUPPORT"`), `recommendationTier` (`"RECOMMENDED" | "ALTERNATIVE"`), `focusLabel`, `curatorLabel`, `buildPatchVersion`, `reviewedAt`, `approvalStatus` (`"DRAFT" | "APPROVED" | "DEPRECATED"`), `hasApexAttachment`.
  - `BuildAttachmentSlotEntity`: `buildId`, `slotOrder`, `slotName`, `attachmentName`, `isApex`, `apexId?`.
  - `PatchChangeEntryEntity`: `changeId`, `weaponId?`, `modeScope`, `patchVersion`, `publishedDate`, `changeType`, `summary`, `sourceId`, `approvalStatus`.
- **Migrations-Pflicht:** `ZonePulseDatabase` nutzt `exportSchema = true`, [DatabaseModule.kt](file:///D:/ZonePuls/app/src/main/java/com/zonepulse/app/di/DatabaseModule.kt#L20) hat kein `fallbackToDestructiveMigration()`. Deshalb `version = 2`, explizite `Migration(1, 2)` und Schema-JSON unter `app/schemas/` mitpflegen.

### 4.3 Lokale UI-Präferenzmodelle (Personalisierung)
- `enum class AccentPreset(val id: String, val primary: Color, val tint: Color, val border: Color, ...)` — nur kontrastgeprüfte Presets.
- `enum class ReticleShape { OFF, DOT, CROSS, CHEVRON, CIRCLE_DOT }` und `data class ReticleConfig(val shape: ReticleShape, val colorPreset: ReticleColorPreset, val sizeDp: Float, val alpha: Float)`.
- Persistenz über `SharedPreferences` / `DataStore` (ohne Account oder Cloud-Sync).

---

## 5. Zwei einfache Personalisierungen im Detail

### 5.1 Einstellbare App-Akzentfarbe (kontrastgeprüfte COD-Presets)
- **Zweck:** Nutzer passt das taktische HUD seinem Setup an, ohne Lesbarkeit im Match oder Statusbedeutungen zu brechen.
- **Umsetzung:**
  - In `SettingsProfileSheet` ([CompanionSheets.kt](file:///D:/ZonePuls/app/src/main/java/com/zonepulse/app/ui/sheets/CompanionSheets.kt)) direkt oberhalb/unterhalb der Plattformwahl eine kompakte Swatch-Reihe (`48 dp` Touch-Ziel) mit **4 festen, kontrastgeprüften Presets** gegen `#090A0D` / `#12151C` / `#181D27` (mind. WCAG AA ≥ 4,5:1 und dunkles `onPrimary`):
    1. `Taktik-Amber` (`#FF9D00`, aktueller Standard)
    2. `NVG-Grün` (gedämpftes Nachtsicht-Grün, z. B. `#34D399`, unterscheidbar vom Live-Indikator)
    3. `Cryo-Cyan` (`#38BDF8`, hoher Kontrast auf Gunmetal)
    4. `Titan-Silber` (`#CBD5E1`, neutral-kühles HUD ohne Farbstich)
  - **Guardrail:** Semantische Farben bleiben reserviert und unberührt (`danger` für Fehler/Nerfs, `gold` für `APEX`-Badges, `signal` für aktive Kamera), damit kein Konflikt mit Warnhinweisen entsteht.
  - **Technik:** `ZonePulseTheme(accentPreset = ...)` liefert `MaterialTheme.colorScheme.primary` und ein `CompositionLocal` (`LocalTacticalAccent`) für `TacticalPalette`-Rahmen/Tints.

### 5.2 Kamera-Fadenkreuz / Reticle im Scanner
- **Zweck:** Sauberes Ziel-Fadenkreuz direkt im ZonePulse-Kamerasucher (`ScannerScreen`), hilfreich für schnelles Ausrichten des Smartphones auf Monitor/TV — **rein innerhalb der App** (keine `SYSTEM_ALERT_WINDOW`-Berechtigung, kein Overlay über fremden Apps).
- **4 einfache Regler (Standard: dezent/aus oder kleiner Punkt, direkt im Scanner-Einstellungs-Sheet erreichbar):**
  1. **Form:** `Aus` | `Punkt` | `Kreuz` | `Winkel` *(Chevron)* | `Kreis-Punkt`
  2. **Farbe:** 4–5 kontraststarke Presets (`Weiß`, `Signal-Grün`, `Amber`, `Cyan`, `Rot`)
  3. **Größe:** diskrete Stufen (`Klein` / `Mittel` / `Groß`) oder kompakter Slider (`12–36 dp`)
  4. **Deckkraft:** Slider (`25 %` – `100 %`), damit OCR-Text und Suchrahmen lesbar bleiben
- **Technik:** Zeichnen direkt im bestehenden `Canvas` von [OpticalReticleOverlay](file:///D:/ZonePuls/app/src/main/java/com/zonepulse/app/ui/scanner/ScannerScreen.kt#L965-L1045) zentriert im Viewfinder; bei `ReticleShape.OFF` entsteht 0 Zeichenaufwand.

---

## 6. Priorisierte Play-Store-Vorteile (Nutzen vs. Aufwand)

| Priorität | Vorteil | Play-Store-Nutzen | Technischer Aufwand | Konkrete Umsetzung in ZonePulse |
| :---: | :--- | :--- | :--- | :--- |
| **1** | **Sofortiger Nutzen ohne Login, ohne Werbung & offline nutzbar** | Sehr hoch: Stärkstes Differenzierungsmerkmal gegenüber werbelastigen Web-Seiten/Apps; Vertrauen im Match | **Gering** (Grundarchitektur steht bereits: Room + `badge_ad_free` + kein Konto) | Sichtbares Versprechen auf Store-Screenshots & in App (`Kein Konto · Werbefrei · Offline-Cache`), letzter Patchstand offline voll lesbar |
| **2** | **Kurze Onboarding-Demo (30-Sekunden-Einstieg)** | Hoch: Senkt Absprungrate beim Erststart, erklärt `Scanner` + `Karte` + `Meta` sofort ohne Kamerazwang | **Mittel** (1 kompaktes 3-Schritt-Pager-Sheet mit Skip-Button + klarer *„Beispiel-Ansicht“*-Kennzeichnung) | Zeigt am ersten Start optional in 3 Karten: (1) Modus wählen, (2) Meta-Loadout & Aufsätze prüfen, (3) Scanner/Reticle testen — ohne erfundene Live-Werte als Fakten auszugeben |
| **3** | **Kompakte Loadout-Share-Karte** | Mittel-Hoch: Organische Weiterempfehlung im Squad (Discord/WhatsApp), sobald erste Loadouts stehen | **Mittel** (erst ab Schritt 4 mit `APPROVED`-Loadouts) | Button `Teilen` in der Loadout-Detailansicht erzeugt eine schlichte, werbefreie Text- oder PNG-Karte (`Waffe · Modus · 5 Aufsätze · Patchstand`) über `Intent.ACTION_SEND` |

---

## 7. Kleine, sichere Umsetzungsreihenfolge (für Gemini)

Jeder Schritt bleibt einzeln kompilier- und prüfbar, ohne erfundene Daten einzuschleusen. **Bereits erledigt:** `tab_arsenal = "Meta"` sowie die drei sichtbaren Loadout-Statuszeilen (`META-LOADOUTS…`, `0 Loadouts`, `Noch keine geprüften Loadouts`) sind im englischen Basistext und auf Deutsch vorhanden.

### Schritt 1 – COD-Glossar, Systemsprachen-Basis, Screen-Bezeichnung „Meta“ & Room-Anbindung
- Verbindliches **COD-Glossar** auf Basis von [warzone-terminology.md](file:///D:/ZonePuls/docs/warzone-terminology.md) für jede geplante Store-Sprache anlegen; Englisch bleibt Rückfall in `values/`, Deutsch liegt in `values-de/`.
- Fehlende Spielersprache-Strings (`Aufsätze`, `TTK`, `ADS`, `Resurgence`, Screen-Titel **`Meta`** statt `Arsenal`) in Basistext und `values-de` ergänzen; `GameMode` und verbliebene hartcodierte Texte auf `@StringRes` umstellen (automatische Systemsprache ohne manuellen Umschalter).
- `MainActivity` mit `@AndroidEntryPoint` versehen, `ArsenalViewModel` (injiziert `CatalogRepository`) anlegen, `ArsenalScreen` an `CatalogRepository` + `CompanionUiState.selectedMode` koppeln.
- `ApexAttachmentCard` auf `ApexAttachmentEntity.blockedSlots` umstellen; `SourceStampRow` optional klickbar machen.

### Schritt 2 – Erste Ansicht „Meta“ verschlanken + Personalisierung 1 (Akzentfarbe) & 2 (Reticle)
- Kompakte Kopfzeile **`Meta`** (nicht `Arsenal`) + `Quellen & Vertrauen`-Sheet (nimmt Score-v1-Erklärung und Abkürzungen `TTK`/`ADS`/`Apex`/`DMZ` aus der Hauptansicht auf).
- Modus-Auswahl + 1-zeilige Datenstand-Leiste (`CatalogStateEntity`) + Rollen-Chips (`Alle`, `Nahkampf`, `Long Range`, `Sniper / Support`).
- Solange 0 geprüfte Loadouts vorliegen: `EmptyIntelState` (`0 Loadouts`) + darunter die 4 verifizierten offiziellen Apex-Aufsätze sichtbar lassen.
- Parallel/direkt anschließend: `AccentPreset` in `ZonePulseTheme` + `SettingsProfileSheet` und `ReticleConfig` in `OpticalReticleOverlay` (inkl. lokaler Persistenz).

### Schritt 3 – Room-Schema v2, Freigabe-Gates & Unit-Tests
- `Entities.kt`, `ZonePulseDatabase.kt` (`version = 2`, `Migration(1, 2)`), `DatabaseModule.kt` und `CatalogRepository.kt` um `WeaponEntity`, `ArsenalBuildEntity`, `BuildAttachmentSlotEntity`, erweitertes `WeaponMeasurementSetEntity` und `PatchChangeEntryEntity` erweitern; Queries filtern strikt auf `approvalStatus = 'APPROVED'`.
- `MetaScore.kt` um `TrustLevel` und Szenario-Gate erweitern; Unit-Tests für `null → —`, One-shot-Gate und max. 1 `Empfohlen` + 1 `Alternative` pro Rolle.

### Schritt 4 – Meta-Loadouts auf Ansicht 1 & Detailansicht (mit ersten geprüften Daten)
- Sobald `APPROVED`-Loadouts vorliegen, rücken die Loadout-Karten (`Empfohlen` + max. 1 `Alternative`, max. 3 Zeilen) direkt an Position 1 des `Meta`-Screens; die reine Apex-Liste wandert als `Apex-Slot` in die Detailansicht.
- Neue Loadout-Detailansicht (Aufsätze, Apex-Slot, `Messwerte & Testszenario`, gegatedes `One-shot`, `Patchnotes / Änderungshistorie`).

### Schritt 5 – Onboarding-Demo, Loadout-Vergleich, Share-Karte & Release-Übersetzungen
- Kurze, überspringbare Onboarding-Demo (ohne Konto-/Faktensimulation).
- Optionaler Zwei-Loadout-Vergleich (`0/2`–`2/2`) mit Szenario-Abgleichwarnung + `Loadout teilen`-Karte (`Intent.ACTION_SEND`) in der Detailansicht.
- Sparsamer manueller Manifest-Abruf mit Offline-Cache-Fallback (`syncStatus`).
- **Offene Übersetzungslücke schließen:** Alle verbleibenden zum Release angebotenen Sprachen als `values-<lang>/strings.xml` anhand des **COD-Glossars** ergänzen und automatische Systemsprachen-Umschaltung je Sprache prüfen.

---

## 8. Konkrete betroffene Dateien & Komponenten

| Datei / Komponente | Aufgabe |
| :--- | :--- |
| [values/strings.xml](file:///D:/ZonePuls/app/src/main/res/values/strings.xml), [values-en/strings.xml](file:///D:/ZonePuls/app/src/main/res/values-en/strings.xml), [values-de/strings.xml](file:///D:/ZonePuls/app/src/main/res/values-de/strings.xml) *(+ geplante `values-<lang>/strings.xml`)* | `tab_arsenal = "Meta"` und Loadout-Statuszeilen sind **bereits erledigt**; offen: Screen-Titel **`Meta`**, Status-/Rollen-/Detail-/Reticle-/Akzent-Strings sowie Schließung der Übersetzungslücke für geplante Store-Sprachen per **COD-Glossar** (automatische Systemsprache) |
| [ArsenalScreen.kt](file:///D:/ZonePuls/app/src/main/java/com/zonepulse/app/ui/arsenal/ArsenalScreen.kt) | Erste Ansicht `Meta` (Loadouts oben sobald freigegeben, sonst `EmptyIntelState` + Apex-Fakten), Rollen-Chips, Datenstand-Leiste |
| **Neu:** `ui/arsenal/ArsenalViewModel.kt`, `ArsenalDetailSheet.kt`, `ArsenalCompareSheet.kt` | State-Anbindung an `CatalogRepository`, Loadout-Details, Zwei-Loadout-Vergleich, Share-Karte |
| [ZonePulseTheme.kt](file:///D:/ZonePuls/app/src/main/java/com/zonepulse/app/ui/theme/ZonePulseTheme.kt) & [TacticalTokens.kt](file:///D:/ZonePuls/app/src/main/java/com/zonepulse/app/ui/theme/TacticalTokens.kt) | Kontrastgeprüfte `AccentPreset`-Paletten + `LocalTacticalAccent` |
| [CompanionSheets.kt](file:///D:/ZonePuls/app/src/main/java/com/zonepulse/app/ui/sheets/CompanionSheets.kt) | Akzentfarben-Wahl in `SettingsProfileSheet`, neues `ArsenalTrustSheet` (`Quellen & Vertrauen`) + Reticle-Einstellungen |
| [ScannerScreen.kt](file:///D:/ZonePuls/app/src/main/java/com/zonepulse/app/ui/scanner/ScannerScreen.kt#L965) | Konfigurierbares Fadenkreuz/Reticle (Form, Farbe, Größe, Deckkraft) in `OpticalReticleOverlay` |
| [CompanionUiState.kt](file:///D:/ZonePuls/app/src/main/java/com/zonepulse/app/ui/state/CompanionUiState.kt) & [ZonePulseApp.kt](file:///D:/ZonePuls/app/src/main/java/com/zonepulse/app/ui/ZonePulseApp.kt) | `AccentPreset`, `ReticleConfig`, Modus-Übergabe an `Meta`-Tab, optionales Onboarding-Sheet |
| [MainActivity.kt](file:///D:/ZonePuls/app/src/main/java/com/zonepulse/app/MainActivity.kt) | `@AndroidEntryPoint` |
| [TacticalComponents.kt](file:///D:/ZonePuls/app/src/main/java/com/zonepulse/app/ui/components/TacticalComponents.kt#L218) | Klickbare `SourceStampRow` |
| [MetaScore.kt](file:///D:/ZonePuls/app/src/main/java/com/zonepulse/app/arsenal/MetaScore.kt), [Entities.kt](file:///D:/ZonePuls/app/src/main/java/com/zonepulse/app/data/Entities.kt), [ZonePulseDatabase.kt](file:///D:/ZonePuls/app/src/main/java/com/zonepulse/app/data/ZonePulseDatabase.kt), [CatalogRepository.kt](file:///D:/ZonePuls/app/src/main/java/com/zonepulse/app/data/CatalogRepository.kt), [OfficialCatalogSeeder.kt](file:///D:/ZonePuls/app/src/main/java/com/zonepulse/app/data/OfficialCatalogSeeder.kt), [GameCatalog.kt](file:///D:/ZonePuls/app/src/main/java/com/zonepulse/app/data/GameCatalog.kt) | DB v2 + `Migration(1, 2)`, neue Loadout-/Mess-/Patch-Entities, `TrustLevel`, lokalisierte `GameMode`-Labels |
