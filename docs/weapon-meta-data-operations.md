# ZonePulse – Betriebsstrategie: Waffen- und Meta-Datenkatalog

Stand: 5. Dezember 2026  
Geltungsbereich: Fachlicher und operativer Leitfaden für Aufbau, Pflege, Qualitätssicherung und spätere Auslieferung des ZonePulse-Waffen- und Meta-Katalogs (Solo-/Kleinentwicklung).  
Bezugsdokumente: [weapon-data-and-image-rights.md](weapon-data-and-image-rights.md) · [release-readiness.md](release-readiness.md) · [meta-score-design.md](meta-score-design.md) · [meta-arsenal-screen-spec.md](meta-arsenal-screen-spec.md) · [warzone-terminology.md](warzone-terminology.md)

> **Grundsatz:** Dieses Dokument beschreibt den **Soll-Betriebsprozess** und das **Ziel-Datenmodell** ohne Änderung am aktuellen Produktivcode. Alle konkreten Beispielwerte in JSON- oder Tabellen-Skizzen sind **Schema-Platzhalter** (`<...>`), keine Live-Waffenwerte. Fehlende Mess-, Build- oder Lizenzdaten bleiben im Produkt bewusst `—` bzw. ein erklärter Leerzustand.

---

## 1. Leitlinie: Vier Wissensklassen strikt trennen

ZonePulse vermischt in Datenbank, Redaktion und UI niemals verschiedene Wahrheits- und Rechtsstufen. Jeder Eintrag gehört eindeutig zu **genau einer** der folgenden vier Klassen:

| Klasse | Was dazu gehört | Zulässige Herkunft | Kennzeichnung in Betrieb & UI | Darf Lücken schätzen? |
| :--- | :--- | :--- | :--- | :--- |
| **1. Offizielle Fakten** | Waffenname, Kategorie, Spielherkunft, Aufsatz-Kompatibilität, Apex-Aufsatz + gesperrte Slots, Verfügbarkeit (`LIVE` / `IN_SEASON` / `EVENT`), Patch-Historie | Ausschließlich Primärquellen unter `callofduty.com`, `support.activision.com` und dem auf `callofduty.com/patchnotes` verlinkten Raven-Software-Trello-Board | `Offiziell · <Patchversion>` | **Nein** |
| **2. Eigene reproduzierbare Messungen** | TTK nach Distanz/Rüstung, ADS, Sprint-to-Fire, Bullet Velocity, Nachlade-/Magazinwerte, Rückstoßprotokoll, bedingte One-shot-Reichweite, **ZonePulse Meta Score** | Eigene, protokollierte Messreihen im definierten Testszenario mit Rohdaten-Nachweis | `Messung · Vertrauen A/B/C` oder `—` | **Nein** (`NONE` → `—`) |
| **3. Community-Beobachtungen** | Pick-Rates, Nutzungstrends, Top-Listen nach Modus | Nur Quellen mit schriftlicher Freigabe oder ausdrücklich erlaubter Lizenz **oder** eigene freiwillige, opt-in erfasste ZonePulse-Nutzung | `Community · <Quelle> · <Methode> · <Datum>` | **Nein** (und nie als In-Game-Pickrate ausgeben, wenn nur Web-Klicks gemessen werden) |
| **4. Redaktionelle Build-Empfehlung** | Kuratierte Loadout-Vorschläge (`Empfohlen` / `Alternative`) je Modus und Rolle + kurze Begründung | `ZonePulse Redaktion` nach Review gegen offiziellen Patchstand | `Empfehlung · Redaktion · <Patchstand>` | **Nein** (darf ohne Messung erscheinen, Score bleibt dann `—`) |

**Warum diese Trennung zwingend ist:**
- Offizielle Patchnotes belegen, *was existiert* und *was geändert wurde*, liefern aber oft nur relative Deltas (z. B. *„Max Damage Range erhöht“*) statt vollständiger TTK-Kurven.
- Eine Community-Liste zeigt *Aufmerksamkeit oder Nutzung*, beweist aber keinen eigenen Messwert (`Meta Score` bleibt unabhängig davon `—`, solange keine Messung vorliegt).
- Eine redaktionelle Empfehlung ist ein kuratiertes Loadout für einen konkreten Einsatz, kein offizieller Activision-Wert.

---

## 2. Benötigte Datenobjekte (Soll-Modell vs. heutiger Room-Stand)

