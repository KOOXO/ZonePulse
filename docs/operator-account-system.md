# ZonePulse Operator Profile & Account System

Stand: 5. Dezember 2026  
Status: Supabase Free ist für Staging freigegeben; das Staging-Projekt ist angelegt. Produktionsbetrieb und -kosten bleiben separat freigabepflichtig. Region, SMTP und Moderationsdienst sind noch nicht freigegeben.

## Produktumfang und Leitplanken

- Konto ist optional. Scanner, Karte, Meta und Intel bleiben ohne Anmeldung nutzbar.
- Die bestehende Android-App bleibt offline-first. Ein Konto ergänzt geräteübergreifende Sammlung und Community; es darf die Kernfunktionen nicht sperren.
- E-Mail dient ausschließlich der Anmeldung, Verifizierung, Wiederherstellung und Kontoverwaltung. Sie ist nie Teil öffentlicher Profil- oder Community-Antworten.
- Operator-Namen sind reserviert und eindeutig (normalisierte, case-insensitive Eindeutigkeit), werden serverseitig vergeben und nicht vom Client vorab als verfügbar zugesichert.
- Profil, Favoriten, Loadouts, Bewertungen und Kommentare sind getrennte Datenbereiche. Community-Werte werden niemals als offizielle Meta-/Intel-Daten ausgegeben.
- Keine privaten Nachrichten, Follower oder Chat-Funktionen in 1.0.
- V1-Avatare verwenden nur eigens erstellte oder nachweislich rechtmäßig nutzbare ZonePulse-Motive. Uploads benötigen getrennte Bildprüfung, Meldung, Löschung und Speicher-/Datenschutzfreigabe; sie werden nicht stillschweigend eingeführt.
- Moderation, Sperren, Meldungen, Einsprüche und Kontolöschung werden serverseitig durchgesetzt. Bei Moderationsausfall werden neue Inhalte zurückgehalten.
- Anonyme Supabase-Nutzer verwenden die Rolle `authenticated`. Favoriten dürfen nutzergebunden gespeichert werden; Community-Beiträge, Meldungen und Einsprüche müssen anonyme Nutzer serverseitig ablehnen. Lokale Gastnutzung benötigt trotzdem keine Supabase-Session.
- Room-Schema v7 bleibt zunächst unangetastet. Eine lokale Sync-Outbox/Cache-Migration wird erst nach bestätigter Backend-Wahl und Datenflussdesign spezifiziert. Die bisherige Sammlung in DataStore ist gerätegebunden und darf nicht als geräteübergreifende Speicherung dargestellt werden.

## Anbieterprüfung

| Lösung | Kosten laut offizieller Preisseite (Stand 2026-12-05) | Sicherheit und Passung | Datenschutz und Betriebsaufwand |
| --- | --- | --- | --- |
| **Supabase (Empfehlung)** | Free: $0, 50.000 MAU, 500 MB Datenbank, 5 GB Egress, 1 GB Storage; Free-Projekte können nach 7 Tagen Inaktivität pausieren. Pro ab $25/Monat, mit 100.000 MAU, 8 GB Datenbank und 7 Tagen Backups; weitere Nutzung, SMTP und Moderationsdienst können Zusatzkosten erzeugen. | Auth mit E-Mail/Passwort, Verifizierungs- und Wiederherstellungs-Flows; Postgres-Constraints/Transaktionen sind für reservierte Handles und atomare Konto-/Sammlungsoperationen geeignet. RLS kann Daten je Nutzer begrenzen. Jede exponierte Tabelle braucht explizite Grants und RLS; privilegierte Schlüssel bleiben serverseitig. | Region ist bei Projektanlage zu wählen; Auftragsverarbeitung, Unterauftragsverarbeiter, Transfers, Retention und Löschpfade vor Produktivbetrieb prüfen. Geringer Betriebsaufwand, aber kostenlose Pausen und fehlende Free-Backups sind Release-Blocker für ein verlässliches Konto. Supabase nennt eigenes SMTP als Produktionsmaßnahme. |
| **Firebase Authentication + Firestore** | Spark: $0 ohne Zahlungsmethode; Auth bis 50.000 MAU und Firestore-Kontingente (1 GiB, 20.000 Writes/Tag, 50.000 Reads/Tag). Überschreitungen bzw. zusätzliche Dienste können Blaze/verbrauchsbasierte Abrechnung erfordern. | Reife Android-Integration und E-Mail-/Passwortauth. Namensreservierung braucht transaktionale Claims und sorgfältige Security Rules. Servermoderation und sichere Kontolöschung benötigen vertrauenswürdige Serverlogik; Cloud Functions sind nicht im Spark-Plan enthalten. | Datenregion ist festzulegen. Rules, App Check, Rollen-/Adminzugriff und Löschkaskaden müssen zusätzlich geprüft werden. Guter Android-Fit, jedoch weniger natürlich relational als Postgres und Kostenprognose hängt an Reads/Writes und serverseitigen Funktionen. |
| **Appwrite Cloud oder Self-hosted** | Cloud-Preisübersicht nennt serverless Datenbank-Compute ohne feste Grundgebühr und dedizierte Compute-Stufen ab $10/Monat je Datenbank; die tatsächlichen Quoten/Projektkosten hängen vom gewählten Plan und Verbrauch ab. Self-hosted hat keinen Anbieterpreis, aber laufende Hosting-, E-Mail-, Backup- und Betriebs-/Patchkosten. | Auth-, Datenbank- und Funktionsbausteine vorhanden. Reservierte Namen und moderierte Veröffentlichungen benötigen weiterhin serverseitige Transaktionen/Funktionen und korrekt abgesicherte Regeln. | Cloud-Region, DPA und Subprozessoren vor Auswahl verifizieren. Self-hosting verlagert Updates, Monitoring, Backups, Incident Response und Verfügbarkeit auf ZonePulse. Insgesamt höherer Betrieb als ein Managed-Prototyp. |

