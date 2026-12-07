# ZonePulse – Mobiler UX-Entwurf: Meta & Loadouts

Stand: 5. Dezember 2026  
Status: Produkt-Sollbild; implementierte Abweichungen und Release-Lücken stehen in [release-readiness.md](release-readiness.md).  
Layout-/Funktionsreferenz: Desktop-/Web-Muster der vom Nutzer gezeigten Axion-Ansicht (Modusauswahl, Patch-/Datenstand, Builds nach Rolle, Aufsätze, optionale Detailwerte, optionaler Vergleich, Änderungshistorie) — reduziert auf ein werbefreies, COD-taktisches Einhand-Layout für Android.

---

## 1. Leitprinzipien

- **Werbefrei & COD-taktisch:** Dunkle Flächen (Near-Black, Gunmetal, Stahlgrau), Amber/Orange als primärer Fokus-Akzent, Signalgrün sparsam für „Verifiziert / Live“, Gold für Apex-Markierung, Rot für Warnung/Nerf. Touch-Ziele mindestens 48 dp, hoher Kontrast im Match.
- **Schnell scannbar, Meta sichtbar:** Einspaltige Ansicht. Oben steht eine klar erkennbare **Top 5** der Waffen für den gewählten Modus; per „Weitere Waffen“ wird die restliche Rangliste aufgeklappt. Filter reduzieren die Liste, ohne Top 5 und Rest zu vermischen.
- **Rangliste ist keine Loadout-Empfehlung:** Community-Nutzungs-/Pick-Rankings dürfen als solche mit Anbieter, Abrufdatum und Stichprobe erscheinen. Sie werden nicht als ZonePulse Score oder offizielle Statistik dargestellt. Top-5-Einträge zeigen zunächst Waffen und Klasse; Attachments, TTK, One-shot und Empfehlungen kommen erst mit eigenen geprüften Datensätzen.
- **Keine Übernahme fremder Builds, Scores oder Messwerte:** CODMunity bleibt Funktions-/Layoutreferenz. Community-Ranglisten sind nur mit klarer Attribution und zulässiger Nutzung möglich; sie sind separat von offiziellen Fakten, ZonePulse-Redaktion und eigenen Messungen zu kennzeichnen.
- **Aktueller Community-Snapshot:** Die GGRanked-Daten dienen derzeit nur als lokale Debug-Vorschau. Deren Nutzungsbedingungen verlangen für kommerzielle Nutzung eine ausdrückliche Erlaubnis; Release-Builds zeigen bis zur Freigabe keinen Community-Ranglisten-Datensatz. Details und Ersatzpfad stehen in [release-readiness.md](release-readiness.md).
- **Schema-Hinweis:** Alle in diesem Dokument genannten Beispiele für Felder, Werte oder Zustände sind **Schema-Platzhalter** (`<Platzhalter>`), keine Produktiv- oder Messfakten.

---

## 2. Datentrennung & Datenvertrauen

ZonePulse trennt in UI und Datenmodell drei Informationsarten sichtbar voneinander:

| Informationsart | Inhalt | Herkunft / Quelle | Kennzeichnung in der UI |
| :--- | :--- | :--- | :--- |
| **1. Offizielle Fakten** | Waffenname, Aufsatz-Kompatibilität, Apex-Effekt, blockierte Slots, Patch-Historie | Ausschließlich offizielle Activision-/CoD-Quellen (`callofduty.com`, `support.activision.com`) mit URL, Patchversion und Abrufdatum | `Offiziell · <Patchversion>` |
| **2. Redaktionsempfehlung** | Kuratierter Build (Rolle, Aufsatzwahl) für einen Modus | `ZonePulse Redaktion` mit Prüfdatum (`reviewedAt`) und Build-Patchstand | `Empfehlung · Redaktion` |
| **3. Eigene Messungen** | TTK nach Distanz, ADS, Bullet Velocity, Recoil, One-shot-Bedingung, ZonePulse Meta Score | Eigene reproduzierbare Tests mit hinterlegtem Testszenario, Patchversion und Vertrauensstatus | `Messung · Vertrauen A/B/C` oder `—` |

