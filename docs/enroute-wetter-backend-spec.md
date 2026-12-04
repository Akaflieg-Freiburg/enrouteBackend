# Enroute Weather Backend – erste Version

## Ziel

Ein **Spring-Boot-Backend**, das Vorhersagedaten des Modells **ICON-EU** vom Deutschen Wetterdienst regelmäßig herunterlädt, für **ganz Europa** aufbereitet, **im Arbeitsspeicher** hält und per **REST/JSON** ausliefert.

Inhalt der ersten Version: **Wind** und **Bedeckung** (tief, mittel, hoch).

Kontext: Später sollen die Daten in die App **Enroute Flight Navigation** (Open Source, Akaflieg Freiburg) einfließen. Diese erste Version ist bewusst einfach gehalten.

---

## Rahmen

- Java 21 oder neueres LTS, aktuelle stabile Spring-Boot-Version
- **Gradle** mit Wrapper, Kotlin DSL
- GRIB2 lesen mit **NetCDF-Java** (Unidata), keine externen Programme
- Umrechnung vom ICON-Dreiecksgitter auf ein reguläres Gitter in Java (seit Dezember 2026 liefert der DWD nur noch das Dreiecksgitter)
- Server-Code aus OpenAPI generieren (`weather-api.yaml`)
- **Keine Datenbank** in dieser Version, Daten nur im Arbeitsspeicher
- Der Service läuft lokal direkt mit `./gradlew bootRun` bzw. aus der IDE, nicht per Docker
- **Testcontainers** für den WireMock-Mock des DWD, in den Tests und für `./gradlew bootTestRun`
- Kein Dockerfile für den Service in dieser Version

---

## Daten

**Quelle:** `https://opendata.dwd.de/weather/nwp/v1/m/icon-eu/p/<PARAM>[/lvt1/100/lv1/<Pa>]/r/<Lauf>/s/<Schritt>.grib2`
Eine GRIB2-Datei pro Variable, Ebene und Vorhersagestunde auf dem nativen Dreiecksgitter, z. B.
`.../p/U/lvt1/100/lv1/85000/r/2026-12-01T06:00/s/PT003H00M.grib2`. Die bisherigen Pfade
`weather/nwp/icon-eu/grib/` mit regulärem Gitter hat der DWD nach dem 30.11.2026 eingestellt.
Details: [`dwd-data-model.md`](dwd-data-model.md).

**Exakte Dateinamen vor der Implementierung im Verzeichnislisting auf dem Server prüfen.**

**Lizenz:** Frei, auch kommerziell. Quellenangabe „Deutscher Wetterdienst“ in den API-Antworten mitliefern.

**Modell:** ICON-EU, Dreiecksgitter mit ca. 6,5 km Zellen. Das Backend rechnet es auf ein reguläres Längen-/Breitengitter mit 0,0625° Abstand um (Wert der nächstgelegenen Zelle). Neue Läufe alle 3 Stunden (00, 06, 12, 18 UTC bis +120 h; 03, 09, 15, 21 UTC bis +51 h), Werte stündlich. Das Backend verlässt sich nicht auf diesen Takt, sondern liest die Läufe aus dem Verzeichnislisting.

**Variablen:**
- Wind: `U_10M`, `V_10M` (10 m über Grund) sowie `U`, `V` auf 925, 850, 700, 600, 500 hPa
- Bedeckung: `CLCL` (tief), `CLCM` (mittel), `CLCH` (hoch), jeweils in Prozent
- Zellmittelpunkte: `CLAT`, `CLON` (nur Schritt 0), für die Umrechnung

**Zeitraum:** Die API bietet die aktuelle volle Stunde (UTC) und die nächsten 6 Stunden an, adressiert über absolute Zeiten. Ein Lauf ist erst einige Zeit nach seinem Start verfügbar. Damit „jetzt bis +6 h“ immer abgedeckt ist, werden pro Lauf die Vorhersagestunden **0 bis +12 h** verarbeitet (konfigurierbar).