### Entscheidungsvorschlag

**Entscheidung:** Supabase ist für **kostenloses Staging** ausgewählt und freigegeben. Die relationale Datenbank passt zu eindeutigen Handles, verknüpften Favoriten, Reviews, Meldungen und Löschkaskaden. Das Projekt ist noch nicht mit der App konfiguriert. Für Produktion muss vorab eine dokumentierte Freigabe über mindestens Pro ab $25/Monat sowie SMTP und gegebenenfalls Moderationskosten erfolgen; es wird keine kostenpflichtige Infrastruktur ohne diese Freigabe eingeführt.

Aktuelle Gesamtpreise lassen sich für Moderation, E-Mail-Zustellung und spätere Bildprüfung ohne Nutzungsannahmen nicht seriös beziffern. Benötigt werden vor Release eine Budgetobergrenze, Quoten-/Alert-Regeln und ein Verhalten bei Erreichen der Limits. Preise und Tarifbedingungen vor jeder Freigabe erneut prüfen.

## Umsetzungsstand

- Implementiert: optionale Supabase-Auth-Grundlage mit PKCE, verschlüsselter Sessionablage, E-Mail-/Passwortregistrierung, Verifizierung/Reset, Profil-/Avatar-RPCs, Favoriten-API, Profilansicht und Auth-Deep-Link.
- Implementiert: Versionierung von Debug-Builds auf das Staging-Projekt und Release-Builds auf getrennte Produktionsparameter. Der bereitgestellte Staging-Publishable-Key liegt lokal in `%USERPROFILE%\.gradle\gradle.properties` (außerhalb des Repositories); ein Debug-APK wurde damit erfolgreich gebaut.
- Implementiert: Basismigration und nachfolgende Berechtigungs-/RLS-Härtungsmigration. Sie wurden noch nicht auf das Projekt angewendet oder dort verifiziert.
- Lokal verifiziert: Debug- und Release-Kotlin-Kompilierung sowie `testDebugUnitTest` sind erfolgreich. Das bestätigt weder eine Verbindung zum Supabase-Projekt noch Auth, Profil-/Favoritensync oder die Migrationen.
- Für diese Prüfung korrigiert: Avatar-Updates verwenden nun dieselbe gültige Operator-Session-Prüfung wie Profil-/Favoritenoperationen; anonyme Sessions laden Profil und Favoriten nach der Anmeldung ebenfalls erneut.
- Staging-Erreichbarkeit: Supabase Auth-Health und öffentliche Auth-Einstellungen antworten mit HTTP 200. Der lesende Zugriff auf `operator_profiles` antwortet mit HTTP 404; das Operator-Schema ist daher im Projekt noch nicht verfügbar. Es wurde kein Konto angelegt und keine Migration ausgeführt.
- Lokale SQL-Validierung: Alle vier vorbereiteten Migrationen wurden in Reihenfolge in einer isolierten PGlite-PostgreSQL-WASM-Instanz mit Auth-Testfunktionen ausgeführt. Anonyme Profilanlage, case-insensitive Namenskonflikte, Favoritenisolation, Profilspalten-Grants, Pending-Review-Sichtbarkeit, Moderations-/Ban-Schreibschutz, Reporting-/Appeal-Ablehnung und erneute Ausführung aller Migrationen wurden geprüft und bestanden. Das ist kein Full-Supabase-, PostgREST- oder Remote-Test.
- Umgebungs-Gate: Das Dashboard wurde vom Nutzer als `main – PRODUCTION` beschrieben. Eine isolierte Staging-Umgebung ist daher nicht bestätigt; die bekannte Projekt-URL darf bis zur Identitätsklärung nicht als Staging behandelt werden. Empfehlung: separates kostenloses Supabase-Projekt mit eigener Projekt-Referenz, Datenbank, URL und Publishable-Key verwenden.
- Kataloginventar vom 5. Dezember 2026: Alle neun erwarteten Operator-Tabellen und alle fünf erwarteten Funktionen fehlen; Operator-Spalten, zugehörige Policies und Grants fehlen ebenfalls. `pgcrypto` ist bereits installiert. Gefundene `auth.schema_migrations`, `realtime.schema_migrations` und `storage.migrations` sind dienstinterne Metadaten; das Schema `supabase_migrations` fehlt. Daher ist keine Operator-Migration als bereits vollständig ausgeführt belegt. Es wurde nichts an der Datenbank geändert.
- Noch offen: echte Staging-Projektkonfiguration, Favoriten-Verknüpfung in den Inhalts-Flows samt Offline-Outbox, Community-UI und serverseitige automatische Moderation/Admin-/Einspruchsabläufe.
- Room bleibt v7; Konten sind optional. Ohne Staging-Konfiguration zeigt die App den Offline-Modus und behauptet keine Kontofunktion.
- Der Android-Fluss erstellt auf ausdrücklichen Nutzertipp ein anonymes Konto und ermöglicht anschließende E-Mail-Verifizierung/Passwort-Sicherung per `updateUser`. Die Supabase-Provider-Option muss im Dashboard aktiviert werden; die Publishable-Key allein hat dafür keine Adminrechte. Anonymous-First speichert Daten gerätegebunden bis zur Sicherung; anonyme Konten benötigen eine spätere, kostenlose Bereinigungsregel.