**Stufen des Datenvertrauens (nur für eigene Messungen):**
- **Vertrauen A:** Vollständiger, aktueller Messsatz auf aktuellem Patchstand mit dokumentiertem Testprotokoll und ausreichender Stichprobe.
- **Vertrauen B:** Gültige Messung auf aktuellem Patchstand mit geringerer Wiederholungszahl oder Teilabdeckung.
- **Vertrauen C:** Vorläufiger Messsatz oder Messung von vorherigem Patchstand vor Nachprüfung (mit Warnhinweis).
- **Noch keine Daten (`NONE`):** Messwerte fehlen oder sind unvollständig → UI zeigt `—`, keinen Meta Score und keine One-shot-Aussage.

---

## 3. Bildschirmhierarchie

### 3.1 Hauptansicht: Meta-Übersicht (maximal reduziert)

1. **Kopfzeile (Sticky Top Bar)**
   - Titel: `Meta`
   - Rechts: Button **Vergleich** (`0/2` bis `2/2` bei aktiver Auswahl) + Info-Icon (`Quellen & Vertrauen`).
2. **Modus-Auswahl (Hauptfilter 1, Segmented Control)**
   - `Battle Royale` | `Wiederauferstehung` *(Resurgence)* | `DMZ`
   - Wechselt sofort Modus, Regelkontext und die dafür freigegebenen Builds.
3. **Datenstand-Leiste (1 kompakte Zeile)**
   - Links: `Patch: <offizielle Patchversion & Datum>` · `<Cache-Status>` (`Aktuell` / `Offline`).
   - Rechts: Update-Symbol (manueller Abruf).
4. **Rollen-Filter (Hauptfilter 2, horizontale Chip-Leiste)**
   - `Alle` | `Nahkampf` | `Long Range` | `Sniper / Support`
   - *Entscheidung zu Apex-Filter:* Auf einen zusätzlichen Apex-Filterchip in der Hauptansicht wird bewusst verzichtet. Bei maximal 2 Builds pro Rolle würde ein dritter Filter die Leiste überladen, statt die Liste zu vereinfachen. Builds mit Apex-Aufsatz tragen stattdessen ein kompaktes Gold-Badge `APEX`.
5. **Build-Liste nach Rolle (höchstens 2 Karten pro Rolle)**
   - Pro Rolle gibt es:
     1. **Genau 1 Hauptkarte (`Empfohlen`)** — visuell hervorgehoben.
     2. **Höchstens 1 Zweitkarte (`Alternative`)** — optisch klar nachrangig und mit Label `Alternative` markiert (entfällt, wenn keine sinnvolle Alternative nötig ist).
   - **Karteninhalt (max. 3 kompakte Zeilen, ohne tiefe Kennzahlen):**
     - **Zeile 1:** `<Waffenname>` + `<Rolle>` + Status-Badge (`Empfohlen` / `Alternative`) + optional `APEX`.
     - **Zeile 2:** `<Kurzer Einsatzzweck>` + `Redaktion · <Patchstand>`.
     - **Zeile 3:** `Meta Score: <0–100 | —>` + `<Vertrauen A/B/C | Noch keine Daten>` + Aktionen `Details` / `Vergleichen`.
   - Tiefergehende Kennzahlen (TTK, Handling, One-shot, Score-Teile) und Änderungshistorie stehen **nicht** auf der Hauptkarte, sondern erst in den Details (3.2).

### 3.2 Detailansicht: Waffe & Build (Push-Screen)

1. **Kontext-Header**
   - `<Waffenname>`, Modus (`BR` / `Wiederauferstehung` / `DMZ`), Rolle, Status (`Empfohlen` / `Alternative`), Patchversion des Builds und getrennte Herkunfts-Badges (`Offizielle Basis`, `Redaktionsempfehlung`, `Vertrauensstatus`).
   - Amber-Warnbanner, falls `buildPatchVersion != currentLivePatchVersion` (*„Build-Stand älter als aktueller Patch – Nachprüfung offen“*).
2. **Aufsatzliste (inkl. Apex-Slot)**
   - **Apex-Slot (oben, Gold-Rahmen, falls verifiziert vorhanden):** Offizieller Aufsatzname, Effekt laut offiziellen Patchnotes, **blockierte Slots** (`<gesperrte Slots>`) und Verfügbarkeit (`<Launch | In-Season | Event>`), jeweils mit Primärquellen-Link.
   - **Standard-Slots:** Nur kompatible, nicht blockierte Slots (`<Slot>: <Aufsatzname>`).
