# ZonePulse – Konzept und MVP-Entscheidung

Stand: 4. Dezember 2026  
Ziel: Ein einfacher, werbefreier Android-Begleiter für Warzone, der im Match schnell taktische Antworten liefert.

## Produktidee

ZonePulse hat drei gleichwertige Hauptbereiche: **Scanner**, **Karte** und **Meta**. Der Scanner ist der Einstieg und die zentrale Funktion. Der Nutzer öffnet die Kameraansicht und hält das Telefon auf den Spielbildschirm. Solange diese Ansicht offen ist, analysiert die App automatisch in kurzen Abständen die Minimap. Ein erkannter Ort, POI oder Code erscheint als kompakte Ergebniskarte. Die App erfindet keine Codes: Bei schwacher Erkennung zeigt sie eine Rückfrage oder lässt das Ergebnis leer.

Die Erkennung läuft auf dem Telefon. Die Kamera wird beendet, wenn der Nutzer den Scanner verlässt. „Im Hintergrund“ bedeutet hier: keine manuelle Scan-Aktion während der geöffneten Kameraansicht; es bedeutet nicht, dass die App bei ausgeschalteter oder verlassener Kamera weiterfilmt.

## Navigation und Oberfläche

- **Scanner**: Kamera-Vorschau, schmaler Status für Karte/Modus und Erkennungsqualität, darunter ein einziges Resultat mit Name, knapper Taktik und gegebenenfalls Code. Manuelle Auswahl für Karte und Modus ist immer erreichbar. In DMZ kann eine spätere Erkennung den sichtbaren HUD-„Threat“-Wert eines Gebiets auslesen. Sie akzeptiert Kandidaten nur bei explizit gewähltem/erkanntem DMZ-Modus, bestätigt erst nach zwei konsistenten OCR-Proben und setzt bei widersprüchlichen, fehlerhaften oder veralteten Treffern auf „Unbekannt“ zurück. Daraus werden keine Karte, POIs oder Codes abgeleitet. Die Anzeige muss klar sagen, dass der Threat-Wert die erwartete KI-Gegnerreaktion beschreibt und menschliche Operator nicht erfasst; er ist keine allgemeine Sicherheitsbewertung.
- **Karte**: Karte nach Spielmodus, Suchfeld, POI-Kategorien und eigene Pins. Ein Antippen öffnet nur eine kurze Detailkarte. Offline-Pakete halten Karte und wichtige POIs ohne Netz verfügbar.
- **Meta**: Aktuelle Loadouts stehen direkt sichtbar an erster Stelle, gefiltert nach Modus und Rolle. Jede Karte zeigt Waffe, Aufsätze, Empfehlung, ZonePulse Meta Score (nur bei gültigen Messdaten), Datenvertrauen und Patchstand. Apex-Aufsätze werden als eigene Variante markiert. Details und ein einfacher Zwei-Loadout-Vergleich bleiben optional.
- **Statistik**: optional über ein Profil-Symbol erreichbar, nicht als vierter Haupt-Tab. In einer späteren Stufe kann der Nutzer einen Ergebnis- oder Combat-Record-Screenshot importieren, erkannte Werte prüfen und daraus eine teilbare ZonePulse-Karte erzeugen. Für DMZ-Einsätze kommen belegte After-Action-Report-Werte wie KI-Kills, abgeschlossene Missionen und geöffnete Loot-Container infrage. Werte bleiben bis zur Nutzerbestätigung Entwürfe. Ohne zuverlässige Quelle oder ausreichende OCR-Qualität wird diese Funktion weggelassen.

Visuelle Richtung: eigenständiges, hochwertiges Dark Mode Design nach der vorhandenen Tactical-Scanner-Referenz: Near-Black, Gunmetal und Stahlgrau als Flächen; Amber/Orange als Hauptakzent; Signalgrün nur sparsam für Live/Bereit; Gold als sekundärer Akzent und Rot für Gefahr. Cyan/Blau ist nicht mehr die visuelle Leitfarbe. Klare Typografie, große Touch-Ziele, wenig Text und sichere Kontraste im Match bleiben wichtig. Nutzer können später aus kontrastgeprüften COD-inspirierten Akzentfarben wählen; Warnungsfarben bleiben semantisch fest. Im Scanner lässt sich das Fadenkreuz nach Form, Farbe, Größe, Linienabstand und Deckkraft anpassen, mit Live-Vorschau und Zurücksetzen. Gemini darf das Design frei weiterentwickeln und verbessern.