**Gebiet:** Ganz Europa, also das größte reguläre Gitter, das vollständig im ICON-EU-Modellgebiet liegt. Es wird aus den Zellmittelpunkten berechnet (Lauf 2026-12-01: 25,0625° N–71,375° N, 25,125° W–63,6875° O, 742 × 1422 Punkte). Das Gebiet ist in `application.yml` konfigurierbar, damit zum Testen auch ein kleiner Ausschnitt (z. B. Deutschland) verarbeitet werden kann.

---

## Verarbeitung

1. **Neuen Lauf erkennen:** Alle 15 Minuten prüfen, ob ein neuer Modelllauf vollständig verfügbar ist (alle benötigten Dateien vorhanden). Beim Start sofort prüfen.
2. **Herunterladen:** Nur die benötigten Dateien, nacheinander mit kurzer Pause (Fair Use). Bei Fehlern später erneut versuchen.
3. **Dekodieren und umrechnen:** GRIB2 mit NetCDF-Java lesen. Zellmittelpunkte (`CLAT`/`CLON`) des Laufs laden und jedem regulären Gitterpunkt die nächstgelegene Zelle zuordnen. Alle Felder eines Laufs müssen dasselbe Dreiecksgitter (UUID) haben.
4. **Zuschneiden:** Auf das konfigurierte Gebiet.
5. **Kodieren:** In das kompakte Speicherformat umrechnen (siehe Speicherung).
6. **Bereitstellen:** Den neuen Lauf vollständig im Speicher aufbauen und erst dann austauschen.
7. **Aufräumen:** Heruntergeladene Rohdaten nach der Verarbeitung löschen. Den alten Lauf freigeben.

---

## Speicherung

Die Daten liegen **nur im Arbeitsspeicher**.

**Speicherformat (1 Byte pro Wert):**

| Wert | Ablage | Bereich |
|---|---|---|
| Windrichtung | Richtung / 10, auf Zehner gerundet | 1–36 (36 = Nord), 0 = Windstille |
| Windgeschwindigkeit | in Schritten von 0,5 m/s | 0–255 (0–127,5 m/s) |
| Bedeckung tief/mittel/hoch | Achtel (Oktas): `round(Prozent / 12,5)` | 0–8 |

- Windrichtung und -geschwindigkeit werden beim Verarbeiten aus U und V berechnet:
  - `speed = sqrt(u² + v²)`
  - `direction = (270 − atan2(v, u) · 180/π) mod 360`, auf Zehner gerundet, 0° → 360°
  - Unter 0,5 m/s gilt der Wind als Windstille (Richtung 0).
- **Pro Feld ein Byte-Array** (`byte[]`) über das ganze Gitter, also pro Kombination aus Stunde, Parameter und Ebene. Keine Objekte pro Gitterpunkt oder Kachel.
- **Kacheln werden erst bei der Anfrage** aus den Arrays ausgeschnitten und in JSON umgewandelt.

**Speicherbedarf** für ganz Europa: ca. 1,06 Mio. Gitterpunkte × (12 Byte Wind + 3 Byte Bedeckung) × 13 Stunden ≈ **206 MB**. Beim Wechsel auf einen neuen Lauf liegen kurzzeitig zwei Läufe im Speicher. Heap entsprechend setzen (z. B. `-Xmx1g`).

**Neuer Lauf:** Den Lauf komplett aufbauen und dann über eine einzige Referenz austauschen (z. B. `AtomicReference`). So liest die API nie einen halben Lauf.

**Nach einem Neustart** sind keine Daten vorhanden. Die API antwortet mit 503, bis der erste Lauf verarbeitet ist.

**Abstraktion:** Zugriff über ein Interface `CurrentRunStore` mit der Implementierung `InMemoryCurrentRunStore`. Später kann eine Variante mit Datenbank oder Memory-Mapped-Dateien ergänzt werden, ohne die API zu ändern.

---

## REST-API

**Datenschutz:** Das Backend verarbeitet **keine genauen Koordinaten** der Nutzer. Die App fragt nur feste Kacheln ab und berechnet selbst, welche sie braucht.

**Kacheln:** Festes Raster von 1° × 1°. Die ID bezeichnet die Südwest-Ecke, z. B. `N47E007` für 47–48° N, 7–8° O. Es gibt keine Liste aller Kacheln. Die Randpunkte gehören zu beiden angrenzenden Kacheln, damit die App über Kachelgrenzen interpolieren kann. Kacheln außerhalb des abgedeckten Gebiets liefern 404.