3. **Optionale Detailwerte („Messwerte & Testszenario“)**
   - **Szenario-Kopf (Pflicht vor jeder Zahl):** `<Modus>`, `<Rüstungs-/HP-Profil gemäß Testprotokoll>`, `<Patchversion>`, `<Testprotokoll / Stichprobe>`.
   - **TTK nach Distanz:** kompakte Liste für definierte Distanzstufen (`<Distanzstufe 1..n>: <ms | —>`).
   - **Handling & Ballistik:** `ADS: <ms | —>`, `Bullet Velocity: <m/s | —>`, `Magazin: <Schuss | —>`, `Kontrolle: <Wert/Hinweis | —>`.
   - **One-shot-Block (nur bei Sniper/Marksman und nur mit Bedingungen):**
     - Keine pauschale „One-shot“-Badge.
     - Pflichtfelder: `Trefferzone`, `Max. Reichweite`, `Rüstungsannahme`, `Modus`, `nötiger Aufsatz`, `Patchversion`, `Messquelle`. Fehlt ein Feld, steht dort: *„One-shot nicht belegt“*.
   - **Score-Aufschlüsselung (aufklappbar):** Teilwerte (Schadensdruck, Kontrolle, Handling, Durchhaltevermögen, Rollenpassung) mit Score-Version.
4. **Änderungshistorie (chronologisch, erst hier statt in der Hauptansicht)**
   - **Waffen- & Build-Historie:** Offizielle Balance-Änderungen (Buff/Nerf/Adjustment) mit Datum, Patchversion, Original-Delta aus Patchnotes und klickbarer Primärquelle sowie eigene Build-Revisionen.
   - Sekundärer Einstieg *„Alle Patchnotes im Verlauf“* am Ende der Detailansicht oder über das `Quellen & Vertrauen`-Sheet für globale Warzone-Änderungen (Karten, Modi/Playlists, Loot/Buy Stations, Events).

### 3.3 Optionaler Buildvergleich (2 Builds)

- Maximal **2 Builds** (`Build A` vs. `Build B`), auf Smartphone-Breite als gekoppelte Kennzahl-Zeilen mit Delta.
- **Pflichtabgleich:** Modus, Patchversion und Vertrauensstatus beider Builds stehen oben fest. Bei abweichendem Modus, Patchstand oder Testprotokoll erscheint ein Amber-Warnbanner (*„Abweichende Szenarien – Werte nicht direkt vergleichbar“*).

---

## 4. Interaktionen

| Aktion | Verhalten |
| :--- | :--- |
| **Modus wählen** | Filtert Ansicht auf `Battle Royale`, `Wiederauferstehung` oder `DMZ`; lädt modusspezifische Empfehlungen und Messszenarien. |
| **Rolle wählen** | Filtert auf `Alle`, `Nahkampf`, `Long Range` oder `Sniper / Support` ohne Seitenwechsel. |
| **Build-Karte / `Details` tippen** | Öffnet Detailansicht (3.2) mit Aufsätzen, Apex-Slot, optionalen Messwerten und Änderungshistorie. |
| **`Vergleichen` tippen** | Belegt Slot A/B; bei 2 gewählten Builds erscheint unten eine kompakte Leiste (`Vergleich öffnen`). |
| **`Messwerte` / `Historie` öffnen** | Klappt Detailkennzahlen (TTK, Handling, One-shot-Bedingungen) bzw. Patch-Historie innerhalb von 3.2 auf. |
| **`Quellen & Vertrauen` tippen** | Öffnet Bottom-Sheet mit Erklärung der 3 Informationsarten, Vertrauensstufen (`A`–`C`, `NONE`), Abkürzungen (`TTK`, `ADS`, `Apex`) und Link zum globalen Patch-Verlauf. |
| **Manuell aktualisieren** | Prüft sparsam das signierte Datenmanifest, ohne gecachte Daten zu sperren. |

---

## 5. Leere, unvollständige und Offline-Zustände

