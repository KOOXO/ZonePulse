# ZonePulse – Recherche zur Datenbasis einer interaktiven Warzone-Karte

Stand: 5. Dezember 2026  
Scope: Bewertung belastbarer Quellen, Lizenzen und Strategien für die echte interaktive Karte in ZonePulse (ohne Download oder Übernahme externer Assets in die App).

## Ausgangslage im Projekt

Der aktuelle Karten-Tab ([`MapScreen.kt`](../app/src/main/java/com/zonepulse/app/ui/map/MapScreen.kt)) und der lokale Seed ([`OfficialCatalogSeeder.kt`](../app/src/main/java/com/zonepulse/app/data/OfficialCatalogSeeder.kt)) bilden bereits die bestätigte Season-1-/Season-1-Reloaded-Rotation als Modus- und Quellen-Briefing ab, enthalten aber noch **keine georeferenzierten Kartenflächen und keine verifizierten POI-Koordinaten**:

| Modus | Aktuelle Karten in ZonePulse | Primäre Referenz im Repo |
| --- | --- | --- |
| Battle Royale | `Hajin`, `Verdansk` | [Season-1-Übersicht](https://www.callofduty.com/en/blog/2026/11/call-of-duty-modern-warfare-4-warzone-season-1) |
| Resurgence | `Zodiac`, `Rebirth Island` | [Season-1-Übersicht](https://www.callofduty.com/en/blog/2026/11/call-of-duty-modern-warfare-4-warzone-season-1) |
| DMZ | `Hajin`, `X01` (Anlage unter Hajin) | [DMZ Hajin Guide](https://www.callofduty.com/guides/modernwarfare4/dmz-maps/hajin), [Season 1 Reloaded Patch Notes](https://www.callofduty.com/patchnotes/2026/12/call-of-duty-mw4-warzone-season-1-reloaded-patch-notes) |

---

## Geprüfte Quellen & Lizenzlage

> **Methodischer Hinweis (Stand 2026-12-05):** Die GitHub-Repositories wurden direkt über ihre Repository-Seiten bzw. `LICENSE`-/`README`-Dateien geprüft. Bei `callofduty.com` und `activision.com` lief der direkte HTTP-Abruf am 5. Dezember 2026 in einen Verbindungs-Timeout; diese Seiten sind anhand des aktuellen Web-Suchindex, bestehender Repo-Quellen und öffentlich indizierter Rechtstexte bewertet.

### 1. Offizielle Call-of-Duty-Guides, Patchnotes & Rechtstexte

| Quelle | Direktlink | Abdeckung & Faktenlage | Lizenz- & Nutzungsstatus |
| --- | --- | --- | --- |
| Warzone Guides Hub | https://www.callofduty.com/guides/warzone | Verlinkt auf die offiziellen Tac Maps / Tac-Atlases für **Hajin**, **Zodiac**, **Verdansk** und **Rebirth Island**. | Die [Activision Terms of Use](https://www.activision.com/legal/terms-of-use) beschränken Kopien, Änderungen und abgeleitete Werke des „Product“. In den geprüften Texten wurde keine ausdrückliche Lizenz gefunden, Kartenbilder oder Tiles in einer Drittanbieter-App weiterzuverbreiten. Der konkrete Umfang für Website-Karten muss vor einer Übernahme schriftlich mit Activision geklärt werden. |
| Hajin (Warzone Tac Map) | https://www.callofduty.com/guides/warzone/hajin | Belegt **Hajin** als großflächige BR-Karte auf der koreanischen Halbinsel mit **13 Major POIs**. | Offizielle Fakten und Link sind referenzierbar. Für Kartenbilder/Tiles wurde keine Wiederverwendungslizenz gefunden; vor Einbettung ist eine Freigabe einzuholen. |
| Verdansk (Tac-Atlas) | https://www.callofduty.com/guides/tac-atlas-verdansk | Interaktiver Tac-Atlas mit **296 POIs** (davon 21 Major POIs), Buy Stations, Ammo Caches und Fahrzeug-Spawns. | Für Fakten/POI-Namen kann die Quelle zitiert werden. Für Grafik-Assets und interne JSON-/Tile-Endpunkte wurde keine freie Lizenz gefunden; nicht übernehmen, bevor Rechte und Nutzungsbedingungen geklärt sind. |
| Zodiac (Resurgence Tac Map) | https://www.callofduty.com/guides/warzone/zodiac | Belegt **Zodiac** als kompakte Resurgence-Karte mit 10 POIs, unterirdischen Routen und aktiven Zügen. | Fakten belegt; für Tiles/Bilder wurde keine freie Wiederverwendungslizenz gefunden. |
| Rebirth Island (Tac-Atlas) | https://www.callofduty.com/guides/warzone/rebirth-island | Offizieller Warzone-Tac-Atlas mit allen Major POIs (u. a. *Prison, Headquarters, Security Area, Bioweapon Labs, Factory*). | Fakten belegt; keine freie Tile-/Bildlizenz. |
| MW4 Guides Hub & Hajin DMZ | https://www.callofduty.com/guides/modernwarfare4 und https://www.callofduty.com/guides/modernwarfare4/dmz-maps/hajin | Belegt **Hajin** für DMZ inkl. POI-Threat-Stufen (*Low* bis *Extreme*) und Extraction-Mechanik. | Fakten belegt; keine freie Tile-/Bildlizenz. |
| Patchnotes & Blog (Season 1 / Reloaded) | https://www.callofduty.com/patchnotes, https://www.callofduty.com/patchnotes/2026/11/call-of-duty-mw4-warzone-season-1-patch-notes, https://www.callofduty.com/patchnotes/2026/12/call-of-duty-mw4-warzone-season-1-reloaded-patch-notes | Belegt **X01** als Black-Site-Anlage unter Hajin (Infiltration über Hajin), PvE/PvP-Lobbyregeln (Hajin mit neutralem PvE möglich, X01 immer PvP), Modus-Rotationen und Loot-/Buy-Station-Änderungen. | Offizielle Primärquelle für Versions-/Patchstand; kein RSS-/Atom-Feed gefunden (Stand 2026-12-05). |
| Activision Recht & Brand Assets | https://www.activision.com/legal/terms-of-use und https://brand.callofduty.com | Untersagt Reverse Engineering, Derivate, Scraping von Nutzerdaten und kommerzielle Verwertung ohne Erlaubnis. `brand.callofduty.com` gewährt nur eine widerrufliche, nicht-kommerzielle Lizenz für unveränderte Marken-Assets nach Brand Guidelines. | **Keine** pauschale Fan-App- oder Open-Source-Lizenz für Karten-Tiles oder In-Game-UI-Assets. |

### 2. Offizielles OpenUSD-Forschungsdataset (`Activision/caldera`)

* **Direktlinks:** https://github.com/Activision/caldera | Lizenz: https://github.com/Activision/caldera/blob/main/LICENSE.md
* **Bestätigte Fakten:**
  * Enthält OpenUSD-Umgebungsgeometrie und anonymisierte Spielerbewegungs-/Endpunkt-Daten für die historische Warzone-Karte **Caldera**.
  * Enthält laut `README.md` ausdrücklich **keine Texturen, keine Materialien und keine Einzelpunkt-Gameplay-Entities** (wie Spawns).
  * Steht unter der **Activision Non-Commercial Use License Agreement** (Pflicht zur Mitgabe von `LICENSE` + `NOTICE`, Änderungskennzeichnung, keine Markenrechte, keine kommerzielle Produktintegration ohne separate kommerzielle Lizenz).
* **Eignung für ZonePulse:** **Nicht geeignet** als direkte Kartenbasis — weder inhaltlich (nur alte Caldera-3D-Geometrie) noch lizenzrechtlich für eine potenziell kommerziell oder breit über Google Play vertriebene App ohne Zusatzlizenz.

### 3. Open-Source- & Community-Projekte

| Projekt / Quelle | Direktlink | Lizenzstatus (Code vs. Assets) | Patchstand & Modusabdeckung | Bewertung für ZonePulse |
| --- | --- | --- | --- | --- |
| `caret-collective/Game-Maps` | https://github.com/caret-collective/Game-Maps (Lizenz: [LICENSE](https://github.com/caret-collective/Game-Maps/blob/master/LICENSE)) | **Code unter MPL-2.0.** Offene Lizenzfrage bei enthaltenen Karten-Tiles/Grafiken (Spielkarten-Material von Verdansk ohne eigenständige Activision-Unterlizenz). | **Unmaintained**; nur **Verdansk (MW 2019 / BR)**. Keine Daten zu Hajin, Zodiac, Rebirth Island, MW4 oder DMZ/X01. | Nicht für Produktiv-Assets nutzen; höchstens als Referenz für Leaflet-/Tile-Koordinatenstruktur. |
| `SjorsWijsman/dmz-key-locations` | https://github.com/SjorsWijsman/dmz-key-locations (Lizenz: [LICENSE](https://github.com/SjorsWijsman/dmz-key-locations/blob/main/LICENSE)) | **Code unter MIT License.** Auch hier sind etwaige Spielkarten-Grafiken rechtlich von MIT-Code zu trennen. | **Veraltet (MWII DMZ / Al Mazrah)**; keine Abdeckung von Hajin oder X01. | Nur als Schema-Inspiration für Schlüssel-/POI-Metadaten geeignet, keine Daten-/Asset-Übernahme. |
| `SiloCityLabs/codrcg.com` | https://github.com/SiloCityLabs/codrcg.com | Keine explizite Open-Source-Lizenzdatei im geprüften README; ausdrücklich als inoffizielles Fan-Projekt mit Marken-Disclaimer markiert. | Textbasierte Landing-Spot-Namen (Verdansk, Urzikstan, Rebirth Island, Area 99); **keine Karten-Tiles oder Koordinaten**, kein Hajin/Zodiac/X01. | Nicht als interaktive Kartenbasis nutzbar. |
| `3ncy/DMZmap` | https://github.com/3ncy/DMZmap | **Keine Lizenzdatei** im Root-Verzeichnis gefunden (damit Standard-Urheberrecht „alle Rechte vorbehalten“). | Nur MW2 DMZ (**Al Mazrah**). | Rechtlich und inhaltlich nicht übernehmbar. |
| Call of Duty Wiki (Fandom) | https://callofduty.fandom.com | Artikeltexte der Community unter **CC-BY-SA** (*„unless otherwise noted“*). **Offene Lizenzfrage bei Bildern:** Eingebettete Kartenbilder/Screenshots sind regelmäßig Activision-IP („Fair Use“ auf US-Plattformen, **keine** CC-BY-SA-Freigabe für Apps). | Hohe Aktualität bei Lore/Übersichten (Hajin, Zodiac, Verdansk, Rebirth Island), aber sekundäre Community-Pflege ohne Gewähr. | Maximal zum manuellen Gegenlesen von Textfakten; offizielle Guides/Patchnotes müssen Primärquelle bleiben. Keine Wiki-Bilder übernehmen. |
| Proprietäre Map-Plattformen (`WZHUB`, `CODMunity`, `Warzone Tac Map`) | https://wzhub.gg/map/warzone · https://codmunity.gg/dmz · https://warzonetacmap.online | **Geschlossen / proprietär.** `WZHUB` (`©WZHUB 2026`, XADS Global LP) verbietet Kopieren/Speichern ohne Erlaubnis; `CODMunity` erlaubt nur persönliche App-Nutzung; `warzonetacmap.online` hat keine offene Lizenz/API. | `CODMunity` deckt z. B. Hajin DMZ ab; `warzonetacmap.online` primär ältere Karten. | **Nicht als Daten- oder Tile-Quelle nutzbar** (weder per Scraping noch per Asset-Kopie). |

---

## Klare Abgrenzung: Bestätigte Fakten vs. Offene Lizenzfragen

* **Bestätigte Fakten:**
  * In den für diese Recherche geprüften offiziellen Seiten wurde **keine dokumentierte öffentliche Karten-, Tile- oder Statistik-API für beliebige Dritt-Apps gefunden** ([Activision Support](https://support.activision.com/articles/managing-your-activision-profile), [Terms of Use](https://www.activision.com/legal/terms-of-use)). Das sagt nicht aus, ob Activision einzelnen Partnern einen Zugang anbietet.
  * Auf `callofduty.com` existieren offizielle, kostenlose Web-Guides für alle aktuell in ZonePulse geführten Oberwelten (`Hajin` BR/DMZ, `Verdansk` BR, `Zodiac` Resurgence, `Rebirth Island` Resurgence); die unterirdische DMZ-Anlage `X01` ist über Blog-/Patchnotes belegt, hatte zum Stand 2026-12-05 jedoch **keine** eigene `callofduty.com/guides/...`-Karte im Index.
  * In den durchsuchten offiziellen und öffentlichen Community-Quellen wurde **kein** aktuell gepflegter Open-Source-Datensatz mit freier MIT-/Apache-/CC0-Lizenz gefunden, der vollständige Karten-Tiles und POI-Koordinaten für die hier gelistete Rotation bereitstellt. Das Ergebnis ist auf die geprüften Quellen und den Recherchestand begrenzt.
  * Proprietäre Plattformen (`wzhub.gg`, `codmunity.gg`, `warzonetacmap.online`) und private Spiel-APIs sind ohne ausdrückliche Erlaubnis bzw. dokumentierte Schnittstelle keine geeignete Produktdatenquelle; es wird weder Scraping noch eine Umgehung von Zugriffsbeschränkungen empfohlen.

* **Offene Lizenz- & Rechtsfragen:**
  * **Trennlinie Code vs. Grafik in OSS-Repos:** Bei Fan-Repos mit `MIT`- oder `MPL-2.0`-Lizenz bleibt offen, ob eingecheckte Kartenbilder oder abgeleitete Rastergrafiken überhaupt durch die Repo-Lizenz gedeckt sind (hohes Restrisiko von DMCA-/IP-Ansprüchen bei Übernahme in eine Play-Store-App).
  * **Nominative Nutzung von POI- und Kartennamen:** Die bloße textliche Nennung real existierender Spiel-Ortsnamen (`Verdansk`, `Hajin`, `Zodiac`, `Rebirth Island`, `X01`) zur Beschreibung und Orientierung im Companion ist grundsätzlich etwas anderes als das Kopieren von Artworks — genaue Formulierungen, Marken-Disclaimer und Store-Auftritt sollten dennoch vor Release juristisch gegengeprüft werden.
  * **Offizielle Lizenzanfrage an Activision:** Ungeklärt ist, ob Activision einer werbefreien Companion-App eine schriftliche Erlaubnis zur Nutzung der Tac-Map-Grafiken oder Brand-Assets erteilen würde.

---

## Drei realistische Datenstrategien im Vergleich

### Strategie A: „Clean-Room Tactical Vector Map“ + selbst kuratierte, patch-versionierte POI-Daten *(Empfohlen für v1)*

* **Datenquelle:**
  * **Fakten & Struktur** aus den offiziellen Guides und Patchnotes (`callofduty.com/guides/*`, `callofduty.com/patchnotes/*`).
  * **Kartengeometrie:** Eigene, abstrahierte taktische Vektordaten (Sektor-Polygone, Küsten-/Grenzlinien, Hauptverkehrsachsen, Höhen-/Tunnelzonen) ohne Übernahme offizieller Raster-Tiles oder Spieldateien.
  * **POI-Koordinaten:** Manuell im eigenen normalisierten Koordinatensystem `(x: 0..1, y: 0..1, layerId)` gegen offizielle In-Game-/Guide-Referenzen verifiziert und mit `sourceUrl`, `patchVersion` und `checkedAt` versehen.
* **Lizenz-/Attributionsstatus:** Potenziell geringeres Asset-Risiko, wenn Geometrie eigenständig entworfen und nicht aus Tac-Map-Bildern abgepaust oder abgeleitet wird. Fakten/POI-Namen werden mit Quelle und Prüftag dokumentiert; Rechte an Namen, Koordinaten und Markenauftritt sind vor Veröffentlichung separat zu prüfen.
* **Patch-Aktualität:** Hoch kontrollierbar; Änderungen aus neuen Patchnotes lassen sich über das geplante signierte Katalog-/Karten-Manifest gezielt je Karte/Layer einpflegen.
* **Modusabdeckung:** Vollständig für **Battle Royale** (`Hajin`, `Verdansk`), **Resurgence** (`Zodiac`, `Rebirth Island`) und **DMZ** (`Hajin` inkl. Threat-Zonen & Exfils sowie `X01` als eigenständige Untergrund-Ebene/`floorId`).
* **Offline-Tauglichkeit:** Sehr hoch — kompakte JSON-/Room-Vektordaten (< 1 MB für alle Karten), sofort zoom-/schwenkbar im Compose `Canvas` ohne riesige Tile-Downloads.
* **Risiken:** Höherer manueller Pflegeaufwand beim ersten Ausmessen je Karte; optisch abstrakter als satellitenartige In-Game-Karten; Abweichungen zu dynamischen Spawns müssen im UI klar getrennt werden.

### Strategie B: Offizielle Partner-/Asset-Lizenz bei Activision für Original-Tac-Maps

* **Datenquelle:** Offizielle Tac-Map-Rastertiles oder lizenziertes Bildmaterial direkt auf Basis einer schriftlichen Vereinbarung mit Activision (inkl. Prüfung über `brand.callofduty.com` / Business-Licensing).
* **Lizenz-/Attributionsstatus:** Erst **nach** ausdrücklicher schriftlicher Freigabe nutzbar; Standard-Terms erlauben dies nicht.
* **Patch-Aktualität:** Abhängig von Lieferzeitpunkten des Lizenzgebers bzw. Freigabeprozessen pro Season.
* **Modusabdeckung:** Theoretisch 100 % abgedeckt, sofern auch `X01`/DMZ-Varianten mitgeliefert werden.
* **Offline-Tauglichkeit:** Gut über nachladbare, versionierte Offline-Tile-Pakete (`MBTiles`/ZIP-Bundles mit Speicherlimit), allerdings deutlich größerer Download- und Speicherbedarf als Vektordaten.
* **Risiken:** Sehr ungewiss und zeitlich unplanbar; blockiert den Produktstart vollständig, wenn man darauf wartet. **Nicht** als Voraussetzung für den ersten echten Karten-Release einplanen.

### Strategie C: Hybrid — Eigene Vektor-/POI-Basis (Strategie A) + offizielle Deep-Links + optionaler lokaler Nutzer-Screenshot-Import

* **Datenquelle:** Kombiniert Strategie A (geprüfte Sektor-/POI-Daten offline) mit offiziellen Guide-Deep-Links und optional einem lokalen Nutzer-Screenshot-Overlay via Android Photo Picker (ohne Server-Upload oder Weiterverteilung durch ZonePulse).
* **Lizenz-/Attributionsstatus:** Herkunft und Rechte der Vektor-/POI-Basis sind weiterhin zu prüfen. Lokale Verarbeitung vermeidet die Verteilung fremder Assets durch ZonePulse, ist aber keine pauschale rechtliche Freigabe für beliebige Screenshots.
* **Patch-Aktualität:** Sofortige Absicherung bei ganz neuen Karten/LTMs über den offiziellen Guide-Link im Browser, bis eigene Vektor-/POI-Koordinaten geprüft nachgezogen sind.
* **Modusabdeckung:** Alle drei Modi (BR, Resurgence, DMZ inkl. `X01` als separate Ebene).
* **Offline-Tauglichkeit:** Vektor-Karte und POI-Pins 100 % offline; lokaler Nutzer-Screenshot ebenfalls offline; nur der externe Web-Guide braucht Netz.
* **Risiken:** Kalibrierung beliebiger Screenshot-Zuschnitte ist UX- und fehleranfällig (falsche Pin-Positionen bei beschnittenen Bildern). Daher für v1 zunächst nur Vektor-Basis + offizieller Web-Link bauen, Screenshot-Overlay erst als spätere Option prüfen.

---

## Klare Nicht-Empfehlungen (Red Lines)

1. **Keine privaten / reverse-engineerten APIs:** Keine Aufrufe inoffizieller Endpunkte (wie historischer `my.callofduty.com`-Routen).
2. **Kein Scraping:** Weder automatisiertes Auslesen von `callofduty.com` (auch technisch durch CDN-/Timeout-Schutz blockiert) noch von Drittseiten (`wzhub.gg`, `codmunity.gg`, `warzonetacmap.online`).
3. **Keine ungeprüfte Asset-Übernahme aus GitHub/Wikis:** Kein Kopieren von Karten-JPGs/-PNGs/-Tiles aus `Game-Maps`, `DMZmap` oder `callofduty.fandom.com` in das Android-Projekt.
4. **Keine Scheindaten:** Keine Beispiel-POIs, geratenen Bunker-Codes oder ungeprüften Spawn-Garantien in Release-Seeds.

---

## Empfehlung & Daten-Beschaffungsliste vor Bau der echten Karte

### Empfehlung

Für ZonePulse ist **Strategie A (eigenständig entworfene schematische Vektorkarte + selbst kuratierte, patch-versionierte POI-Daten)** — mit Ausbaupfad zu **Strategie C** (Deep-Links + optional späterer lokaler Overlay-Import) — die risikoärmste derzeit planbare Option. Das ist keine Rechtsfreigabe: Geometrie darf nicht aus Tac-Map-Bildern abgepaust oder aus geschützten Assets abgeleitet werden; Namen, Fakten, Markenauftritt und Datenherkunft sind vor Veröffentlichung separat zu prüfen.

### Konkrete Daten, die vor der echten interaktiven Karte noch beschafft und geprüft werden müssen

1. **Einheitliches Karten- & Layer-Schema definieren (ohne Demo-Werte):**
   * Je Karte: `mapId`, `modeId`, `coordSpace` (`0.0..1.0`), `boundsAspectRatio`, `layers`/`floors` (z. B. Oberfläche vs. Tunnel/`X01`), `patchVersion`, `sourceUrl`, `checkedAt`.
   * Je POI/Marker: `poiId`, `name`, `category` (Major POI, Exfil, möglicher Buy-Station-Spawn, möglicher Munitionsvorrat, Bunker/Zugang, Zugstrecke, Threat-Zone), `x`, `y`, `layerId`, `certainty` (`FIXED_STRUCTURE` vs. `POSSIBLE_SPAWN`), `sourceUrl`, `checkedAt`.
2. **Verifizierte POI-Rohdaten für alle 6 aktuellen Karteinträge erheben:**
   * `Hajin` (BR): Alle 13 Major POIs + Küsten-/Fluss-/Sektor-Umriss.
   * `Verdansk` (BR): Die 21 Major POIs (Auswahl für Übersicht) + Basis-Sektoren; Unterscheidung zwischen festen Gebäuden und möglichen Spawns.
   * `Zodiac` (Resurgence): Alle 10 Major POIs (*Admin, Trackline, Furnace, Solar, Old Mines, Dispatch, Depot, Sentinel, Cooling, R&D*) + Bahnlinie und bekannte Tunnelsegmente.
   * `Rebirth Island` (Resurgence): Alle bestätigten Major POIs + Inselumriss.
   * `Hajin` (DMZ): DMZ-spezifische Extraktionszonen, belegte Threat-Zonen-Zuordnungen und Zugangspunkte zu `X01` (getrennt von BR-Daten, inkl. Hinweis auf PvP/PvE-Option).
   * `X01` (DMZ): Belegte Hauptbereiche der Anlage (*Cargo Bays, Vehicle Depots, Underground Labs, Deep Vault*) als eigene Untergrund-Kartenansicht mit Hinweis auf stets aktives PvP.
3. **Eigenständige Vektor-Grundgeometrie erstellen und Rechte prüfen:**
   * Schematische GeoJSON-/Path-Formen selbst entwerfen. Keine proprietären Kartenbilder als Vorlage verwenden, nicht abpausen und keine Spiel-Texturen übernehmen; Fakten- und POI-Namen getrennt mit Quelle und Prüftag dokumentieren.
4. **Update- & Ablaufregel im Manifest verankern:**
   * Jede Kartenversion an den konkreten Season-/Patchstand binden; bei neuem Patch ohne verifizierte Nachprüfung den Kartenstand sichtbar als ungeprüft/älter markieren statt stillschweigend alte Spawns weiter anzuzeigen.
5. **Rechtlicher & Store-Check vor Veröffentlichung:**
   * Nominative Verwendung der Spiel-/Ortsnamen, vollständige Quellenverweise im UI und Verzicht auf geschützte Call-of-Duty-Logos/-Schriften (`brand.callofduty.com`) im App-Icon und Store-Listing final prüfen.
