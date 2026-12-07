# ZonePulse – Weapon Data and Image Rights

Stand: 5. Dezember 2026  
Entscheidung: ZonePulse baut eine eigene, quellenbewusste Spieldatenbank. Fremde Webseiten und extrahierte Game-Dateien werden nicht als ungeprüfter Daten- oder Bildfeed übernommen.

## Was die Recherche zu anderen Angeboten zeigt

- CODMunity beschreibt sich als unabhängige Fan-Seite. Die aktuellen Bedingungen sagen ausdrücklich, dass Call-of-Duty-Namen, Waffen und Bilder ihren Rechteinhabern gehören; daraus geht **nicht** hervor, ob für einzelne Assets zusätzlich eine Lizenz besteht. Die Seite liefert damit keinen Beleg, dass ZonePulse dieselben Dateien übernehmen darf. [CODMunity Terms](https://codmunity.gg/id/legal/codmunity/terms)
- Die CODMunity-Waffendatenbank zeigt Bilder über `assets.codmunity.gg`. Ein eigener CDN-Host erklärt die technische Auslieferung, aber nicht die ursprüngliche Quelle oder Lizenz. Bilder nicht per Scraping, Hotlink oder Download in ZonePulse spiegeln. [CODMunity Database](https://codmunity.gg/database)
- CODMunity sagt, Activision stelle für externe Dienste keine öffentliche API bereit. Die eigene Popularity-Seite definiert ihren „Pick Rate“ als Anteil der Waffen-Seitenaufrufe bei CODMunity, nicht als gemessene Nutzung im Match. Deshalb dürfen solche Web-Aufrufe nicht als echte In-Game-Auswahlrate interpretiert werden. [CODMunity Help Center](https://codmunity.gg/help/en/faq), [Weapon Popularity](https://codmunity.gg/weapon-popularity)
- Laut CODMunitys Datenschutztext kommen Ranked-Statistiken von öffentlichen Leaderboards; persönliche Stats werden über die Windows-App aus Combat Record und Match-Endbildschirm gelesen. Das kann als Vorbild für einen freiwilligen, nutzerinitiierten Screenshot-Import dienen, aber ZonePulse sollte zunächst lokal OCR machen und nichts im Hintergrund hochladen. [CODMunity Privacy Policy](https://codmunity.gg/legal/codmunity/privacy)
- Activisions Nutzungsbedingungen reservieren nicht ausdrücklich eingeräumte Rechte; ihr Brand-Portal beschreibt die COD-Markenassets als Activision-Eigentum und die dortige Standardlizenz als nicht-kommerziell. Das belegt keine pauschale Lizenz für Waffenrender oder ein kommerzielles Companion-App-Angebot. [Activision Terms of Use](https://www.activision.com/legal/terms-of-use), [COD Brand Assets Terms](https://brand.callofduty.com/terms-and-conditions)

**Schlussfolgerung:** Von außen lässt sich nicht zuverlässig feststellen, ob ein Mitbewerber eine individuelle Freigabe besitzt. Eine veröffentlichte App, ein eigenes CDN oder ein Disclaimer sind kein Lizenznachweis. Wenn ZonePulse Original-Weapon-Art oder Markenassets nutzen will, braucht es eine schriftliche Freigabe/Lizenz oder eine eigene Rechteprüfung durch geeignete Beratung. Bis dahin reichen neutrale Waffenklassen-Icons und selbst gestaltete, nicht aus dem Spiel extrahierte UI-Grafiken.

## Datenstrategie für ZonePulse

ZonePulse besitzt bereits eine lokale Room-Datenbank mit Content-Quellen, Karten, Apex-Aufsätzen und Meta-Messwerten. Als nächster fachlicher Ausbau kommen Weapons, Attachments und redaktionelle Builds hinzu.

Eigene Datenbank bedeutet eigener, strukturierter und versionierter Datenbestand – nicht, dass alle Werte automatisch aus dem Spiel kommen. Für den MVP:

1. **Kuratiertes Game-Katalogpaket** mit Waffe, Spielherkunft, Modus-/Map-Verfügbarkeit, Aufsatz-Slots und offiziell belegten Patchänderungen. Einträge zuerst als Entwurf, Quelle prüfen, dann freigeben.
2. **Builds und Empfehlungen** getrennt von Messdaten speichern: Rolle, Modus, Patch, geordnete Attachments, Begründung und Reviewer. Ohne freigegebene Builds keine erfundene Meta-Liste.
3. **Messdatensätze** separat versionieren: Patch/Build/Modus, Rüstungs- und Distanzszenario, Protokoll, Stichprobe, Messgerät/Quelle, Datum, Reviewer, Score-Version. Ohne belastbare Messung bleiben TTK, One-shot-Reichweite und ZonePulse Score `—`.
4. **Quellen- und Asset-Register** pro Feld/Bild: Original-URL, Rechteinhaber, Lizenz oder schriftliche Freigabe, zulässige Nutzung, erforderliche Attribution, Abruf/Prüfdatum und Reviewstatus. Kein Asset wird in den Release-Datenexport aufgenommen, solange diese Angaben fehlen.
5. **Offline-first ausliefern:** Versionierte JSON-/SQLite-Datenpakete mit Hash und Patch-ID; Android hält ein Room-Cache vor. Eine spätere Admin-Oberfläche und signierte Updates können neue Inhalte verteilen, ohne dass der Scanner oder die Karte ein Konto erzwingen.

Eine gehostete PostgreSQL-Instanz ist für die erste APK nicht zwingend. Für den Anfang ist der kontrollierte Quellbestand im Projekt plus ein versioniertes Offline-Datenpaket einfacher und überprüfbarer. Backend, Nutzerkonten und globale Statistiken erst ergänzen, wenn es einen belastbaren, erlaubten Datenfeed und einen echten Produktbedarf gibt.

## Meta-Zahlen ehrlich benennen

- `Community pick rate`: nur mit der tatsächlichen Methode benennen (z. B. Seitenaufrufe, freiwillige ZonePulse-Loadouts oder lizenzierte In-Game-Stichprobe).
- `ZonePulse Score`: eigener, reproduzierbarer Score; Formel und Teilwerte erklären, Patch-/Modusbindung zeigen und kleine Stichproben kennzeichnen.
- `Empfehlung`: redaktionelle Einschätzung, sichtbar getrennt von Messwerten.
- `Offizielle Patch-Info`: Primärquelle verlinken; keine automatische KI-Übernahme ohne Review.
- Keine nicht autorisierten Activision-Endpoints oder fremde API-Zugangsdaten verwenden.
