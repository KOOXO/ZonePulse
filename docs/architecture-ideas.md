# ZonePulse – Auswertung der Architekturvorschläge

## Übernehmen

| Idee | Entscheidung | Umsetzung in ZonePulse |
| --- | --- | --- |
| Offline-First und versionierte Seeds | Übernehmen | Room hält geprüfte Kataloge, Einstellungen und spätere Nutzer-Pins. Seed-Import läuft transaktional und idempotent. Quellen, Patchstand und Prüfdatum bleiben an den Datensätzen. |
| Offizielle Patch-Fakten getrennt von Community-Meta | Übernehmen | Unterschiedliche Datentypen für offizielle Fakten, kuratierte Community-Builds und selbst gemessene Meta-Score-Snapshots. Kein einzelnes `rank`-Feld als Wahrheit. |
| Apex als eigener Slot mit blockierten Slots | Übernehmen | Apex-Datensatz kennt Waffe, Effekt, Status, Quelle und blockierte Slots. Ein Validator sperrt Slots und verhindert unvereinbare Builds. |
| Plattformeinstellungen | Übernehmen, klein halten | Profil startet auf „nicht gewählt“. PS5/Xbox/PC und Eingabelayout liegen in Profileinstellungen. HUD-Parameter werden erst nach bewusster Wahl angewendet. Kein zusätzlicher Haupt-Tab. |
| Coroutine/Flow-Repositories | Übernehmen | Room-Flows bilden die lokale Quelle der Wahrheit; Compose zeigt Änderungen reaktiv. |
| Seed-Version und sichere Wiederaufnahme | Übernehmen | Versionierter Import innerhalb einer Room-Transaktion. Abbruch wird weitergereicht und setzt den Seed-Status korrekt zurück. Keine persistente Geräte-ID, solange kein geräteübergreifender Sync gebraucht wird. |
| Profilstatus, Sprachausgabe und Kurzsignale | Übernehmen, optional | Im Einstellungsbereich einzeln aktivierbar. TTS startet nur auf Nutzertipp oder bei bestätigten, relevanten Scanner-Ergebnissen. |

## Ändern

| Vorschlag | Änderung | Grund |
| --- | --- | --- |
| Profil als zusätzlicher Bottom-Tab | Eigenständige Operator-Profilseite über den bestehenden Profileinstieg oben rechts; keine zusätzliche Bottom-Navigation. | Profil und Sammlung erhalten ausreichend Platz, ohne Scanner/Karte/Arsenal/Intel als Gastzugänge zu verändern oder die Kernnavigation zu überladen. |
| 15 Room-Entities ab Phase 1 | Mit einem kleinen Schema starten: Karte, Intel/POI, Waffe, Aufsatz, Build/Score-Version, Einstellungen und Seed-Metadaten. Zusätzliche Tabellen erst ergänzen, wenn ein konkreter Nutzerfluss sie braucht. | Weniger Wartungs- und Migrationslast, ohne Quellen oder Score-Provenienz zu verlieren. |
| TTS direkt über Standard-Systemstimme | System-TTS bleibt die Sprachquelle; ein eigener, milder Funkklang wird nach der Synthese hinzugefügt. | Eine unveränderte TTS-Stimme klingt nicht wie Funk. Ein starker Filter wäre schwer verständlich. |
| Nickname in lokalen Einstellungen | Durch das bestätigte ZonePulse-Operator-Konto ersetzen. | Operator-Name ist serverseitig eindeutig/reserviert; E-Mail bleibt privat. Konto bleibt optional und Scanner, Karte, Meta und Intel müssen als Gast funktionieren. Anbieterentscheidung und Reihenfolge stehen in [operator-account-system.md](operator-account-system.md). |
| Demo-Seed | Nur eine klar markierte Design-/Entwicklungsoption. Release-Seeds enthalten keine erfundenen Bunkercodes, POIs, Attachments, Scores oder Waffenwerte. | Selbst korrekt markierte Demo-Daten werden leicht mit echten Live-Inhalten verwechselt. |

## Walkie-Talkie-TTS

Die Stimme soll deutlich verständlich bleiben und durch kurze selbst erzeugte Funk-Squelch-/Bestätigungstöne, Mono-Wiedergabe und eine zurückhaltende Sprachbandbegrenzung nach Funk klingen. Die Speech Engine liefert PCM-Audio über `TextToSpeech`-Synthese-Callbacks; ZonePulse kann es lokal nachbearbeiten und über `AudioTrack` abspielen. Die Bearbeitung bleibt moderat: grob 300–3.800 Hz Sprachband, leichte Kompression/Sättigung und kurze Ein-/Ausgangstöne. Kein Rauschen unter der Sprache. TTS hat einen Sofort-Stopp, Lautstärkeregelung und einen normalen Sprachmodus als Alternative. Benachrichtigungen dürfen Spielton nicht dauerhaft überdecken.