**Struktur:** Der Service bekommt später weitere APIs. Diese API heißt **weather-api** und liegt unter dem Pfad `/weather-api/v1`. Weitere APIs bekommen eigene Präfixe.

**API-first mit OpenAPI:** Die API ist vollständig in **`weather-api.yaml`** (OpenAPI 3.0) beschrieben, inklusive aller Felder. Diese Datei ist verbindlich.
- Server-Code mit dem OpenAPI-Generator-Gradle-Plugin (Generator `spring`) erzeugen: nur Interfaces und Modelle. Die Implementierung liegt in eigenen Klassen. Generierter Code wird nicht eingecheckt.
- Die YAML-Datei liegt unter `src/main/resources/openapi/weather-api.yaml`.
- Änderungen an der API immer zuerst in der YAML-Datei.

**Endpunkte:**
- `GET /weather-api/v1/availability` – aktuell verfügbare Zeiten (`availableTimes`), Parameter und abgedecktes Gebiet
- `GET /weather-api/v1/tiles/{tileId}/times/{times}` – Daten einer Kachel, z. B.:
  - `/tiles/N47E007/times/2026-10-25T10Z` – eine Zeit
  - `/tiles/N47E007/times/2026-10-25T10Z..2026-10-25T16Z` – Bereich (inklusive, stündlich)
  - `/tiles/N47E007/times/2026-10-25T10Z,2026-10-25T13Z` – Liste (sortiert, ohne Duplikate)
  - optional `?parameters=wind,cloudCover`
- `GET /actuator/health`

**Zeiten:** Absolute volle Stunden in UTC (`YYYY-MM-DDTHHZ`, auch `…THH:00Z` und `…THH:00:00Z`). Absolute statt relativer Stunden, damit eine URL eindeutig bleibt (kein Wechsel an der Stundengrenze, später cachebar). Abrufbar sind die Zeiten aus `/availability`; andere liefern 404. Deckt der Lauf die aktuelle Stunde nicht mehr ab, antwortet die API mit 503. Jede Vorhersage enthält ihre Gültigkeitszeit (`validTime`). Der Modelllauf steht nur zur Information in der Antwort.

**Lesbare Felder:** Die JSON-API ist für Entwicklung und Tests gedacht und darf groß sein. Produktiv kommt später ein Binärformat.
- Wind: `windDirection` (Grad, Vielfaches von 10, 360 = Nord, `null` bei Windstille) und `windSpeed` (m/s, in Schritten von 0,5)
- Bedeckung: `cloudCover` mit `low`, `medium`, `high` in Achteln (0–8)
- Jeder Gitterpunkt als eigenes Objekt mit `latitude`, `longitude` und den Werten der angefragten Parameter

**Erweiterbarkeit:** Parameter im Code als eigene Abstraktion umsetzen (Name, Ebenen, DWD-Variablen, Kodierung, Ausgabe). Ein neuer Parameter wie `ceiling` ist dann im Wesentlichen eine neue Implementierung plus ein Eintrag in der YAML-Datei.

**Weitere Anforderungen:**
- gzip-Komprimierung der Antworten aktivieren
- Keine Zugriffs-Logs mit IP-Adresse und angefragten Kacheln
- Kein ETag und kein Caching in dieser Version

---

## Mock für den DWD-Server

Ein **WireMock-Server** bildet den DWD-Open-Data-Server nach und liefert einen kleinen, festen Datensatz. So muss nicht bei jedem Start der DWD angefragt werden.

- **Basis-URL konfigurierbar** über `weather.dwd.base-url` (Standard `https://opendata.dwd.de`).
- **Start mit `./gradlew bootTestRun`:** startet den Mock per Testcontainers und setzt die Basis-URL darauf. Da der Mock immer denselben, älteren Lauf liefert, ersetzt die Test-Konfiguration den Speicher durch `TimeShiftingRunStore`: Er liefert den Lauf so, als hätte er in der aktuellen Stunde begonnen. Diese Zeitverschiebung ist reiner Testcode und nicht Teil des Produktivcodes.
- **Was der Mock liefert:**
  - die Verzeichnislistings (HTML wie beim DWD), die die Anwendung zur Erkennung neuer Läufe nutzt
  - die GRIB2-Dateien (Dreiecksgitter) für genau einen Lauf, mit allen benötigten Variablen, Ebenen und Zeitschritten