| Zustand | Verhalten in der UI |
| :--- | :--- |
| **Offline mit lokalem Cache** | Zeigt letzten gültigen lokalen Stand normal an; Datenstand-Leiste markiert `Offline · Stand <Datum>`. |
| **Erststart ohne Datenpaket** | Taktische Leer-Karte: *„Noch kein Meta-Datenpaket lokal vorhanden“* + Button `Datenpaket laden`. Keine Demo-Loadouts. |
| **Modus ohne freigegebene Builds** | Hinweis in der Liste: *„Für <Modus> auf Patch <Version> liegen noch keine freigegebenen Builds vor.“* + Button zum Patch-Verlauf. |
| **Fehlende Messdaten (`NONE`)** | Offizielle Waffe, Aufsatzliste und Redaktionsempfehlung bleiben sichtbar (sofern belegt); alle Messfelder (`Meta Score`, `TTK`, `ADS`, `Velocity`, `One-shot`) zeigen `—` mit `Noch keine Daten`. |
| **Veralteter Patchstand** | Build erhält Label `Vorheriger Patch (<Alt-Version>)`; Messwerte werden auf `Vertrauen C` zurückgestuft oder bis zur Nachprüfung ausgeblendet, falls die Waffe im neuen Patch geändert wurde. |
| **Unvollständige One-shot-Daten** | Anzeige im Detailbereich: *„One-shot nicht belegt (Bedingungen/Messung offen)“*. |

---

## 6. Datenmodell-Felder (Schema, keine Fakten)

- **Offizielle Waffe (`WeaponEntity`):** `weaponId`, `displayName`, `category`, `gameOrigin`, `isLegacyPreset`, `officialSourceUrl`, `lastOfficialPatchVersion`, `retrievedAt`
- **Apex-Aufsatz (`ApexAttachmentSpec`):** `apexId`, `name`, `compatibleWeaponId`, `officialEffectSummary`, `blockedSlots`, `availabilityStatus`, `sourceUrl`, `patchVersion`, `retrievedAt`
- **Redaktionsempfehlung (`ArsenalBuild`):** `buildId`, `weaponId`, `mode`, `role`, `recommendationTier` (`RECOMMENDED` | `ALTERNATIVE`), `focusLabel`, `attachments[]` (`{ slot, attachmentName, isApex }`), `curatorLabel`, `buildPatchVersion`, `reviewedAt`, `approvalStatus` (`DRAFT` | `APPROVED` | `DEPRECATED`)
- **Eigene Messung (`WeaponMeasurementSet`):** `measurementId`, `buildId`, `mode`, `patchVersion`, `armorProfile`, `testProtocol`, `sampleSize`, `ttkByDistance[]` (`{ rangeLabel, ttkMs, hitZone }`), `adsMs`, `bulletVelocityMps`, `magazineSize`, `recoilNote`, `oneShotCondition?` (`{ hitZone, maxRangeMeters, armorProfile, mode, requiredAttachment, patchVersion, sourceUrl }`), `metaScore?`, `scoreVersion`, `subScores?`, `trustLevel` (`A` | `B` | `C` | `NONE`), `approvedBy`, `retrievedAt`
- **Änderungshistorie (`PatchChangeEntry`):** `changeId`, `weaponId?`, `modeScope`, `patchVersion`, `publishedDate`, `changeType`, `summary`, `sourceUrl`, `retrievedAt`, `approvalStatus`

---

## 7. Freigaberegeln

