# ZonePulse Android MVP Implementation Plan

> **For agentic workers:** Execute inline with `superpowers:executing-plans`.

**Goal:** Turn the blank Android Studio folder into an installable, honest ZonePulse Android MVP with three navigation areas, automatic foreground camera OCR, current map-mode catalog, Apex references, and a transparent Meta Score foundation.

**Architecture:** One native Kotlin/Jetpack Compose app module with MVVM, Hilt, Room and Flow. Room is the offline source of truth for a small, versioned set of verified map/Apex data and user settings. CameraX owns preview and throttled frame analysis while Scanner is visible; bundled ML Kit Latin OCR surfaces recognized text only. A pure score calculator requires complete validated inputs; confidence is shown separately.

**Tech Stack:** Android Gradle Plugin 9.4.0, Kotlin 2.4.10, Jetpack Compose BOM 2026.11.01, CameraX 1.7.0, bundled ML Kit Text Recognition 16.0.1, Room 2.8.5, Hilt 2.61, KSP 2.3.4, minSdk 26, compileSdk 37.

**Spec:** `docs/zonepulse-konzept.md`

**Score Design:** `docs/meta-score-design.md`

## Global Constraints

- Werbefrei, kein Login und keine unnötigen Uploads.
- Die Kamera läuft nur bei sichtbarem Scanner und beendet sich beim Verlassen.
- OCR-Ausgaben sind Vorschläge; fehlende oder unsichere Erkenntnisse werden nicht als Fakten ausgegeben.
- Alle Spieldaten brauchen Quelle und Aktualisierungsstand; nicht verifizierte Meta-/POI-Daten bleiben leer.
- Navigation bleibt bei Scanner, Karte und Arsenal.
- Score factors are Schadensdruck 35 %, Kontrolle 25 %, Handling 20 %, Magazinausdauer 15 %, Rollenpassung 5 %.
- Data confidence is separate; missing score inputs produce no numeric score.
- Main navigation remains exactly Scanner, Map/Intel, and Arsenal/Meta; profile/settings open from the header.
- Seeds include verified sources only. No fake codes, rankings, meta scores, or device UUIDs.
- TTS is user-controlled, clearly intelligible, radio-styled with mild processing and optional squelch cues; never read every OCR frame.

## Review Focus

- Kamera-Verweigerung: Scanner zeigt einen klaren Permission-Zustand und bleibt bedienbar.
- Kamera-Verlassen: Analyse und Lifecycle-Bindung werden freigegeben.
- Leeres OCR-Bild: keine falschen Codes oder Meldungen werden angezeigt.
- Unvollständige Kartendaten: Kartenliste nennt nur bestätigte Karten und weist fehlende POI-Pakete aus.
- Nicht verfügbare Meta-/Apex-Quellen: keine Platzhalterwerte werden als echte Empfehlungen dargestellt.

---

### Task 1: Native Android-Projekt und Dark-Mode-Grundgerüst

**Files:**
- Create: `settings.gradle.kts`
- Create: `build.gradle.kts`
- Create: `gradle.properties`
- Create: `gradle/wrapper/gradle-wrapper.properties` and wrapper scripts/jar
- Create: `app/build.gradle.kts`
- Create: `app/src/main/AndroidManifest.xml`
- Create: `app/src/main/java/com/zonepulse/app/MainActivity.kt`
- Create: `app/src/main/java/com/zonepulse/app/ui/ZonePulseApp.kt`
- Create: `app/src/main/java/com/zonepulse/app/ui/theme/ZonePulseTheme.kt`

**Interfaces:**
- `ZonePulseApp()` owns selected main destination and renders Scanner, Map, Arsenal destinations.
- Theme uses charcoal/navy surfaces, cyan/blue action accents, amber status accents, and light system bars disabled.

- [ ] Create one application module with package `com.zonepulse.app`, API 26 minimum and API 37 compile target.
- [ ] Add three-tab Compose navigation, shared top header, responsive cards, and accessible text labels.
- [ ] Verify `:app:assembleDebug` builds.

### Task 2: Offline database, seed and profile settings

**Files:**
- Create: `app/src/main/java/com/zonepulse/app/core/di/DatabaseModule.kt`
- Create: `app/src/main/java/com/zonepulse/app/data/local/entity/CatalogEntities.kt`
- Create: `app/src/main/java/com/zonepulse/app/data/local/dao/CatalogDao.kt`
- Create: `app/src/main/java/com/zonepulse/app/data/local/AppDatabase.kt`
- Create: `app/src/main/java/com/zonepulse/app/data/local/seed/DatabaseSeeder.kt`
- Create: `app/src/main/assets/seed/zonepulse-seed-v1.json`
- Create: `app/src/main/java/com/zonepulse/app/data/repository/CatalogRepository.kt`
- Create: `app/src/main/java/com/zonepulse/app/domain/model/GamingPlatform.kt`
- Modify: `app/src/main/AndroidManifest.xml`
- Modify: `build.gradle.kts`
- Modify: `app/build.gradle.kts`

**Interfaces:**
- Room entities: map/mode, official intel reference, weapon, attachment/Apex slot, app settings, seed metadata.
- `CatalogRepository` exposes Flow for maps, Apex facts, and settings.
- `DatabaseSeeder.seedIfNeeded()` imports a numbered seed atomically and preserves user settings.
- `resolvePrompt(token, platform, layout)` only resolves supported actions for an explicitly selected platform/layout.

- [ ] Add Hilt/KSP/Room dependencies and a single application database with a transaction-safe, idempotent seed import.
- [ ] Seed current sourced maps and official Apex entries only; bunker code, meta ranking, and score tables stay empty until sourced.
- [ ] Add platform/layout, TTS, radio effect and cue preferences; do not store nickname or device identifier.
- [ ] Add repository flows so Compose reads the database as its local source of truth.