Vorlesen geschieht nur für bestätigte Intel-Karten oder auf ausdrücklichen Tipp. Keine automatische Ansage jedes OCR-Frames. Längere Taktiktexte werden zu einer Ein-Satz-Zusammenfassung und optionalem „Mehr vorlesen“.

## Sprache und Plattformprofil

- TTS nutzt standardmäßig das aktive Android-App-/Gerätelocale und kann jede Sprache sprechen, die die installierte System-TTS-Engine meldet. Bei abweichenden regionalen Stimmen darf auf eine Variante derselben Sprache ausgewichen werden. Wenn es keine passende Stimme gibt, wird das angezeigt; die App wechselt nicht still zu einer anderen Sprache.
- Die Oberfläche verwendet Android-Ressourcen und folgt der Systemsprache. Englisch ist der Rückfalltext in `values/`, Deutsch liegt in `values-de/`; Türkisch wurde auf Nutzerwunsch entfernt. Weitere Sprachen können ergänzt werden, sobald sie vollständig und mit dem COD-Glossar geprüft sind.
- Plattformprofil startet auf „nicht gewählt“. HUD-Erkennungsparameter werden erst nach bewusster Wahl von PS5, Xbox oder PC angewendet.

## Nicht übernehmen

- Das beigefügte PowerShell-Master-Skript wird nicht ausgeführt. Es ist ein fremder Setup-Entwurf, der Projektordner verschiebt, viele Dateien anlegt und Beispielinhalte seeded.
- Beispielcodes wie `0000-1111`, Demo-Tier-Scores und erfundene Build-Aufzählungen kommen nicht in echte App-Daten.
- Keine unauthentifizierte `/sync-now`-API und kein automatisches Veröffentlichen von Gemini-Parser-Ausgaben.
- Kein enges Polling von Patchnotes pro Installation und kein 30-Minuten-Scraping. Stattdessen überwacht ein zentraler, sparsam taktender Quellenprüfer den offiziellen Warzone-Patchnotes-Index und bekannte Warzone-Guides (Startwert: etwa alle 6 Stunden, bei unverändertem Inhalt per ETag/Hash ohne erneute Verarbeitung). Bei der Recherche am 5. Dezember 2026 wurde kein offizieller RSS-/Atom-Feed für Call-of-Duty-Patchnotes oder Guides gefunden. Der offizielle Index verlinkt Raven Software Trello unter „Live Issues“; dieses Board ist ergänzender Issue-Tracker, kein vollständiges Patchnotes-/Balance-Changelog. Vor einer automatisierten Anbindung wird ein dokumentierter Abrufweg geprüft, API-Schlüssel bleiben serverseitig. Der reine offizielle Patchfeed erscheint erst nach Quellen-/Schema-Validierung mit Original-Link. KI-extrahierte Datenänderungen an Karte/POIs, Codes, Waffen, Apex, Balance und Meta bleiben bis zur Review ein Entwurf; nichts wird aus einer bloßen KI-Zusammenfassung übernommen.
- Die Android-App prüft neue signierte Manifest-Versionen beim Start und über WorkManager im Hintergrund. OS-bedingte Verzögerungen werden mit „Zuletzt geprüft“, Offline-Cache und manuellem Aktualisieren abgefangen. Keine Spieler- oder Matchdaten gehen an den Update-Dienst.
- Kein Activision-Login, keine Spieler-/Matchdaten und keine persistente Geräte-UUID. Das optionale ZonePulse-Konto ist eine separate, bestätigte Produktfunktion; Supabase-Free ist für Staging freigegeben. Produktionsbetrieb, Region und laufende Kosten benötigen weiterhin eine separate dokumentierte Freigabe.
- Keine vierte Hauptnavigation für seltene Profileinstellungen.

## Meta Score

Der eigene Meta Score bleibt getrennt von Popularität und Quellenvertrauen. Er gilt für Modus, Rolle, Distanz- und Rüstungsprofil. V1-Gewichte und fehlende Eingaben stehen in [meta-score-design.md](meta-score-design.md). Ein Apex-Aufbau wird separat gegen denselben Zweck verglichen; blockierte Slots und gemessene Vorteile/Nachteile gehen in die Eingabemesswerte ein. Ohne vollständige Messdaten zeigt die App keinen numerischen Score.

## Aktuelle bestätigte Karteinträge

Für den am 4. Dezember 2026 geprüften Season-1-Stand: Battle Royale—Hajin und Verdansk; Resurgence—Zodiac und Rebirth Island; DMZ—Hajin sowie X01 als Anlage unter Hajin. Die DMZ-Variante von Hajin hat andere Einsätze und Loot als Battle Royale. Offizielle Quellen: [Season-1-Übersicht](https://www.callofduty.com/en/blog/2026/11/call-of-duty-modern-warfare-4-warzone-season-1), [Warzone-Season-1-Reloaded-Patchnotes](https://www.callofduty.com/patchnotes/2026/12/call-of-duty-mw4-warzone-season-1-reloaded-patch-notes), [Hajin-DMZ-Karte](https://www.callofduty.com/guides/modernwarfare4/dmz-maps/hajin).
