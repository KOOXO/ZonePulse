# ZonePulse-Waffenkatalog: Entwurf

## Ziel

Der lokale Room-Katalog soll geprüfte Waffen, Aufsätze, kompatible Slots und Loadout-Builds speichern können. So entsteht eine belastbare Grundlage für die sichtbare Meta-Top-5, den ausklappbaren Rest, Apex-Aufbauten und spätere eigene Messwerte.

## Leitlinien

- Offline-first: Katalogeinträge bleiben lokal nutzbar; Updates können später als versionierte Pakete dazukommen.
- Belegbarkeit: Jeder veröffentlichte Fakt verweist auf eine Quelle. Fehlt eine belegte Messung, bleibt der Meta Score leer.
- Faktenarten nicht vermischen: offizielle Spieldaten, eigene Messungen und Community-Beobachtungen werden in Datenstatus und Oberfläche unterscheidbar gehalten.
- Keine unfreigegebenen Spielgrafiken voraussetzen. Waffenbilder sind optionale, separat freizugebende Asset-Referenzen.
- Bestehende Version-1-Daten behalten; die Schemaerweiterung erzeugt neue Tabellen und verwendet eine Room-Auto-Migration.

## Datenmodell Version 3

- `weapons`: stabile ID, Spielname, Waffenklasse, optionales freigegebenes Asset, optionale Quelle und Katalogversion.
- `weapon_attachments`: stabile ID, Name, Slot-ID, Effektbeschreibung, Verfügbarkeit, gesperrte Slots für Apex-Umbauten, optionale Quelle und Katalogversion.
- `weapon_attachment_compatibility`: freigegebene Kompatibilität zwischen Waffen und Aufsätzen, mit optionalem Quellenbeleg.
- `weapon_builds`: Waffe, Modus, Rolle, Patch-ID, Status, Datentyp (offizieller Fakt / eigene Messung / Community-Beobachtung), Quelle, letzte Prüfung und Katalogversion.
- `weapon_build_attachments`: exakt ein Aufsatz pro Slot eines Builds; Verweis auf Build und Aufsatz.

Die bestehenden `meta_score_measurements` bleiben unverändert. `buildId` wird beim Lesen auf einen freigegebenen oder veralteten Build geprüft; ein Score darf nur aus vorhandenen Messwerten eines sichtbaren Builds berechnet werden. Bestehende Quellen-, Karten- und Apex-Datensätze behalten ihre Tabellen.

Die Kette Room 1→2→3 ist additiv. Version 3 ergänzt an den generischen Aufsätzen das optionale `blockedSlots`-Feld mit leerem Default, sodass vorhandene Version-2-Einträge gültig migrieren.

## Betriebsregeln

1. Redaktionelle Änderung gegen offizielle Patchnotes oder ein reproduzierbares Messprotokoll prüfen.
2. Datenpaket mit Patch-ID, Katalogversion, Quellen-ID, Prüfdatum und Status erzeugen.
3. Paket atomar in Room übernehmen; ungültige Referenzen verhindern die gesamte Übernahme.
4. Nach Balance-Patch alte Builds als veraltet markieren statt aktuelle Meta-Werte vorzutäuschen.
5. Fehlerhafte Katalogversion über eine höhere korrigierte Version ersetzen; Updates bleiben nachvollziehbar.

## Nicht Teil dieser Änderung

Kein Backend, automatischer Web-Scraper, ungeprüfter Community-Datensatz, echter Meta Score, Waffenbildbestand oder Play-Store-Upload. Diese benötigen jeweils belastbare Quellen, Betrieb/Hosting oder Freigaben.