### Build-Konfiguration

Debug-Builds verwenden nur `zonepulse.staging.supabaseUrl` und `zonepulse.staging.supabasePublishableKey`; ohne beide Werte bleibt Auth deaktiviert. Es gibt absichtlich keinen URL-Default, damit der als `main – PRODUCTION` gemeldete Projektendpunkt nicht versehentlich als Staging verwendet wird. Release-Builds lesen ausschließlich `zonepulse.production.supabaseUrl` und `zonepulse.production.supabasePublishableKey`; ohne Produktionswerte bleibt Auth deaktiviert. Die Properties können in `%USERPROFILE%\.gradle\gradle.properties` gesetzt werden. Der Key wird in die APK eingebettet und ist eine öffentliche Publishable-Key, keine Laufzeitabhängigkeit vom PC oder von einer Umgebungsvariable. Es werden ausschließlich `sb_publishable_`-Werte akzeptiert; Service-Role-/Secret-Keys sind für Android verboten.

Die Migrationen sind in Reihenfolge anzuwenden:

1. `20261205185000_zonepulse_migration_history.sql` — richtet die private ZonePulse-Migrationshistorie ein.
2. `20261205190000_operator_accounts.sql` — Basisschema, Initial-RLS und Nutzerfunktionen.
3. `20261205193000_operator_accounts_access_hardening.sql` — minimale Grants und restriktive Policies.
4. `20261205194500_operator_accounts_anonymous_first.sql` — erlaubt Profilreservierung für anonyme oder bestätigte Konten.