Im aktuellen App-Code ([Entities.kt](file:///D:/ZonePuls/app/src/main/java/com/zonepulse/app/data/Entities.kt)) existieren `ContentSourceEntity`, `CatalogStateEntity`, `GameMapEntity`, `ApexAttachmentEntity` und `MetaScoreMeasurementEntity`. Room-Version 3 ergänzt außerdem `WeaponEntity`, `WeaponAttachmentEntity` (inklusive `blockedSlots` für Apex-Umbauten), `WeaponAttachmentCompatibilityEntity`, `WeaponBuildEntity` und `WeaponBuildAttachmentEntity`. Das sind Kataloggrundlagen, noch kein befüllter Release-Katalog. Für den vollständigen Waffen-/Meta-Betrieb werden weiterhin folgende Fachobjekte benötigt:

| Objekt | Zweck | Pflichtfelder (Kern) | Ist-Stand im Code |
| :--- | :--- | :--- | :--- |
| **`ContentSource`** | Nachweis jeder externen oder eigenen Quelle | `sourceId`, `url`, `publisher`, `sourceType` (`OFFICIAL` \| `OWN_TEST` \| `COMMUNITY` \| `EDITORIAL`), `licenseStatus`, `attributionRequired`, `checkedAt` | Teilweise vorhanden (`ContentSourceEntity` ohne `licenseStatus`/`sourceType`) |
| **`PatchRelease`** | Eindeutige Anker-Version für alle zeitabhängigen Aussagen | `patchId`, `patchVersion` (z. B. `S1-Reloaded-2026-12-02`), `gameScope`, `modeScopes[]`, `publishedAt`, `sourceId`, `supersedesPatchId?`, `status` (`LIVE` \| `ROLLED_BACK`) | Fehlt als eigene Tabelle (bisher nur `CatalogStateEntity.version: Int`) |
| **`GameModeConfig`** | Strikte Trennung der Spielmodi inkl. Regelkontext | `modeId` (`BR` \| `RESURGENCE` \| `DMZ`), `displayNameKey`, `defaultArmorProfile`, `hasGulag`, `autoRedeploy`, `rulesSummaryKey` | Teilweise in `GameCatalog` / UI; nicht im JSON-Katalog |
| **`Weapon`** | Kanonischer Waffeneintrag aus offiziellen Fakten | `weaponId`, `displayName`, `category` (`AR`, `SMG`, `LMG`, `SNIPER`, …), `gameOrigin`, `availableModes[]`, `assetId?`, `officialSourceId`, `lastOfficialPatchId`, `retrievedAt`, `approvalStatus` | Teilweise als `WeaponEntity` (ID, Name, Klasse, optionale Asset-Referenz/Quelle, Katalogversion); Spielherkunft, Modusfreigabe und Freigabestatus fehlen noch |
| **`Attachment`** | Kompatible Standard- und Apex-Aufsätze | `attachmentId`, `weaponId?` (oder Klassen-Mapping), `slot` (Gunsmith-Slots: `OPTIC` / Visier, `MUZZLE`, `BARREL`, `UNDERBARREL`, `MAGAZINE`, `LASER`), `displayName`, `isApex`, `officialEffectSummary`, `blockedSlots[]`, `availabilityStatus` (`LIVE` \| `IN_SEASON_LOCKED` \| `EVENT`), `officialSourceId`, `patchId`, `approvalStatus` | `WeaponAttachmentEntity` und Kompatibilitäts-Join vorhanden; `blockedSlots` ist aktuell kommaseparierter Text; kuratierte Einträge/Freigabestatus fehlen |
| **`MetaBuild`** | Redaktionelles Loadout für Modus + Rolle | `buildId`, `weaponId`, `modeId`, `role` (`CLOSE` / Close Range \| `LONG_RANGE` / Long Range \| `SNIPER_SUPPORT` / Sniper / Support), `recommendationTier` (`RECOMMENDED` \| `ALTERNATIVE`), `focusLabel`, `orderedSlots[]` (`{ slot, attachmentId, isApex }`), `rationale`, `curatorLabel`, `buildPatchId`, `reviewedAt`, `approvalStatus` | `WeaponBuildEntity` plus `WeaponBuildAttachmentEntity`; Slot-/Waffenkompatibilität wird beim atomaren Ersetzen geprüft; Empfehlungstier und Begründung fehlen; Release zeigt Leerzustand |
| **`MeasurementScenario`** | Einheitlicher Bezugsrahmen, damit Messwerte vergleichbar bleiben | `scenarioId`, `modeId`, `patchId`, `armorProfile` (`<armor_profile_id>`, dokumentiertes Armor-Plates-Profil), `distanceBucketsMeters[]`, `hitZoneProfile`, `testProtocol`, `recordingFps`, `inputNotes` | Teilweise über `MetaScoreScenario` in [MetaScore.kt](file:///D:/ZonePuls/app/src/main/java/com/zonepulse/app/arsenal/MetaScore.kt) modelliert |
| **`MeasurementSet` & `MetaScoreResult`** | Reproduzierbare Roh-/Normwerte + berechneter Score | `measurementId`, `buildId`, `scenarioId`, `sampleCount`, `ttkByDistance[]`, `adsMs`, `sprintToFireMs?`, `bulletVelocityMps?`, `magazineSize?`, `recoilNotes`, `oneShotCondition?` (7 Pflichtfelder), `subScores` (`damagePressure`, `control`, `handling`, `magazineUptime`, `roleFit`), `metaScore?` (`0..100` \| `null`), `scoreVersion` (`v1`), `trustLevel` (`A` \| `B` \| `C` \| `NONE`), `measuredBy`, `measuredAt`, `sourceId`, `approvalStatus` | Messwertzeile/Score-Eingaben teilweise als `MetaScoreMeasurementEntity`; Repository liefert Messungen nur für APPROVED/STALE-Builds; Rohprotokoll und Mess-Szenario-Tabelle fehlen |
| **`PatchChangeEntry`** | Chronologische Balance-/Inhaltsänderung je Waffe oder Modus | `changeId`, `weaponId?`, `modeScope`, `patchId`, `publishedAt`, `changeType` (`BUFF` \| `NERF` \| `ADJUSTMENT` \| `NEW_CONTENT` \| `FIX`), `officialDeltaSummary`, `sourceId`, `approvalStatus` | Fehlt als eigene Tabelle |
| **`CommunitySnapshot`** | Lizenzierte/erlaubte Pick-Rate-Beobachtung (streng getrennt) | `snapshotId`, `modeId`, `provider`, `methodology` (`WEB_PAGEVIEWS` \| `OPT_IN_APP_LOADOUTS` \| `LICENSED_MATCH_SAMPLE`), `patchLabel`, `sampleSize`, `sourceUpdatedAtUtc`, `checkedAt`, `validMaxAgeDays`, `licenseApprovalRef`, `sourceUrl`, `entries[]` (`{ weaponId, rank, sharePercent? }`) | UI-Typ `MetaWeaponSnapshot` in `MetaWeaponCatalog.kt` vorhanden; Produktivdaten fehlen bis zur Rechteklärung |
| **`AssetRecord`** | Bild-/Icon-Freigabe & Platzhaltersteuerung | `assetId`, `targetType` (`WEAPON` \| `ATTACHMENT` \| `MAP`), `targetId`, `placeholderAssetKey`, `clearedAssetUrl?`, `rightsStatus`, `ownerName`, `licenseType`, `writtenApprovalRef?`, `attributionText?`, `reviewedBy`, `reviewedAt` | Fehlt noch |

**Wichtige Integritätsregeln am Datenmodell:**
1. **`DMZ` bleibt isoliert:** `MetaBuild`, `MeasurementSet` und `CommunitySnapshot` werden immer pro `modeId` abgefragt; für `DMZ` dürfen niemals `BR`- oder `RESURGENCE`-Daten als Ersatz eingeblendet werden (vgl. [release-readiness.md](release-readiness.md)).
2. **Kein One-Shot ohne 7 Pflichtfelder:** `OneShotCondition` (`hitZone`, `maxRangeMeters`, `armorProfile`, `modeId`, `requiredAttachment`, `patchVersion`, `sourceUrl`) bleibt exakt wie in `MetaScore.kt` verbindlich; fehlt ein Feld, zeigt die UI keine One-shot-Aussage.
3. **Rollen-Limit:** Maximal 1 `RECOMMENDED` und 1 `ALTERNATIVE` pro `(modeId, role, patchId)`.

---

## 3. Getrennte Erfassungsprozesse (Solo-/Kleinteam-tauglich)

### 3.1 Offizielle Patchnotes & Guides (Fakten)

**Aktuelle Lage (Stand 05.12.2026):** Laut Prüfung in [meta-arsenal-screen-spec.md](meta-arsenal-screen-spec.md) stellen `callofduty.com` und `support.activision.com` derzeit **keinen dokumentierten öffentlichen REST-API-Endpunkt** und keinen nativen RSS-Feed für vollständige Balance-Changelogs bereit. Das verlinkte Raven-Software-Trello-Board deckt primär Live-Issues/Playlists ab.

**Praxistauglicher Ablauf (15–30 Minuten je Patch):**
1. **Quellenabruf manuell oder über lokales Prüfskript:** Neue Einträge auf `callofduty.com/patchnotes` (EN als Primärtext, DE für Fachbegriffs-Abgleich), `support.activision.com` (Known Issues) und dem offiziellen Trello-Board prüfen.
2. **Draft-Extraktion:** Neue oder geänderte Waffen, Apex-Aufsätze, gesperrte Slots und Balance-Zeilen als `DRAFT` in die lokale Quell-Datei (z. B. kuratiertes JSON/YAML im Repo) eintragen – **wörtliches Delta + exakte Primär-URL + `retrievedAt`**.
3. **Optionaler KI-Entwurf nur als Hilfsmittel:** Falls ein LLM/Parser Text vorstrukturiert, darf das Ergebnis **ausschließlich `DRAFT`** erzeugen. Jede Zahl, jeder Slot-Name und jede Waffen-Zuordnung wird gegen die Originalseite gegengeprüft.
4. **Live-Filter vor Freigabe:** Hinweise mit `(In-Season)`, `(Scheduled)`, Vorab-Blog-Teaser oder `Investigating` bleiben in `IN_SEASON_LOCKED` bzw. `DRAFT` und gehen **nicht** als aktive Live-Fakten in den Katalog.

### 3.2 Reproduzierbare eigene Messungen (TTK, ADS, Recoil, Ballistik)

Da keine offizielle Waffen-Statistik-API existiert und fremde Datenbanken nicht übernommen werden dürfen, baut ZonePulse Messwerte schrittweise und ehrlich über ein schlankes, wiederholbares Eigenprotokoll auf:

1. **Testumgebung festlegen:**
   - Alle Messungen eines `MeasurementSet` laufen im selben Modus-Szenario (`armorProfile`, dokumentiertes Armor-Plates-Profil, Schießstand / Private Match) mit dokumentierter **Bildrate** (mindestens 60 fps, besser 120 fps Videoaufnahme für Frame-Zählung).
   - **Patch-Bindung:** Vor jeder Session aktuelle In-Game-Build-/Patch-Kennung notieren.
2. **Standardisierte Messpunkte je Build:**
   - **TTK:** Gemessen von erstem bestätigtem Schuss-Frame bis Kill-/Down-Trigger bei festgelegten Distanzstufen (z. B. Close Range, mittlere Distanz, Long Range gemäß Rolle) und dokumentierter Trefferzone (Kopf / Oberkörper / Extremitäten).
   - **ADS & Sprint-to-Fire:** Frame-Differenz von Eingabe bis vollständigem Visier-/Fadenkreuz-Zustand (bei 60 fps ≈ 16,7 ms Raster, bei 120 fps ≈ 8,3 ms; Messunsicherheit durch Framerate mitprotokollieren).
   - **Recoil / Kontrolle:** Wand-Spray-Test ohne Gegensteuern über definierte Schusszahl (z. B. vollständiges Magazin) aus fester Distanz; Auswertung als dokumentierte Abweichung/Richtung + knappe `recoilNotes`.
   - **Durchhaltevermögen:** Magazingröße (Fakt) + gemessene Nachladezeit (Tactical / Empty Reload).
   - **Sniper One-Shot:** Nur prüfen, wenn Kopf-/Brusttreffer gegen das angegebene `armorProfile` im Zielmodus auf gemessene Distanz reproduzierbar zum Down/Kill führt; alle 7 Bedingungen vollständig eintragen.
3. **Wiederholungen & Rohdaten:**
   - Für **Vertrauen A**: mindestens 5 konsistente Wiederholungen pro Kennzahl ohne Ausreißer durch Paketverlust/Lag; Rohdaten (Clip-Referenz oder CSV/Markdown-Protokoll) intern ablegen.
   - Für **Vertrauen B**: 2–4 Wiederholungen oder Teilabdeckung der Distanzen.
   - Fehlende Teilmetriken werden **nicht** interpoliert: Fehlt auch nur einer der 5 Faktoren in `MetaScoreInputs`, bleibt `metaScore = null` (`—`), wie bereits in `calculateMetaScore()` ([MetaScore.kt](file:///D:/ZonePuls/app/arsenal/MetaScore.kt)) erzwungen.
4. **Kalibrierung des Meta Score v1:**
   - Die aktuelle Gewichtung (`35 % Schadensdruck / 25 % Kontrolle / 20 % Handling / 15 % Durchhaltevermögen / 5 % Rollenpassung`) ist eine **Start-Hypothese** ([meta-score-design.md](meta-score-design.md)). Erst wenn ausreichend reale Messsätze über mehrere Waffenklassen vorliegen, wird die Normierung innerhalb der Rolle kalibriert; jede Gewichtungsänderung erhöht `scoreVersion` (z. B. `v1` → `v2`), sodass alte Stände nie still umgedeutet werden.

### 3.3 Community-Pick-Rates & Nutzungstrends (Beobachtungen)

**Aktuelle Rechts- und Faktenlage (Stand 05.12.2026):**
- Laut [release-readiness.md](release-readiness.md) verlangen die **GGRanked-Nutzungsbedingungen (Stand 19.11.2026)** für kommerzielle Nutzung eine ausdrückliche Erlaubnis – dies ist ein offener **Release-Blocker**; der Debug-Snapshot bleibt streng auf `src/debug` begrenzt.
- Laut [weapon-data-and-image-rights.md](weapon-data-and-image-rights.md) misst CODMunitys Popularity-Seite *Seitenaufrufe auf der eigenen Website*, nicht In-Game-Matches; fremde Ranglisten/Datenbanken werden nicht gescrapt oder gespiegelt.
- Für beliebige Dritt-Apps wurde keine öffentliche Activision-Statistik-API dokumentiert gefunden.

**Betriebsregeln für Community-Daten:**
1. **Keine unlizenzierten Drittdaten im Release:** Ohne schriftliche Lizenz/Erlaubnis bleibt der Community-Top-5-Bereich im Release im erklärten Leerzustand (oder speist sich künftig aus freiwilligen, anonymisierten Opt-in-Loadouts von ZonePulse-Nutzern, falls datenschutzrechtlich sauber eingeführt).
2. **Methodik-Pflichtfeld:** Jeder `CommunitySnapshot` trägt sichtbar `methodology`, `provider`, `sampleSize`, `sourceUpdatedAtUtc` und `checkedAt`.
3. **Verbot falscher Äquivalenz:** Ein Web-Trend-Ranking darf niemals als „In-Game Pick Rate“, „offizielles Meta“ oder „ZonePulse Score“ bezeichnet werden.

---

## 4. Qualitätsstatus, Unsicherheit und Alter der Daten

### 4.1 Lebenszyklus eines Datensatzes (`approvalStatus`)

| Status | Bedeutung | Sichtbar in Release-App? |
| :--- | :--- | :--- |
| **`DRAFT`** | Neu aus Patchnotes, Messung oder Quelle erfasst; noch ungeprüft | **Nein** |
| **`APPROVED`** | Gegen Primärquelle / Messprotokoll / Rechte-Check geprüft und freigegeben | **Ja** |
| **`STALE`** | Technisch noch gültig gespeichert, aber durch neueren Patch oder Ablaufdatum überholt | **Eingeschränkt** (mit Warnhinweis; bei gebuffter/generfter Waffe Messwerte → `C` oder `—`) |
| **`DEPRECATED`** | Fachlich ersetzt durch neuere Revision / neueren Patch | **Nein** (nur in historischer Patch-Historie, falls vorgesehen) |
| **`REVOKED`** | Fehlerhafter Messsatz oder entzogene/ungeklärte Quelle/Lizenz | **Nein** (sofort beim nächsten Sync entfernt/ausgeblendet) |

### 4.2 Vertrauensstufen & Unsicherheit (`TrustLevel`)

Konsistent mit [meta-score-design.md](meta-score-design.md) und `TrustLevel` in [MetaScore.kt](file:///D:/ZonePuls/app/arsenal/MetaScore.kt):

- **`A` (Hoch / Geprüft):** Aktueller Patchstand, alle 5 Score-Faktoren vollständig, dokumentiertes `MeasurementScenario`, ≥ 5 Wiederholungen pro Messreihe, überprüft.
- **`B` (Mittel / Teilabdeckung):** Aktueller Patchstand, vollständige Score-Inputs, aber geringere Stichprobe (2–4 Wiederholungen) oder schmaleres Distanz-/Szenario-Set.
- **`C` (Vorläufig / Alt-Patch):** Entweder kuratierter Zwischenstand *mit* expliziter Unsicherheitsnotiz **oder** Messung vom vorherigen Patchstand, solange ein neuerer Patch keine direkte Änderung an dieser Waffe belegt (mit Warnbanner in der Detailansicht).
- **`NONE` (Noch keine Daten → `—`):** Mindestens ein Pflichtfeld im Szenario oder bei den Score-Eingaben fehlt, oder die Waffe wurde im aktuellen Patch offiziell geändert und noch nicht nachgemessen.

### 4.3 Alter und Verfallsregeln (Staleness Rules)

| Datentyp | Normales Frischefenster | Auslöser für Herabstufung / Ausblendung | Verhalten in der App |
| :--- | :--- | :--- | :--- |
| **Offizielle Fakten (`Weapon`, `Attachment`)** | Gültig bis zum nächsten Patch, der die Entität ändert | Neue offizielle Patchnotes mit Änderung an der Waffe/dem Aufsatz | Aktualisierter Patchstand überlagert alten Stand; Historie bleibt in `PatchChangeEntry` |
| **Eigene Messungen & `MetaBuild`** | Gültig für `buildPatchId` / `scenario.patchId` | **Harter Trigger:** Neuer Patch ändert Schaden, Reichweite, Multiplikator, ADS oder Rückstoß dieser Waffe/dieses Aufsatzes | **Sofort** beim Patch-Eintrag: betroffene Messungen auf `NONE` (`—`) oder (bei nur indirekten Meta-Verschiebungen) `C` + Banner *„Vorheriger Patch – Nachprüfung offen“* |
| **Community-Snapshot** | `0–2 Tage` ab `checkedAt` (entspricht `isMetaSnapshotFresh` in [MetaWeaponCatalog.kt](file:///D:/ZonePuls/app/src/main/java/com/zonepulse/app/ui/arsenal/MetaWeaponCatalog.kt)) | `ageInDays > 2` oder neuer Balance-Patch zwischen `sourceUpdatedAtUtc` und heute | Veralteter Snapshot wird nicht als „aktuell“ gezeigt, sondern als veraltet markiert bzw. ausgeblendet |
| **Assets / Bilder** | Bis Widerruf oder Ablauf einer befristeten Lizenz | Ablaufdatum erreicht oder Rechteinhaber-Widerruf | Sofortiger Rückfall auf `placeholderAssetKey` |

---

## 5. Patch-Update-Workflow und Rücknahme fehlerhafter Datensätze

### 5.1 Standard-Workflow bei Season-Update, Reloaded-Patch oder Hotfix

Ein einfacher, fester Ablauf für 1–2 Personen, der im Git-Repository (z. B. später in einem Verzeichnis `catalog-source/`) mit Review-Checkliste funktioniert:

1. **Triage (Tag 0, 10–15 Min.):**
   - Offizielle Patchnotes sichern (`URL`, Veröffentlichungsdatum, Patch-ID anlegen).
   - Liste aller geänderten Waffen, Aufsätze und Modi erstellen.
2. **Invalidierung zuerst (Sicherheit vor Schnelligkeit):**
   - Alle bestehenden `MeasurementSet`-Einträge für direkt geänderte Waffen sofort auf `STALE` bzw. `NONE` markieren, damit nach dem Patch keine alten TTK- oder One-shot-Werte weiter als aktuell ausgegeben werden.
3. **Fakten & Builds pflegen (`DRAFT` → `APPROVED`):**
   - Neue Waffen/Apex-Aufsätze/Patch-Deltas mit Primärquelle erfassen; `(In-Season)`-Inhalte gesperrt markieren.
   - Betroffene `MetaBuild`-Empfehlungen gegen kompatible Aufsätze prüfen und ggf. auf `STALE` oder neues `buildPatchId` setzen.
4. **Mess-Priorisierung (Top-Down):**
   - Zuerst Meta-relevante Änderungen in `BR` und `RESURGENCE` nachmessen (`Vertrauen B` für schnellen Start, danach `A` durch Wiederholungen). Waffen ohne Messung erscheinen ehrlich mit `—`, blockieren aber das Patch-Release der Fakten und Builds nicht.
5. **Validierung & Export:**
   - Schema-Check (alle Pflichtfelder, keine unbekannten `sourceId`s, keine `DRAFT`/`REVOKED`-Einträge, keine ungeklärten Assets, kein `metaScore != null` bei `NONE`).
   - Neue Katalogversion bauen, signieren und veröffentlichen.

### 5.2 Rücknahme fehlerhafter Datensätze (Rollback & Revocation)

Fehler (z. B. falsch zugeordneter Aufsatz, Zahlendreher bei TTK, versehentlich verknüpfte nicht-lizenzierte Quelle) müssen ohne App-Update über das Katalog-Paket korrigierbar sein:

1. **Monoton steigende `catalogVersion`:** Eine Korrektur veröffentlicht **niemals** dieselbe Versionsnummer neu, sondern inkrementiert `catalogVersion` (z. B. `14` → `15`), auch wenn sie technisch inhaltlich auf Stand `13` zurückgeht. So erkennt jeder Offline-Client sicher ein Update.
2. **Datensatz-Rückruf (`REVOKED` / Tombstone):**
   - Einzelne fehlerhafte `buildId`s, `measurementId`s oder `snapshotId`s werden im Paket als `REVOKED` markiert (oder beim Full-Snapshot nicht mehr ausgeliefert, da Room beim atomaren Import nur die neue geprüfte Menge übernimmt).
   - Im Begleit-Changelog wird kurz dokumentiert: betroffene ID, Fehlergrund, Korrekturversion.
3. **Notfall-Rollback auf „Last Known Good“:**
   - Ist ein ganzes Katalog-Release fehlerhaft signiert oder strukturell kaputt, verweist `manifest.json` auf das vorherige geprüfte Paket (`catalog-<v-1>.json`) unter neuer Manifest-Revision bzw. neu verpackter `catalogVersion = v+1` mit altem Inhalt.
4. **Nacharbeit:**
   - Ursache in der Checkliste ergänzen (z. B. fehlender Validator-Test für `blockedSlots` oder `OneShotCondition`) und erst danach neuen Datenstand freigeben.

---

## 6. ZonePulse-eigene Update-Schnittstelle (signierter JSON-Katalog & Offline-Cache)

ZonePulse betreibt bewusst **keinen eigenen Datenbank-Server und keine Nutzerkonten**, sondern lädt signierte Katalog-Pakete über statisches HTTPS-Hosting (z. B. GitHub Pages / GitHub Releases / eigenes CDN), gesteuert über das optionale Gradle-Property `-Pzonepulse.catalogManifestUrl=https://.../manifest.json` (`BuildConfig.CATALOG_MANIFEST_URL`).

### 6.1 Zwei-Datei-Modell (`manifest.json` + `catalog-v<version>.json`)

1. **`manifest.json`** (klein, sparsam über `ETag` / `If-None-Match` per `WorkManager` alle 12 Stunden + 6h-gedrosseltem App-Start-Check abgerufen):
   ```json
   {
     "schemaVersion": 1,
     "catalogVersion": 4,
     "patchId": "season-1-reloaded",
     "patchLabel": "Season 1 Reloaded",
     "publishedAtUtc": "2026-12-05T12:00:00Z",
     "minAppVersionCode": 1,
     "catalogUrl": "https://<host>/catalog-v4.json",
     "catalogSha256": "<hex_sha256_of_catalog_bytes>",
     "signatureAlg": "SHA256withECDSA",
     "signature": "<base64_signature_over_canonical_manifest_payload>",
     "revokedBuildIds": []
   }
   ```
2. **`catalog-v<version>.json`** (vollständiger, normalisierter Snapshot analog `app/src/main/assets/catalog-seed.json`):
   - Enthält `sources`, `maps`, `apexAttachments`, `weapons`, `weaponAttachments` (alle 10 Gunsmith-Slots + `APEX`), `compatibility`, `builds` (inkl. `recommendationTier`, `focusLabel`, `rationale`), `rankings` (pro `modeId`, `DMZ` strikt isoliert), `measurements` (nur vollständige Messreihen mit Vertrauen `A`/`B`/`C`, sonst leer `[]` → `—`) und `patchChanges`.

### 6.2 Schlüsselverwaltung & Signierung (`tools/catalog/CatalogSigner.java`)

1. **Schlüsselpaar erzeugen (einmalig offline / JDK 17+):**
   ```bash
   java tools/catalog/CatalogSigner.java keygen
   ```
   - `PUBLIC_KEY_SPKI_BASE64` wird in `CatalogSignatureVerifier.TRUSTED_PUBLIC_KEYS_BASE64` gepinnt (mehrere Schlüssel gleichzeitig für Key-Rotation ohne App-Ausfall unterstützt).
   - `PRIVATE_KEY_PKCS8_BASE64` bleibt **niemals** im App-Quellcode, sondern ausschließlich offline oder als GitHub-Actions-Secret `ZONEPULSE_CATALOG_PRIVATE_KEY`.
2. **Katalog signieren & lokal prüfen:**
   ```bash
   java tools/catalog/CatalogSigner.java sign dist/catalog-v5.json dist/manifest.json https://<host>/catalog-v5.json <PRIVATE_KEY_PKCS8_BASE64>
   java tools/catalog/CatalogSigner.java verify dist/manifest.json dist/catalog-v5.json <PUBLIC_KEY_SPKI_BASE64>
   ```
3. **Prüfpipeline & Atomarer Room-Swap in Android (`CatalogSyncRepository`):**
   - `manifest.json` per HTTPS laden → `SHA256withECDSA` gegen gepinnten P-256 Public Key (`secp256r1`) prüfen (Fail-Closed).
   - `schemaVersion == 1`, `minAppVersionCode <= BuildConfig.VERSION_CODE`, `catalogVersion > localVersion` prüfen.
   - Katalog laden → `SHA-256` der Rohbytes abgleichen → `CatalogPayloadParser` prüft Schema, Referenzen, `USER_CUSTOM`-Verbot für Remote-Daten, Apex-Slot-Sperren und `DMZ`-Trennung.
   - Übernahme läuft atomar in `database.withTransaction`: Katalog-Tabellen (`sources`, `maps`, `apex_attachments`, `weapons`, `weapon_attachments`, `weapon_attachment_compatibility`, `weapon_builds`, `meta_rankings`, `patch_changes`) werden aktualisiert, **`USER_CUSTOM`-Loadouts sowie eigene Aufsätze und Messwerte bleiben vollständig erhalten**, und `revokedBuildIds` werden sofort widerrufen.
4. **Automatisierte Workflows (`.github/workflows/`):**
   - `watch-cod-patchnotes.yml`: Prüft täglich `callofduty.com/patchnotes` auf neue Warzone/MW4-URLs und erstellt bei Treffern ein Checklisten-Issue.
   - `publish-catalog.yml`: Validiert `catalog-seed.json` via `:app:testDebugUnitTest`, signiert mit `CatalogSigner.java` und baut das statische Bundle (`manifest.json` + `catalog-v<version>.json`).

---

## 7. Bilder-Rechteprozess mit Platzhaltern bis zur Freigabe

Auf Basis von [weapon-data-and-image-rights.md](weapon-data-and-image-rights.md) gilt für alle Waffen-, Aufsatz- und sonstigen Spiel-Grafiken ein strikter **Allowlist-Workflow**:

### 7.1 Verbindliche Asset-Zustände (`rightsStatus`)

| Status | Bedeutung | Darstellung in der App | Export in Release-Katalog? |
| :--- | :--- | :--- | :--- |
| **`PLACEHOLDER_ICON`** | Standardzustand für alle Waffen/Aufsätze ohne geklärte Original-Grafik | Neutrale, selbst erstellte Vektor-Klassen-Silhouetten (AR, SMG, Sniper, …) oder taktische UI-Badges | **Ja** (nur eigene Vektoren) |
| **`LEGAL_REVIEW_PENDING`** | Anfrage an Rechteinhaber/Markenportal gestellt oder rechtliche Prüfung läuft | Weiterhin **`PLACEHOLDER_ICON`** | **Nein** (Originaldatei bleibt blockiert) |
| **`CLEARED_DIRECT`** | Schriftliche Erlaubnis/Lizenz für kommerzielle App-Nutzung liegt dokumentiert vor (inkl. zulässiger Kanäle/Regionen) | Freigegebenes Asset | **Ja** (mit Beleg-ID) |
| **`CLEARED_WITH_ATTRIBUTION`** | Freigabe liegt vor, verlangt sichtbaren Urheber-/Markenhinweis | Freigegebenes Asset + Pflicht-Attribution in `Quellen & Vertrauen` | **Ja** |
| **`REJECTED` / `TAKEDOWN`** | Nutzung abgelehnt, unklar oder widerrufen | Sofortiger Rückfall auf **`PLACEHOLDER_ICON`** | **Nein** (`revokedAssetIds`) |

### 7.2 Praktischer Ablauf für ein neues Bild-Asset

1. **Standardmäßig mit Platzhalter starten:** Jede neue Waffe erhält zunächst nur `placeholderAssetKey` (z. B. generisches `weapon_class_ar`, `weapon_class_smg`). Kein Blocker für Katalog- oder UI-Arbeit.
2. **Kein Scraping, kein Hotlinking, keine Game-Extraktion:** Keine Bilder von CODMunity (`assets.codmunity.gg`), WZHUB, Wikis oder aus Spieldateien kopieren (ein eigenes CDN eines Drittanbieters ist kein Lizenznachweis).
3. **Asset-Register führen:** Vor Freigabe eines echten Bildes müssen `ownerName`, `originUrl`, `licenseType`, `writtenApprovalRef`, `commercialUseAllowed = true`, `attributionText`, `reviewedBy` und `reviewedAt` vollständig ausgefüllt sein.
4. **Automatisches Export-Gate:** Das Katalog-Build-Skript bricht ab oder schließt das Bild aus, wenn `rightsStatus` nicht `CLEARED_DIRECT` oder `CLEARED_WITH_ATTRIBUTION` ist.
5. **Takedown-Bereitschaft:** Bei Zweifeln oder Rechtehinweis reicht das Entfernen der `assetUrl` und Eintragen in `revokedAssetIds` im nächsten signierten Katalog – die App fällt ohne Code-Update sauber auf `placeholderAssetKey` zurück.

---

## 8. Offene rechtliche & produktseitige Prüfungen (bewusst nicht vorweggenommen)

Folgende Punkte sind Stand **5. Dezember 2026** **offen** und dürfen erst nach schriftlicher Freigabe bzw. qualifizierter rechtlicher Prüfung geschlossen werden:

1. **Verwendung von Marken-/Waffennamen und Original-Waffenrenders in einer kommerziellen/Store-App:** Activisions Brand-Portal bezeichnet dortige Standard-Assets als nicht-kommerziell und behält Rechte vor ([COD Brand Assets Terms](https://brand.callofduty.com/terms-and-conditions), [Activision Terms of Use](https://www.activision.com/legal/terms-of-use)). Ob und unter welchen Auflagen redaktionelle/informative Nennung von Waffennamen zulässig ist und wann für Bilder eine ausdrückliche Lizenz nötig ist, ist **als offene Rechtsprüfung** zu behandeln.
2. **Kommerzielle / Store-Nutzung von Dritt-Rankings (z. B. GGRanked):** Laut [release-readiness.md](release-readiness.md) ist vor Store-Nutzung eine ausdrückliche schriftliche Erlaubnis einzuholen oder auf eine andere zulässige/eigene Datenbasis umzustellen.
3. **Freiwilliger Screenshot-/OCR-Import oder Opt-in-Loadout-Teilung:** Falls Nutzer künftig freiwillig eigene Loadouts oder Match-Endscreens teilen, sind DSGVO-/Store-Datenschutzvorgaben (Data Safety, Einwilligung, Löschung, lokale Verarbeitung vor Upload) vorab festzulegen.
4. **TTS-/Audio-Effekte:** Keine Original-CoD-Sounds ohne Lizenz übernehmen; nur System-TTS oder selbst erzeugte bzw. lizenzfreie UI-Töne verwenden.

---

## 9. Minimale Solo-Checkliste vor jedem Katalog-Release

- [ ] Alle neuen/geänderten Fakten stammen aus verlinkter offizieller Primärquelle mit `retrievedAt` und `patchVersion`.
- [ ] Keine `(In-Season)`-, `(Scheduled)`- oder `Investigating`-Einträge sind als `LIVE` markiert.
- [ ] Nach Balance-Patch wurden alle direkt geänderten Waffen bei den Messungen zunächst auf `NONE` (`—`) oder nach neuer Messung freigegeben.
- [ ] Kein Build hat `metaScore != null` ohne vollständiges `MeasurementScenario` und gültige 5 Eingabefaktoren.
- [ ] Keine One-shot-Aussage ohne alle 7 Pflichtfelder.
- [ ] Maximal 1 `RECOMMENDED` und 1 `ALTERNATIVE` pro Modus und Rolle; `DMZ` bleibt sauber getrennt.
- [ ] Community-Daten (falls überhaupt enthalten) haben geprüfte Erlaubnis, Methodik-Hinweis, Stichprobe und aktuelles Abrufdatum.
- [ ] Alle Bilder ohne `CLEARED_DIRECT`/`CLEARED_WITH_ATTRIBUTION` stehen auf `PLACEHOLDER_ICON`.
- [ ] `catalogVersion` wurde streng erhöht, Hash berechnet und das Paket signiert + einmal offline in einem frischen App-Install getestet.