## Spielersprache, Personalisierung und Store-Erlebnis

Die sichtbare Navigation und alle Beschriftungen folgen automatisch der Android-Systemsprache. Englisch ist der Rückfalltext in `values/`, Deutsch liegt in `values-de/`. Türkisch wurde auf Nutzerwunsch entfernt; nicht übersetzte Gerätesprachen erhalten vorerst englische Texte. Weitere Play-Store-Sprachen ergänzen wir nur mit vollständigen Übersetzungen und geprüftem ZonePulse-COD-Glossar statt wörtlicher Übertragung. Die offiziellen Season-1-Notizen verwenden unter anderem „Loadout“, „Gunsmith“ und „Apex Attachments“; Spieler sprechen außerdem von „Meta“, TTK und ADS. Im Deutschen bleibt „Meta“ sichtbar, „Loadout“ wird als vertrauter Spielbegriff benutzt und Abkürzungen werden beim ersten Auftreten kurz erklärt. App und Store-Texte müssen dieselben Spielbegriffe verwenden.

Für schnelle Wiedererkennung und Nutzerbindung kommen nur wenige, direkt sichtbare Vorteile nach vorn:

1. **Sofortiger Match-Nutzen:** Kamera an, Minimap automatisch scannen, erkannte Information kompakt anzeigen. Der Nutzer braucht weder Konto noch lange Einrichtung.
2. **Meta auf einen Blick:** nach Modus und Rolle sortierte Loadouts mit klar sichtbarem Patchstand. Zahlen erscheinen nur, wenn Daten wirklich geprüft sind.
3. **Funktioniert ohne Netz und ohne Werbung:** Karten, Favoriten und zuletzt geprüfte Meta-Daten bleiben lokal verfügbar; kein Login und keine Werbeunterbrechungen.
4. **Persönlicher Look:** wählbarer App-Akzent und konfigurierbares Scanner-Fadenkreuz mit Vorschau; diese Optionen verstecken sich in den Einstellungen und verdrängen keine Match-Funktionen.
5. **Später teilbar:** Stats Snapshot aus einem vom Nutzer importierten/gescannten Combat-Record-Screenshot, immer nach OCR-Korrektur und Freigabe.