Die Härtungsmigration begrenzt öffentliche Lesespalten und schützt Community-Meldungen/Einsprüche mit restriktiven RLS-Regeln vor anonymen JWTs. Eine fehlende `is_anonymous`-Angabe wird fail-closed abgelehnt. Community-Meldungen sind auf veröffentlichte Beiträge anderer Nutzer beschränkt. Die Anonymous-First-Migration erlaubt anonymen Konten die reservierte Operator-Profilanlage; Bewertungen bleiben bestätigten permanenten Konten vorbehalten. Öffentliche Profil- und Review-Abfragen enthalten keine E-Mail-Spalte; E-Mail-Adressen liegen ausschließlich in Supabase Auth. Moderationsentscheidungen, Sperren und Auditdaten haben keine Grants oder Client-Schreibpfade. Eine Moderationsverwaltung ist damit noch nicht implementiert.

Die Bestandsprüfung ergab: Operator-Objekte fehlen vollständig; `pgcrypto` ist bereits installiert. Supabase-interne Tabellen wie `auth.schema_migrations`, `realtime.schema_migrations` und `storage.migrations` sind kein Operator-Migrationsnachweis; `supabase_migrations.schema_migrations` fehlt. Die neue Tabelle `public.zonepulse_migration_history` dient ausschließlich der expliziten ZonePulse-Migrationshistorie; sie ist nicht die Supabase-interne Tabelle und wird durch die erste SQL-Datei mit RLS und ohne Client-Grants eingerichtet. Jede Datei hat Transaktionsgrenzen, Abhängigkeits-/Doppelanwendungsprüfungen und einen Ledger-Eintrag am Transaktionsende. Die Basismigration verweigert Start, falls erwartete Tabellen/Funktionen bereits existieren. Bei SQL-Fehler nicht blind wiederholen: Transaktion und Ledger-/Katalogzustand prüfen. Details und eine reine Statusabfrage: [`supabase/README.md`](../supabase/README.md). Noch keine Migration wurde ausgeführt; die vorbereiteten Dateien sind nicht als produktiv bestätigt.

## Zielarchitektur nach Anbieterfreigabe

1. **Auth:** E-Mail/Passwort mit verifizierter E-Mail, Passwort-zurücksetzen, sichere Session-Verwaltung und Logout. Login/Magic-Link kann als Alternative bewertet werden; keine Telefonnummer und keine Social-Login-Pflicht. Client speichert keine Passwörter oder Service-Rolle-Schlüssel.
2. **Profil:** öffentlich nur stabile Nutzer-ID, reservierter Operator-Name und erlaubter Avatar-Verweis. E-Mail liegt ausschließlich in Auth. Öffentliche Profilabfrage gibt nur freigegebene Felder zurück.
3. **Sammlung:** serverseitige, nutzergebundene Einträge mit Kategorie und kanonischer Inhalts-ID (Waffe, Blueprint, Aufsatz, Build, Loadout, Meta-Empfehlung). Keine Duplikate pro Nutzer/Kategorie/Inhalt; Sync ist idempotent.
4. **Community:** Kommentar und Bewertung referenzieren Nutzer-ID und zulässiges Waffen-/Build-/Loadout-Ziel. Öffentliche Antwort enthält Operator-Name/Avatar-Snapshot, nie E-Mail. Besitzer kann eigene Beiträge bearbeiten/löschen; Änderungs- und Moderationsereignisse bleiben nachvollziehbar.
5. **Moderation:** Client schreibt ausschließlich in einen serverseitig kontrollierten Einreichungspfad. Status startet `PENDING`; Veröffentlichung erst nach erfolgreicher Prüfung. Bei Timeout, Anbieterfehler oder unklarem Resultat bleibt der Beitrag unsichtbar und kann in eine manuelle Warteschlange gehen. Geprüft werden Beleidigungen, Mobbing, Drohungen, Hassrede, Spam und persönliche Angriffe. Automatische Entscheidungen, Regelversion, Ergebnis, Moderatorenaktion und Einspruch werden minimiert protokolliert.
6. **Sperren und Admin:** serverseitiges Community-Status-/Sperrmodell mit Ablauf, Begründungskategorie, handelnder Moderationsrolle und Einspruchsstatus. Moderatoren authentifizieren sich mit getrennten Rollen/MFA; keine Adminrechte im Android-Client und kein clientseitig setzbarer Sperrstatus.
7. **Löschen/DSGVO:** authentifizierter Löschantrag mit erneuter Bestätigung; serverseitige Kaskade für Profil, Favoriten und Beiträge bzw. Anonymisierung nur dort, wo eine dokumentierte Rechtsgrundlage/Retention dies erlaubt. Auth-Konto, Avatar-Objekte, Moderationsdaten, Backups und E-Mail-Dienst explizit berücksichtigen. Löschfrist und notwendige Aufbewahrung vor Launch mit Datenschutzverantwortlichen festlegen.
8. **Offline-Sync:** lokale Kernfunktionen ohne Session unverändert. Nach späterer Room-Migration werden eigene Daten lokal gecacht und Änderungen in einer nutzergebundenen Outbox vorgemerkt; Sync nur mit gültiger Session und Internet. Konfliktregeln, Logout auf gemeinsam genutztem Gerät und lokales Löschen/Cachen sind Teil des Designs. Room v7 bleibt bis dahin unverändert.