- **Kleiner Datensatz:** Von den GRIB2-Dateien eines echten Laufs werden einmalig nur die Zellen eines kleinen Ausschnitts (Baden-Württemberg) behalten. So bleibt der Datensatz bei wenigen MB und kann im Repository liegen (z. B. `mock/dwd/`).
- **Skript zum Erzeugen**, z. B. `scripts/create-mock-data.sh`: lädt einen aktuellen Lauf, behält nur die Zellen im Ausschnitt (`cdo selgridcell` in einem Docker-Container, nur als Entwicklungswerkzeug) und legt Dateien und Listings im Mock-Verzeichnis ab.

---

## Testcontainers

- Tests, die den DWD-Mock brauchen, starten ihn **selbstständig** über Testcontainers.
- Eigene Annotation `@WithDwdMock`: Ein so annotierter Test bekommt automatisch einen laufenden WireMock-Container mit den Mappings und Dateien aus `mock/dwd/`. Die Basis-URL wird per `@DynamicPropertySource` gesetzt.
- Testcontainers-Modul `org.wiremock.integrations.testcontainers`.
- Pro Testlauf nur ein Container (Singleton), nicht einen pro Testklasse.
- Unit-Tests ohne diese Annotation laufen ohne Docker.

---

## Tests

- Unit-Tests für Zuschnitt, Kachelbildung und Kachel-IDs
- Unit-Tests für die Umrechnung vom Dreiecksgitter (nächste Zelle, Gebietsgrenze) und ein Vergleich mit dem bis November 2026 vom DWD gelieferten regulären Gitter
- Unit-Tests für das Parsen der Zeit-Notation (einzeln, Bereich, Liste, ungültige Eingaben)
- Tests für die Zuordnung der angefragten Zeiten auf Vorhersageschritte und die verfügbaren Zeiten, mit fester Uhr (`Clock`)
- Unit-Tests für die Kodierung: U/V zu Richtung und Geschwindigkeit (Windstille, vier Hauptrichtungen, Rundung auf Zehner, 0° → 360°), Prozent zu Achteln
- Test für `InMemoryCurrentRunStore`: Austausch eines Laufs, kein halber Lauf sichtbar
- Ein Integrationstest für den kompletten Ablauf (Lauf erkennen, herunterladen, verarbeiten, ausliefern) mit `@WithDwdMock`
- Ein Test, der die API-Antwort für eine Kachel gegen das Schema aus `weather-api.yaml` prüft

---

## Fertig ist die erste Version, wenn

- `./gradlew bootTestRun` den Mock startet und den Dienst, der die Daten aus dem Mock lädt und ausliefert, ohne den DWD anzufragen
- `./gradlew bootRun` den Dienst startet, der selbstständig den neuesten ICON-EU-Lauf für ganz Europa lädt und verarbeitet
- `GET /weather-api/v1/tiles/N48E008/times/<jetzt>..<jetzt+6h>` plausible Wind- und Bedeckungsdaten für Baden-Württemberg liefert
- `./gradlew test` alle Tests ausführt und den Mock dafür selbst startet

---

## Zuerst prüfen

- Exakte Pfade auf `opendata.dwd.de/weather/nwp/v1/m/icon-eu/p/`, auch für `CLCL`, `CLCM`, `CLCH`, `CLAT`, `CLON`
- Ob NetCDF-Java die DWD-GRIB2-Dateien korrekt liest. Falls nicht: **nachfragen**, bevor eine Alternative eingebaut wird.

---

## Später, nicht Teil dieser Version

- Datenbank (PostgreSQL mit Liquibase, Tabelle z. B. `tile_forecast` mit Schlüssel aus Gültigkeitszeit und Kachel), Testcontainers für PostgreSQL
- Weitere Modelle (ICON-D2, ICON global, GFS), Regenradar
- Weitere Parameter (Temperatur, Wolkenuntergrenze, Niederschlag)
- Binärformat für die App, ETag/Caching
- Dockerfile für den Service, Deployment auf einen Server
- Darstellung in der App
