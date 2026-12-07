# ZonePulse Meta Score v1

## Ziel

Eine verständliche Vergleichszahl für einen konkreten Waffen-Build, Modus und Einsatzbereich. Sie soll beantworten: „Wie gut passt dieser Build für diese Aufgabe?“ Sie ist keine allgemeingültige Waffen-Wahrheit und ersetzt weder Spielgefühl noch individuelle Präferenz.

## Score und Datenvertrauen getrennt halten

- **Meta Score (0–100)** bewertet gemessene Leistung des Builds.
- **Datenvertrauen (A–C / noch keine Daten)** bewertet, wie belastbar und aktuell die Messung ist.
- Ein niedriger Datenstand darf nicht durch einen hohen Score verdeckt werden. Ohne ausreichende Eingabedaten zeigt ZonePulse `—` statt einer erfundenen Zahl.

## Empfehlung, offizielle Fakten und Messwerte trennen

Der Meta-Tab führt drei klar erkennbare Informationsarten:

1. **Offizielle Fakten**: Waffen-/Aufsatzname, Kompatibilität, Apex-Effekt, Availability und offizielle Balanceänderungen. Quelle sind COD-Patchnotes und Guides.
2. **Meta-Empfehlung**: ein redaktionell kuratierter Build für Modus, Rolle und Distanz. Das ist eine aktuelle Empfehlung, aber kein offizieller Activision-Wert. Karte zeigt Herausgeber/ZonePulse-Redaktion und Prüfdatum.
3. **ZonePulse-Messwerte**: TTK, Kontrolle, Handling und Meta Score. Diese erscheinen nur, wenn Testaufbau, Version und Messdaten hinterlegt sind; sie werden nie aus dem Rang einer anderen Website übernommen.

Damit kann ZonePulse Empfehlungen und Attachments gut lesbar darstellen, ohne Messlücken mit erfundenen Zahlen zu füllen. Eine Empfehlung ohne eigenen vollständigen Messsatz kann mit externer Quelle oder redaktionell kuratiertem Herkunftsnachweis erscheinen; Score und One-shot-Aussage bleiben leer, bis ihre Bedingungen belastbar belegt sind.

## Bewertungsmodell

Score wird pro Rolle, Modus und Reichweitenprofil berechnet. V1 startet mit folgenden transparenten Gewichtungen:

| Faktor | Gewicht | Messgrundlage |
| --- | ---: | --- |
| Schadensdruck | 35 % | TTK gegen festgelegte Rüstungs-/Lebenspunkteprofile und mehrere Distanzen |
| Kontrolle | 25 % | horizontale/vertikale Abweichung, Streuung und Rückstoßkontrolle in reproduzierbaren Tests |
| Handling | 20 % | ADS, Sprint-to-Fire, Bewegung und Nachladezeit |
| Durchhaltevermögen | 15 % | Magazin, Zeit bis zum Leerlaufen und Nachladeunterbrechung |
| Rollenpassung | 5 % | Eignung für das gewählte Profil, zum Beispiel Langdistanz oder Nahkampf |

Jede Teilmetrik wird innerhalb derselben Klasse/Rolle auf 0–100 normiert. Das UI zeigt Gesamtscore, Teilwerte, Szenario und Versionsstand. Apex-Builds werden als eigene Konfiguration gerechnet. Durch Apex blockierte Slots wirken sich über die tatsächlich gemessenen Teilwerte aus; der Apex-Name allein gibt keinen Bonus.

Diese Gewichtung ist eine **Start-Hypothese**, keine behauptete Spielkonstante. Bevor der Wert als „Meta Score“ beworben wird, muss ZonePulse ihn mit reproduzierbaren Tests und mehreren Patchständen kalibrieren. Änderungen an Gewichten erzeugen eine neue Score-Version; alte Resultate behalten ihre Version.

## Einfache Meta-Ansicht und sinnvolle Vergleichsmuster

Etablierte Meta-Seiten machen Builds nach Spiel, Saison, Rolle und Reichweite auffindbar. CODMunity ergänzt TTK nach Distanz, One-shot-Reichweite für Sniper, Ease-/Mobility-Werte und Build-Codes; WZHUB gruppiert nach Meta-Stufe, Waffentyp, Einsatzreichweite und Build-Variante. Für ZonePulse übernehmen wir diese verständlichen Aufgaben, nicht deren Tierlisten, Scores oder Datensätze.

Die Arsenal-Übersicht bleibt bewusst knapp: Modus wählen, dann empfohlene Builds für wenige Rollen sehen. Pro Karte genügen Waffe, Rolle/Reichweite, ZonePulse Meta Score (nur bei ausreichenden Daten), Vertrauensstufe und Patchdatum. Auf Tipp folgen komplette kompatible Aufsätze, ein sichtbar separater Apex-Slot mit Wirkung/gesperrten Slots und die Detailwerte. Ein Zwei-Build-Vergleich ist optional. Pick Rate ist nur zulässig, wenn Quelle, Messzeitraum und Stichprobe transparent sind; fehlende Popularitätsdaten werden nicht geschätzt.