## Reihenfolge, Abhängigkeiten und Abnahmekriterien

1. **Staging-Freigabe (erteilt):** Supabase Free ist für Staging ausgewählt. Projektregion, Secrets und Testdaten müssen eingerichtet werden. Produktionsregion/-budget, SMTP, Moderationsansatz, Aufbewahrung und Datenschutzprüfung bleiben vor Release zu entscheiden. Keine Credentials in Git.
2. **Daten-/Sicherheitsfundament:** Schema und Migrationen, eindeutige normalisierte Namen mit serverseitiger Reservierung, RLS-/Rules-Matrix, Auth- und Löschabläufe sowie Abuse-/Rate-Limits entwerfen und testen. Jede Tabelle erhält Negativtests für fremde Nutzerzugriffe.
3. **Optionales Konto und Profil:** Registrierung, Verifizierung, Login, Logout, Wiederherstellung, Profil bearbeiten, erlaubte Avatare und Kontolöschung integrieren; Gastnutzung aller Kernbereiche verifizieren.
4. **Sammlung und Sync:** Favoriten aus Waffen/Builds/Loadouts/Intel direkt speichern, kategorisiert durchsuchen sowie offline puffern und nach Anmeldung geräteübergreifend synchronisieren. DataStore-Favoritenmigration bzw. -Zuordnung ausdrücklich testen.
5. **Community und Moderation:** Reviews/Kommentare nur für Waffen, Builds und Loadouts; Eigentümeraktionen, automatische Vorprüfung, `PENDING`-Fail-closed, Nutzer-Meldung, Sperren, Moderationsprotokoll, Verwaltungsoberfläche und Einsprüche.
6. **Freigabe:** E-Mail-Zustellbarkeit, Lösch- und Exportprozesse, Rollen/Backups/Monitoring, Barrierefreiheit, Lokalisierung, Datenschutztext und Play Data Safety finalisieren. Avatar-Uploads werden separat freigegeben und geprüft.

Pflichttests: Registrierung/Verifizierung und Login/Logout, Reset-Token, gleichzeitige Reservierung desselben Operator-Namens (genau ein Erfolg), E-Mail bleibt in allen öffentlichen Antworten verborgen, Offline- und Mehrgeräte-Favoritensync, Kommentarzuordnung/Besitzerrechte, fremde Datenzugriffe, Moderations-Timeout/Fallback ohne Veröffentlichung, Meldung/Sperre/Einspruch, Kontolöschung inkl. abhängiger Daten und Gastzugang zu Scanner/Karte/Meta/Intel.

## Quellen

Offizielle Dokumentation und Preise, abgerufen am 5. Dezember 2026:

- [Supabase Pricing](https://supabase.com/pricing)
- [Supabase Auth](https://supabase.com/docs/guides/auth)
- [Supabase Row Level Security](https://supabase.com/docs/guides/database/postgres/row-level-security)
- [Supabase User Management](https://supabase.com/docs/guides/auth/managing-user-data)
- [Supabase Production Checklist](https://supabase.com/docs/guides/deployment/going-into-prod)
- [Firebase Pricing](https://firebase.google.com/pricing)
- [Firebase email/password Auth for Android](https://firebase.google.com/docs/auth/android/password-auth)
- [Appwrite Pricing](https://appwrite.io/pricing)