### Task 3: Automatic foreground camera OCR

**Files:**
- Create: `app/src/main/java/com/zonepulse/app/scanner/ScannerScreen.kt`
- Create: `app/src/main/java/com/zonepulse/app/scanner/CameraAnalyzer.kt`
- Modify: `app/src/main/AndroidManifest.xml`
- Modify: `app/build.gradle.kts`

**Interfaces:**
- `CameraAnalyzer.onText: (String) -> Unit` emits recognized OCR text.
- `ScannerScreen` requests camera permission, binds Preview and ImageAnalysis to its lifecycle, and unbinds on disposal.

- [ ] Add CameraX preview and `STRATEGY_KEEP_ONLY_LATEST` analysis.
- [ ] Use bundled ML Kit Latin recognizer, throttled to no more than two analyzed frames per second; always close ImageProxy on completion.
- [ ] Show OCR text as a candidate with explicit “OCR, keine POI-Erkennung” status; never synthesize bunker codes.
- [ ] Verify camera permission, live preview, OCR status, and camera release after switching tabs on the connected device.

### Task 4: Current map catalog and source-aware map screen

**Files:**
- Create: `app/src/main/java/com/zonepulse/app/data/GameCatalog.kt`
- Create: `app/src/main/java/com/zonepulse/app/map/MapScreen.kt`
- Modify: `app/src/main/java/com/zonepulse/app/ui/ZonePulseApp.kt`

**Interfaces:**
- `GameMode` contains Battle Royale, Resurgence, and DMZ.
- `GameMap` carries name, supported modes, source URL, and checked-at date.
- Current confirmed associations: Battle Royale—Hajin, Verdansk; Resurgence—Zodiac, Rebirth Island; DMZ—Hajin, X01.
- Map screen selects mode and map and clearly distinguishes verified catalog info from unavailable detailed POI/map assets.

- [ ] Add only the six confirmed map/mode entries from official season sources, with source URL and checked date.
- [ ] Add mode/map selectors and clear states for detailed POI/map assets that are not integrated yet.
- [ ] Verify all three modes can be selected and empty-data states are understandable.

### Task 5: Apex reference catalog, validator and Meta Score foundation

**Files:**
- Create: `app/src/main/java/com/zonepulse/app/data/ApexCatalog.kt`
- Create: `app/src/main/java/com/zonepulse/app/arsenal/MetaScore.kt`
- Create: `app/src/main/java/com/zonepulse/app/arsenal/LoadoutSlotValidator.kt`
- Create: `app/src/main/java/com/zonepulse/app/arsenal/ArsenalScreen.kt`
- Modify: `app/src/main/java/com/zonepulse/app/ui/ZonePulseApp.kt`

**Interfaces:**
- `MetaScoreInputs` contains five nullable normalized values: damage pressure, control, handling, magazine uptime, role fit.
- `calculateMetaScore(inputs: MetaScoreInputs): Int?` returns null if any required component is absent or invalid; otherwise it returns rounded weighted score 0–100.
- `ApexAttachment` carries exact official name, compatible weapon, effect summary, availability, source URL, checked date.
- `validateSlots(selectedAttachments)` returns locked slots with the blocking Apex attachment and rejects conflicts.

- [ ] Implement the v1 weights from the score design and reject missing, non-finite, or out-of-range inputs.
- [ ] Add current official Apex references: Hyeon Auto, Kastov 545, JAK Barrage, and M16 Burst with their availability states, blocked slots where documented, and source links.
- [ ] Build Arsenal with Apex priority, score explanation, confidence state, and an empty build ranking until measured data is supplied.
- [ ] Verify there are no hard-coded scores, TTK values, or invented attachment effects.

### Task 6: Walkie-talkie TTS and tactical cues

**Files:**
- Create: `app/src/main/java/com/zonepulse/app/audio/RadioSpeechController.kt`
- Create: `app/src/main/java/com/zonepulse/app/audio/RadioAudioProcessor.kt`
- Modify: `app/src/main/java/com/zonepulse/app/ui/ZonePulseApp.kt`
- Modify: profile/settings UI and Room settings DAO.

**Interfaces:**
- `RadioSpeechController.speak(text)` reads only confirmed short intel; `stop()` immediately interrupts.
- `RadioAudioProcessor.process(pcm, format)` returns mono, intelligible radio-style PCM with restrained filtering and short original squelch cues.

- [ ] Synthesize with system TTS in the user's selected language; keep a normal-voice fallback if PCM callbacks/voice data are unavailable.
- [ ] Apply mild speech-band shaping and compression after synthesis, with optional low-level radio noise and short original open/close chirps.
- [ ] Persist radio style, cue volume, TTS enabled, and immediate stop controls.
- [ ] Do not auto-read continuous OCR frames; provide a manual “Vorlesen” action for confirmed results.

### Task 7: Device build and smoke verification

### Task 4: Device build and smoke verification

**Files:**
- Modify any files required to resolve build or device issues found during this task.

**Interfaces:**
- Debug APK installs on the connected Samsung `SM-S931B` over wireless ADB.

- [ ] Run `:app:assembleDebug` and resolve compilation issues.
- [ ] Install and launch the debug APK on serial `R3CY20BM16R`.
- [ ] Inspect Scanner, Map, and Arsenal screens and capture app logs for crashes.
- [ ] Report camera/HUD recognition as partial until a real minimap model and training examples exist.

## Explicitly deferred

Screenshot-to-statistics sharing, real POI map assets, live meta feeds, scored build records, and trained minimap matching are separate follow-on work. They require either user-provided screenshots, verifiable data sources, controlled test measurements, or a model trained against real game captures.