1. **Quellenpflicht für Fakten:** Offizielle Waffen-, Aufsatz-, Apex- und Balance-Einträge erscheinen nur mit gültiger Primärquellen-URL (`callofduty.com` / `support.activision.com`), `patchVersion` und `retrievedAt`.
2. **Kein ungeprüfter Auto-Publish:** Parser- oder KI-Extrakte aus Patchnotes starten als `DRAFT` und werden erst nach menschlicher Quellenprüfung `APPROVED`.
3. **Sperre für nicht-live Inhalte:** Einträge mit `(In-Season)`, `(Scheduled)`, Vorab-Blog-Ankündigungen oder offenen `Investigating`-Status werden nicht als aktive Live-Fakten freigegeben.
4. **Sichtbare Trennung von Empfehlung und Messung:** Ein Build darf redaktionell empfohlen werden, auch wenn noch keine eigenen Messungen vorliegen (`trustLevel = NONE`); in diesem Fall bleiben `Meta Score` und Messwerte zwingend `—`.
5. **One-shot-Gate:** Ohne vollständig belegte Bedingungen (Trefferzone, Reichweite, Rüstungsprofil, Modus, Aufsatz, Patchversion, Messquelle) keine One-shot-Aussage.
6. **Modus- & Rollenlimit:** Maximal 1 `RECOMMENDED` und 1 `ALTERNATIVE` pro Modus und Rolle; DMZ-, MP- und Warzone-Änderungen werden strikt getrennt geprüft.
7. **Datenherkunft:** Keine Übernahme fremder Builds, Scores oder Testwerte. Eine communitybasierte Waffenrangliste ist nur separat, mit Quellenlink, Abrufdatum, Stichprobe und klarem Community-Label zulässig. Keine Rangliste wird als offizielle oder eigene ZonePulse-Messung bezeichnet.

---

## 8. Offene Risiken

- **Recherchebefund zu Feeds/APIs (Stand 05.12.2026):** Bei der Prüfung der öffentlichen Seiten unter `callofduty.com` und `support.activision.com` waren zum 05.12.2026 kein dokumentierter öffentlicher REST-API-Endpunkt, kein nativer RSS-/Atom-Feed und keine öffentlich indexierte `sitemap.xml` auffindbar; das auf `callofduty.com/patchnotes` verlinkte Raven-Software-Trello-Board bietet lediglich einen plattformseitigen JSON-Export für Live-Issues/Playlists, jedoch kein natives RSS und keine vollständigen Balance-Changelogs. Änderungen an Webseiten-Layouts oder als Grafik eingebettete Playlists können die Update-Prüfung stören.
- **Messaufwand nach Hotfixes:** Häufige Balance-Patches können Messsätze schnell veralten lassen, sodass Builds vorübergehend auf `Vertrauen C` oder `Noch keine Daten` (`—`) zurückfallen.
- **Fehlende absolute Werte in Patchnotes:** Offizielle Patchnotes nennen häufig relative Deltas oder Teilwerte, nicht immer vollständige Basiswerte für alle Waffen und Modi.
- **Akzeptanz von `—`:** Nutzer müssen über das `Quellen & Vertrauen`-Sheet knapp verstehen, dass `—` absichtlich Ehrlichkeit vor geschätzten Zahlen priorisiert.

---

## 9. Quellenliste

### Offizielle Primärquellen (geprüft am 5. Dezember 2026)
- Call of Duty Patch Notes Hub: https://www.callofduty.com/patchnotes (DE: https://www.callofduty.com/de/patchnotes)
- Call of Duty: Warzone Season 1 Reloaded Patch Notes (02.12.2026): https://www.callofduty.com/patchnotes/2026/12/call-of-duty-mw4-warzone-season-1-reloaded-patch-notes
- Call of Duty: Warzone Season 1 Patch Notes (bis 19.11.2026): https://www.callofduty.com/patchnotes/2026/11/call-of-duty-mw4-warzone-season-1-patch-notes
- Call of Duty: Modern Warfare 4 Season 1 Patch Notes (bis 03.12.2026, für geteilte/DMZ-Bezüge): https://www.callofduty.com/patchnotes/2026/11/call-of-duty-modern-warfare-4-season-1-patch-notes
- Offizielles Blog & Warzone Guides: https://www.callofduty.com/blog und https://www.callofduty.com/guides/warzone
- Activision Support (Known Issues & Online Services): https://support.activision.com/warzone-2/articles/known-issues-in-warzone-2 und https://support.activision.com/onlineservices
- Offiziell auf `callofduty.com/patchnotes` verlinktes Live-Issue-Board: https://trello.com/b/1eSBEowr/raven-software-warzone

### Layout- und Funktionsreferenz (keine Daten-, Zahlen- oder Build-Quelle)
- Vom Nutzer gezeigte CODMunity-Axion-Ansicht (Referenz ausschließlich für Aufgaben wie Modusfilter, Datenstand, Rollen-Gruppierung, Aufsatzliste, Detailvergleich und Änderungshistorie; keinerlei Übernahme von Ranglisten, Builds oder Zahlen).
