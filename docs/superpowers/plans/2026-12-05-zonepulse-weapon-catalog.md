# ZonePulse-Waffenkatalog Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Room Version 3 erhält ein verlustfrei migrierbares, quellenbezogenes Datenmodell für Waffen, Apex-Aufsätze, Kompatibilität und Loadout-Builds.

**Architecture:** Neue Tabellen über Room AutoMigration 1→2 und das Apex-Sperrslot-Feld über AutoMigration 2→3 ergänzen. Die bisherige Datenbank und Messwerttabelle bleiben bestehen; es werden keine Meta- oder Waffenwerte erfunden.

**Tech Stack:** Kotlin, Room 2.8.5, KSP, Android instrumentation tests.

**Spec:** `docs/superpowers/specs/2026-12-05-zonepulse-weapon-catalog.md`

## Global Constraints

- Bestehende Version-1-Daten bleiben nach dem Update erhalten.
- Community-Beobachtungen und eigene Messungen bleiben von offiziellen Fakten unterscheidbar.
- Nicht belegte Meta-Scores bleiben leer.
- Asset-Verweise sind optional und bedeuten keine Bildlizenz.

## Review Focus

- V1-Datenbank mit vorhandenen Quellen, Karten und Apex-Einträgen: Instrumentationstest prüft Erhalt nach Migration.
- Build mit doppeltem Slot: Primärschlüssel `(buildId, slotId)` verhindert zwei Attachments desselben Slots.
- Entfernte Quell- oder Parent-Datensätze: Fremdschlüssel-/Löschverhalten wird im Schema eindeutig festgelegt.
- Optionale Quelle/Asset-Referenz: NULL bleibt gültig und darf keine Lizenz oder Verifikation behaupten.
- Bestehende Messwerte ohne passenden Build: Tabelle bleibt migrationstechnisch unberührt.

---

### Task 1: Schema-Migration rückwärtskompatibel absichern

**Files:**
- Modify: `app/build.gradle.kts`
- Modify: `app/src/main/java/com/zonepulse/app/data/ZonePulseDatabase.kt`
- Test: `app/src/androidTest/java/com/zonepulse/app/data/ZonePulseDatabaseMigrationTest.kt`

**Interfaces:**
- Produces: Room-generierte Auto-Migration 1→2 und 2→3; Datenbank-Version `3`.

- [x] Instrumentationstest erzeugt V1-Schema, schreibt Quelle, Katalogstatus, Karte, Apex-Eintrag und Messsatz, migriert auf V3 und prüft Daten, fünf neue Tabellen sowie Apex-Slot-Default.
- [x] Test vor der Implementierung ausgeführt; er scheiterte erwartungsgemäß an den fehlenden Katalogtabellen.
- [x] Test Runner konfigurieren; `ZonePulseDatabase` als Version 3 mit `@AutoMigration(from = 1, to = 2)` und `@AutoMigration(from = 2, to = 3)` registrieren. Room führt beide Auto-Migrationen im Datenbank-Builder mit.
- [x] Exportiertes Schema erzeugt und Instrumentationstest auf dem angeschlossenen S25 ausgeführt.

### Task 2: Waffen- und Build-Katalog ergänzen

**Files:**
- Modify: `app/src/main/java/com/zonepulse/app/data/Entities.kt`
- Modify: `app/src/main/java/com/zonepulse/app/data/ZonePulseDatabase.kt`
- Modify: `app/src/main/java/com/zonepulse/app/data/CatalogRepository.kt`
- Test: `app/src/androidTest/java/com/zonepulse/app/data/WeaponCatalogDaoTest.kt`

**Interfaces:**
- Produces: Entities `WeaponEntity`, `WeaponAttachmentEntity`, `WeaponAttachmentCompatibilityEntity`, `WeaponBuildEntity`, `WeaponBuildAttachmentEntity`.
- Produces: DAO-Reads `observeWeapons()`, `observeBuilds(modeId, patchId)`, `observeAttachmentsForBuild(buildId)`.
- Produces: `CatalogRepository`-Flow für Waffen und Builds.

- [x] DAO-Instrumentationstest prüft Kompatibilität, Apex-Sperrslots, geordnete Build-Slots, optionale Quelle/Asset-Referenzen und eindeutige Slot-Belegung.
- [x] Duplicate-Slot-Test vor der Änderung ausgeführt; er zeigte, dass `@Upsert` denselben Slot still überschreibt.
- [x] Neue Tabellen mit Quellen-FK `SET NULL`, Build→Weapon `CASCADE`, BuildAttachment→Build `CASCADE` und BuildAttachment→Attachment `RESTRICT` definieren; Kompatibilität mit stabilen IDs und optionaler Quelle abbilden.
- [x] DAO/Repository und `@Database` ergänzen; Build-Aufsätze nur slot- und waffenkompatibel atomar ersetzen; keine Testdaten als Produktionskatalog einfügen.
- [x] Instrumentationstests (2/2), Unit-Tests (23/23), `lintDebug` und `assembleRelease` ausführen.