Ein kurzes erstes Öffnen erklärt in höchstens drei Schritten Kameraziel, Fadenkreuz und Offline-Karte. Es zeigt keine erfundenen Waffenwerte oder Kartenfakten als Live-Inhalt. Für Google Play zählen eine stabile, nützliche App und ein wahrheitsgetreuer Store-Auftritt: echte Screenshots, klare kurze Nutzenbeschreibung und übersetzte Texte für die angebotenen Sprachen. Eine hohe Platzierung lässt sich nicht durch eine einzelne Zusatzfunktion garantieren. Quellen: [Google Play: App-Entdeckung und Ranking](https://support.google.com/googleplay/android-developer/answer/9958766), [Google Play: Store-Listing-Best-Practices](https://support.google.com/googleplay/android-developer/answer/13393723?hl=en-EN), [offizielle Warzone-Season-1-Patchnotes](https://www.callofduty.com/patchnotes/2026/11/call-of-duty-mw4-warzone-season-1-patch-notes).

## MVP-Funktionen

1. Automatische Minimap-Erkennung mit Karte/Modus-Auswahl und sichtbarer Korrektur.
2. Erkennung zuerst auf unterstützte Karten und HUD-Varianten begrenzen. Ein eigener Bildklassifikator ordnet Kartenausschnitt und POI zu; OCR liest nur sichtbare Textbereiche wie Codes und dient als zweite Stufe.
3. Ergebnisse mit Vertrauensstatus und Quelle/Zeitstand. Unsichere Treffer werden als Vorschlag gezeigt, nicht als Fakt.
4. Zoombare Karte mit wichtigsten bestätigten POIs, Filtern und eigenen Markierungen.
5. Waffen-/Build-Katalog mit Vergleich, Versionsdatum und Apex-Slot, sobald die konkreten Aufsätze verifiziert sind.
6. Offline-Basisdaten plus separat ladbare, versionierte Datenpakete für Karten, POIs, Codes und Meta. Der Warzone-Update-Feed wird ebenfalls ohne Neuinstallation aktualisiert.
7. Optionales Stummschalten, Lautstärke und dezente haptische Rückmeldung. Nur selbst erstellte kurze Signale im taktischen Stil, keine extrahierten Call-of-Duty-Audios.
8. **ZonePulse Meta Score**: eigener, erklärbarer Vergleich für einen konkreten Build, Modus und Einsatzbereich. Er zeigt Teilwerte und eine separat ausgewiesene Datenvertrauensstufe. Ohne vollständige Messwerte erscheint kein Score.

Die Season-1-Rotation, die offiziellen Apex-Neuzugänge und die aktuelle DMZ-Karte werden als versionierter Datenstand dokumentiert, nicht als zeitlose Liste: Battle Royale: Hajin und Verdansk; Resurgence: Zodiac und Rebirth Island; DMZ: Hajin und X01. Die Saisonhinweise führen X01 als Anlage unter Hajin. Quelle: [offizielle Season-1-Übersicht](https://www.callofduty.com/en/blog/2026/11/call-of-duty-modern-warfare-4-warzone-season-1), [Warzone Season 1 Reloaded](https://www.callofduty.com/patchnotes/2026/12/call-of-duty-mw4-warzone-season-1-reloaded-patch-notes).

Der Meta Score ist keine Popularitätszahl und keine von einer KI erfundene Tier-Stufe. Der v1-Entwurf gewichtet Schadensdruck 35 %, Kontrolle 25 %, Handling 20 %, Magazinausdauer 15 % und Rollenpassung 5 %. Datenvertrauen bleibt separat. Messlücken bedeuten „kein Score“, nicht eine Schätzung. Die Details und Freigabevoraussetzungen stehen in [Meta Score v1](meta-score-design.md).

## Meta & Loadouts: sofort sichtbar, Details auf Tipp

Die Startansicht heißt **Meta** und zeigt aktuelle Warzone-Loadouts sofort nach Modus und Einsatzrolle (Nahkampf, Long Range, Sniper/Support). Oben stehen Moduswahl und letzter Patch-/Datenstand, danach höchstens ein empfohlener Loadout plus eine klar markierte Alternative je Rolle. Die Loadout-Liste steht vor Score-Erklärungen; Berechnung und Vertrauensstufe liegen hinter „So funktioniert der Score“. Wir übernehmen nur nützliche Orientierung aus etablierten Meta-Seiten: datierte Loadouts, Aufsätze, TTK nach Distanz und kompakte Vergleichswerte. Auf kleinen Displays bleibt es einspaltig und ohne Werbeflächen. ZonePulse kopiert weder Ranglisten noch Community-Messdaten.

Eine Loadout-Karte zeigt Waffe, Rolle/Reichweite, Meta Score (falls valide), Datenvertrauen und Patchstand. Ein Tipp öffnet die kompatiblen Aufsätze; Apex wird separat mit Effekt, Kompatibilität und blockierten Slots markiert. TTK nach Distanz, ADS, Rückstoß/Kontrolle und Bullet Velocity stehen in den Details. Sniper-One-shot wird nur mit belegter Trefferzone, Reichweite, Modus, Rüstungsannahme, nötigem Aufsatz und Patchstand angezeigt. Ohne vollständige Belege steht dort „One-shot nicht belegt“.

Nicht jede Kennzahl gehört auf die erste Karte. TTK, Pick Rate, EaseScore und Mobility sind bei Vergleichsseiten sichtbar; ZonePulse zeigt davon in der Übersicht nur Meta Score und Rolle. Weitere Werte erscheinen im Detailvergleich. Pick Rate wird nur angezeigt, wenn eine belastbare Quelle, Stichprobe und ein Zeitraum verfügbar sind; sonst fällt sie weg. Der ZonePulse Score bleibt eine eigene, erklärte Messung und wird nicht mit einer Community-Popularitätszahl vermischt.

Visuelle Referenz: [CODMunity – Axion-Loadout](https://codmunity.gg/de/weapon/mw4/axion). Nützliche Muster sind der Modusfilter, sichtbares Patch-/Aktualisierungsdatum, Builds nach Einsatzrolle, eine kurze Top-Pick-Übersicht und direkt auffindbare Aufsatz-/Leistungsdetails. ZonePulse nutzt eine eigene mobile Reihenfolge, entfernt Werbeflächen und zeigt keine ungeprüften Community-Rankings oder Zahlen.

## Automatische Warzone-Updates

ZonePulse überwacht Warzone-weite offizielle Änderungen, nicht nur DMZ: Karten und POIs, Modi/Playlists und Rotation, Waffen/Apex-Aufsätze, Balancewerte, Loot und Buy Stations, Perks/Ausrüstung, Events sowie relevante HUD- und Gameplayänderungen. Primärquelle ist der offizielle [Call-of-Duty-Patchnotes-Index](https://www.callofduty.com/patchnotes) mit den verlinkten Warzone-Patchnotes und offiziellen Guides/Tac Maps. Der Index führt Titel, Datum und frühere Warzone-Updates; Season 1 Reloaded zeigt, dass sich unter anderem Modi, Buy-Station-Inventar, Loot und Waffen laufend ändern.

Ein zentraler Quellenprüfer kontrolliert den offiziellen Index und bekannte Warzone-Quellen regelmäßig, vergleicht Inhalts-Hashes und erkennt verlinkte neue Patchseiten. Bei der Recherche am 5. Dezember 2026 wurde auf den öffentlichen Call-of-Duty-/Activision-Seiten kein offizieller RSS-/Atom-Feed für Patchnotes oder Guides gefunden. Der Patchnotes-Index verlinkt ein Raven-Software-Trello unter „Live Issues“; dieses ist ein Issue-Tracker und kein vollständiges Balance-/Loot-Changelog. Deshalb darf es bekannte Probleme ergänzen, aber nicht Patchnotes oder bestätigte Spieländerungen ersetzen. Vor einer Automatisierung wird ein dokumentierter Abrufweg geprüft; keine Trello-API-Schlüssel in die Android-App einbetten. Der Prüfer erstellt kategorisierte Änderungskandidaten mit Patchdatum, Abrufzeit, Quell-URL, betroffenem Modus/Objekt und Belegstelle. KI darf sie knapp zusammenfassen und lokalisieren, aber keine Werte oder Spielmechaniken ergänzen, die nicht in der Quelle stehen.

Der reine offizielle Update-Feed darf nach Schema- und Quellenprüfung direkt erscheinen und immer auf die Originalnotiz verlinken. Änderungen an Karten/POIs, Codes, Attachments, Waffenwerten, Meta-Empfehlungen und Meta Scores bleiben prüfpflichtige Vorschläge; erst nach Freigabe gehen sie in ein signiertes, versioniertes Datenpaket. So ist der Spieler sofort über neue Patchnotes informiert, während taktische Daten nicht durch eine Fehlinterpretation still geändert werden.

Android prüft den kleinen Manifest-Feed beim App-Start und zusätzlich per WorkManager im Hintergrund. Das Betriebssystem darf solche periodischen Läufe verzögern; deshalb zeigt ZonePulse „Zuletzt geprüft“ an, nutzt bei Netzproblemen den letzten gültigen lokalen Stand und bietet eine manuelle Aktualisierung. Es gibt keinen App-Login und es werden keine Spieler- oder Matchdaten für diesen Updatefluss übertragen. WorkManager ist absichtlich nur ein zusätzlicher Sync-Auslöser, keine Garantie für eine exakte Uhrzeit, da Android periodische Aufträge wegen Energiesparregeln verzögern kann ([Android-Dokumentation](https://developer.android.com/develop/background-work/background-tasks/persistent/getting-started/define-work)).

Nicht im MVP: Account-Login, Cloud-KI, Chatbot, Live-Spielintegration, automatische Gegner-/Spielerkennung oder unbelegte Bunker-Codes. Diese erhöhen Aufwand oder benötigen eine verlässliche Schnittstelle, ohne die Kernaufgabe zu verbessern. Ebenfalls nicht im ersten Datenstand: veröffentlichte numerische Meta Scores ohne vollständige Testwerte und reproduzierbare Messungen.

## Datenstand und Grenzen

Die offizielle Season-1-Übersicht nennt Hajin als neue Battle-Royale-Karte und Zodiac als neue Resurgence-Karte; Verdansk und Rebirth Island kehren ebenfalls zurück. Die DMZ-Season-1-Hinweise nennen X01 als neue unterirdische Anlage in Hajin. Kartenlisten müssen deshalb versioniert und nach Modus gepflegt werden, nicht fest in der Oberfläche eingebaut werden. Quellen: [Warzone Season 1 – offizielle Übersicht](https://www.callofduty.com/en/blog/2026/11/call-of-duty-modern-warfare-4-warzone-season-1), [Season-1-Patchnotes – DMZ](https://www.callofduty.com/patchnotes/2026/11/call-of-duty-modern-warfare-4-season-1-patch-notes).

Zum Recherchezeitpunkt war in den geprüften offiziellen Quellen kein veröffentlichter Drittanbieter-Endpunkt für persönliche Call-of-Duty-Statistiken dokumentiert. Die Warzone-Season-1-Patchnotes sagen, dass Combat Record und Leaderboards ab Season 1 mitzählen und für Season 2 verfügbar werden sollen; das belegt eine In-Game-Ansicht, aber keine API für ZonePulse. Daher kein Konten-Login und kein direkter Kontenabruf im MVP.

Eine optionale spätere Funktion **Stats Snapshot** bleibt realistisch und einfach: Nach Verfügbarkeit des Combat Records importiert der Spieler einen eigenen Screenshot über den Android Photo Picker oder richtet die Kamera auf die geöffnete Statistikansicht. Lokale OCR schlägt lesbare Werte vor; vor dem Speichern bestätigt oder korrigiert der Nutzer sie. Ein Tipp auf „Snapshot erstellen“ rendert daraus eine ZonePulse-Share-Karte als Bild. Import, Korrektur und Bild bleiben lokal, bis der Nutzer das Teilen selbst auslöst; Spielernamen/IDs lassen sich vor dem Export ausblenden. Bei schlechter OCR wird kein Wert übernommen. Das ist zunächst ein späterer optionaler Schritt, abhängig davon, welche Warzone-Statistiken Season 2 tatsächlich anzeigt. Quelle: [offizielle Warzone-Season-1-Patchnotes, Combat Record & Leaderboards](https://www.callofduty.com/patchnotes/2026/11/call-of-duty-mw4-warzone-season-1-patch-notes).

Vergleichbare Angebote zeigen, dass Modusfilter für Karten, konkrete Aufsatzlisten und Screenshot-OCR bei Statistiken nützlich sind: [WZHUB Maps](https://wzhub.gg/map/warzone), [WZ Command Meta Builds](https://wzcommand.com/meta-builds), [Warzone Tracker](https://www.warzonetracker.com/). ZonePulse übernimmt nur diese nützlichen Aufgaben und bleibt werbefrei und auf drei Hauptbereiche fokussiert.

## Technische Architektur

- Native Android-App in **Kotlin und Jetpack Compose**, zunächst ein Gradle-Modul mit getrennten Paketen für `scanner`, `map`, `arsenal`, `stats`, `data` und `settings`.
- **CameraX** für Vorschau und Analyse. Für die laufende Analyse wird nur das neueste Kamerabild verarbeitet, damit die Vorschau bei langsameren Modellläufen flüssig bleibt. Die Analyse bindet sich an den Lebenszyklus der Scanner-Ansicht.
- **LiteRT/TensorFlow Lite** für ein kleines, auf Warzone-Minimaps trainiertes Erkennungsmodell. Generische Objekterkennung allein reicht nicht, um konkrete Spielkarten und POIs zuverlässig zu unterscheiden. OCR ergänzt die Bildklassifikation für lesbaren Text.
- **Room** für lokale POIs, Builds, Codes und Versionen; **DataStore** für Einstellungen. Ein kleiner zentraler Quellenprüfer beobachtet offizielle Warzone-Updates und erzeugt geprüfte, signierte Manifest-/Datenpakete für statisches Hosting. Die App synchronisiert das Manifest beim Start und periodisch über WorkManager; lokale Room-Daten bleiben die Offline-Quelle. Kein Spieler-Login und keine Übertragung von Matchdaten.
- Erkennungsmodell, Karte und Inhaltsdaten werden unabhängig versioniert. Bei fehlendem Netz nutzt die App den letzten gültigen lokalen Stand.
- Meta-Builds, Score-Eingaben, Score-Version, Datenvertrauen und Quellen gehören in getrennte Datensätze. Ein späteres Backend darf KI-Auswertungen nur als prüfbare Entwürfe speichern; Freigabe, Transaktion und geschützte Admin-Zugänge sind erforderlich.

CameraX dokumentiert `STRATEGY_KEEP_ONLY_LATEST` für Analysen mit variabler Laufzeit. Android beschränkt Kameradienste im Hintergrund; darum bleibt die Kamera-Nutzung an die sichtbare Scanner-Ansicht gebunden. Quellen: [CameraX ImageAnalysis](https://developer.android.com/media/camera/camerax/analyze?hl=en), [Android-Regeln für Foreground Services](https://developer.android.com/develop/background-work/services/fgs/restrictions-bg-start?hl=en), [ML Kit Custom Models](https://developers.google.com/ml-kit/vision/object-detection/custom-models/android?hl=en).

## Umsetzungsreihenfolge

1. **Design-Prototyp**: abgeschlossen als [zonepulse_concept.html](../design-prototype/zonepulse_concept.html). Er ist eine klickbare, lokale UI-Skizze mit Demo-Inhalten, keine Android-App.
2. **Datenbasis**: Karten-/Modus-Katalog, Inhaltsquellen, Schema für POIs und Versionierung festlegen. Jede reale Karte, jeder Code und jeder Aufsatz braucht Quelle und Aktualisierungsdatum.
3. **Native Hülle**: Compose-Navigation, drei Bereiche, Dark Mode, Offline-Datenmodell und Beispielinhalte.
4. **Scanner-Spike**: Kamera-Vorschau, Minimap-Ausschnitt, Klassifikation und OCR auf einer klar begrenzten Karte/HUD-Variante. Vor breiter Abdeckung echte Beispielaufnahmen sammeln und Qualität beurteilen.
5. **Karte und Arsenal vervollständigen**: geprüfte Kartenpakete und Meta-Inhalte aus geeigneten, erlaubten Quellen.
6. **Statistik-Import nur bei Erfolg**: Screenshot auswählen, OCR vorschlagen lassen, Nutzer bestätigt, Share-Karte lokal exportieren. Sonst aus dem Releaseumfang entfernen.

## Prüfkriterien vor breiter Veröffentlichung

- Keine Resultate als Fakten zeigen, wenn Karte/POI/Code nicht ausreichend sicher erkannt wurden.
- Jede Karte ist einem Modus und einem Datenstand zugeordnet.
- Scanner bleibt bei längerer Nutzung bedienbar und beendet Kamera/Analyse beim Verlassen.
- Karten und zuletzt geladene Meta-Daten sind offline lesbar.
- Apex-Hinweise erscheinen nur mit verifizierten Aufsatzdaten.
- Keine Werbe-SDKs, kein Konto-Zwang und keine unnötigen Uploads.
- Statistik-Share-Karte wird nur aus vom Nutzer bestätigten Werten erstellt.

## Hinweis zum Gemini-Prototyp

Die HTML-Datei demonstriert Layout und Bedienidee. Ihre POIs, Waffenwerte, Apex-Bezeichnungen und Statistiken sind Platzhalter; die enthaltenen Kartennamen sind keine bestätigte aktuelle Vollständigkeitsliste. Sie dürfen nicht in echte App-Daten übernommen werden. Die Vorschau im Browser wurde durch die Browser-Sicherheitsrichtlinie blockiert, daher wurde der Prototyp statisch geprüft.

## Hinweis zum beigefügten Backend-Entwurf

Der PostgreSQL-/NestJS-Entwurf enthält keine Felder für Messdaten, Score-Szenario oder Datenvertrauen. Außerdem wird der Patch-Hash vor erfolgreicher KI-Auswertung gespeichert; ein fehlgeschlagener Parse kann dadurch beim nächsten Lauf übersprungen werden. KI-Ausgaben würden ohne Quellenreview direkt veröffentlicht, Datenbankänderungen sind nicht transaktional und der manuelle Sync-Endpunkt ist unauthentifiziert. Der Entwurf dient als Architekturhinweis, wird aber nicht als produktionsreife Implementierung übernommen. CODMunity ist eine Funktionsreferenz für Build-Vergleich, TTK-/Ease-Metriken und Änderungshistorie; ZonePulse nutzt eine eigene Formel und eigene, dokumentierte Daten.