Bei Snipern ist „One-shot“ keine pauschale Waffeneigenschaft, sondern ein Ergebnis unter Bedingungen. Der Datensatz muss Modus, Gesundheits-/Rüstungsprofil, Trefferzone, Reichweitenlimit, Aufsatzkonfiguration, Patchversion und Messquelle festhalten. Die Kurzansicht darf „One-shot“ nur dann als Badge verwenden, wenn diese Bedingungen belegbar sind; sonst steht dort keine One-shot-Aussage. Das ist besonders wichtig, weil die offiziellen Reloaded-Notes Änderungen an Schadensprofilen, Headshot-Multiplikatoren und ADS-Zeiten dokumentieren.

## Vertrauensstufen

- **A**: offizieller Änderungsstand bekannt, vollständige Werte und reproduzierbare Messungen mit dokumentiertem Testaufbau und ausreichender Wiederholung.
- **B**: ein Teil der Werte stammt aus transparenten unabhängigen Tests; Testabdeckung oder Wiederholungen sind geringer.
- **C**: einzelne Werte fehlen oder beruhen auf kuratierten/communitybasierten Angaben; als vorläufig anzeigen.
- **Noch keine Daten**: Score nicht berechnen.

Zusätzlich speichern: `source_url`, `retrieved_at`, Spielversion/Patch, Modus, Distanzprofil, Rüstungsprofil, Testprotokoll, Stichprobenzahl und wer die Daten freigegeben hat.

## Apex und Meta-Inhalte

1. Offizielle Patchnotes belegen Namen, Effekte, Waffenkompatibilität, gesperrte Slots und Verfügbarkeit.
2. Diese Angaben allein beweisen nicht, dass ein Aufsatz Meta ist. Für Empfehlungen braucht es separate, nachvollziehbare Performance- und Nutzungsdaten.
3. Patch-Parser dürfen Änderungen als Entwurf vorschlagen. Veröffentlichung erfolgt erst nach Quellenprüfung und Freigabe.
4. Builds, Scores, TTK-Angaben und Tier-Zuordnungen werden nicht aus CODMunity oder anderen Konkurrenten kopiert. Ein Vergleich mit Angeboten wie CODMunity dient nur als Funktionsreferenz: Build-Listen, TTK-/Ease-Vergleich, Filter und Änderungshistorie sind für Nutzer hilfreich.

## Backend-Entscheidung

Für die erste Android-Version keine PostgreSQL-/NestJS-Infrastruktur voraussetzen. Versionierte, quellbelegte Datenpakete können offline genutzt und unabhängig von der App aktualisiert werden. Sobald redaktionelle Pflege, Nutzerfeedback oder sichere Veröffentlichungsabläufe ein Backend wirklich erfordern, kann PostgreSQL die normalisierten Quellen, Builds, Testmessungen, Score-Versionen und Patch-Historie speichern.

Die beigefügte Vorlage wird nicht ungeprüft ausgeführt: Der Hash-Checkpoint wird vor erfolgreichem Parsing vorgezogen, `weapon_meta` enthält keine messbaren Score-Faktoren oder Vertrauensdaten, die KI-Antworten werden direkt publiziert, Datenbankänderungen sind nicht in einer Transaktion und der manuelle Sync-Endpunkt ist unauthentifiziert. Ein späterer Worker darf KI nur für unverbindliche Extraktionsentwürfe nutzen; Quellenbeleg, Schema-Validierung, Review, Transaktion und geschützte Admin-Aktionen sind Pflicht.

## Referenzen

- CODMunity beschreibt öffentlich Meta-/Loadout-Rankings, TTK-Vergleiche, einen EaseScore, Build-Vergleiche, Nutzungs-/Trendansichten sowie Buff-/Nerf-Historie. ZonePulse übernimmt davon die Nutzeraufgaben, entwickelt aber eine eigene Berechnung und Datengrundlage: [CODMunity App Store](https://apps.apple.com/us/app/codmunity-warzone-mw4-meta/id6443736126?platform=watch), [CODMunity Funktionen](https://apps.apple.com/bz/app/codmunity-warzone-mw4-meta/id6443736126?platform=watch).
- Produktmuster am 5. Dezember 2026 geprüft: [CODMunity Warzone Meta & Stats](https://codmunity.gg/warzone), [CODMunity Weapon Stats & Comparisons](https://codmunity.gg/weapon-stats/warzone), [WZHUB Warzone Meta Loadouts](https://wzhub.gg/loadouts). Diese Quellen dienen nur als UI-/Feature-Referenz, nicht als Datenquelle für ZonePulse-Builds oder Scores.
- Offizielle Warzone-Patchnotes listen Apex-Aufsätze und beschreiben ihre Effekte; dies ist eine Primärquelle für Existenz/Kompatibilität, nicht für Meta-Stärke: [Season 1 Patchnotes](https://www.callofduty.com/patchnotes/2026/11/call-of-duty-mw4-warzone-season-1-patch-notes), [Season 1 Reloaded Patchnotes](https://www.callofduty.com/patchnotes/2026/12/call-of-duty-mw4-warzone-season-1-reloaded-patch-notes).
