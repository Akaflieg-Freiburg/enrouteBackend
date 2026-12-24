# Enroute Backend

Backend for [Enroute Flight Navigation](https://akaflieg-freiburg.github.io/enroute/). The first
API is the **weather API**: it regularly loads ICON-EU forecasts from the Deutscher Wetterdienst
(DWD), keeps wind and cloud cover for Europe in memory and serves them as JSON tiles.

Requirements and background: [`docs/enroute-wetter-backend-spec.md`](docs/enroute-wetter-backend-spec.md) (German).
How the DWD data is organised: [`docs/dwd-data-model.md`](docs/dwd-data-model.md).
The API contract is [`src/main/resources/openapi/weather-api.yaml`](src/main/resources/openapi/weather-api.yaml).

## Requirements

- Java 25. Gradle downloads it automatically if it is not installed (toolchain).
- Docker, for the DWD mock and for `./gradlew test`.

## Running

Against the real DWD server (loads the newest run for all of Europe, about 200 files and 190 MB per run):

```sh
./gradlew bootRun
```

Against the DWD mock, without any request to the DWD (Testcontainers starts the mock; Docker
must be running):

```sh
./gradlew bootTestRun
```

The mock always serves the same old run. In this mode the run is shown as if it had started in the
current hour (`TimeShiftingRunStore`, test code only), so the API has data at any time.

Until the first run is processed, the API answers `503`. The import is checked right after start and
then every 15 minutes. Memory for all of Europe is about 210 MB per run, and two runs exist briefly
while switching, so start with at least `-Xmx1g`.

### Docker image

```sh
docker build -t enroute-backend .
docker run --rm -p 8080:8080 --memory=1536m enroute-backend
```

The image uses Eclipse Temurin 25 (JRE) and runs as a non-root user. The JVM takes 75 % of the
container's memory limit as heap, so give the container at least 1.5 GB.

CI publishes images for `linux/amd64` and `linux/arm64` under one tag to
`ghcr.io/akaflieg-freiburg/enroute-backend`: `main` for the newest commit on `main`, `1.2.3` for a
tag `v1.2.3`, `latest` for the most recently pushed release (pre-releases such as `v1.3.0-rc.1`
excluded), and `sha-<commit>` for every build. Pull requests only build the image.

## API

Base path `/weather-api/v1`:

| Request | Description |
|---|---|
| `GET /availability` | Model run, available times, parameters and covered area |
| `GET /tiles/N47E007/times/2026-11-28T13Z` | One tile, one time |
| `GET /tiles/N47E007/times/2026-11-28T13Z..2026-11-28T19Z` | Range, every full hour, inclusive |
| `GET /tiles/N47E007/times/2026-11-28T13Z,2026-11-28T16Z` | List |

Tiles are 1° × 1°, named after their south-west corner. Only tiles completely inside the covered
area are served. Times are full hours in UTC: the current hour up to 6 hours ahead.

Health: `GET /actuator/health` (always `UP`, shows the loaded model run).
Metrics: `GET /actuator/prometheus`. No other actuator endpoints are exposed.

**Swagger UI:** http://localhost:8080/swagger-ui.html – shows `weather-api.yaml` and sends requests
to the running server ("Try it out"). The YAML file itself is served at
http://localhost:8080/openapi/weather-api.yaml.

## Configuration

`src/main/resources/application.yml`, prefix `weather`:

| Property | Default | Meaning |
|---|---|---|
| `dwd.base-url` | `https://opendata.dwd.de` | DWD server or mock |
| `dwd.model-path` | `/weather/nwp/v1/m/icon-eu/p` | Directory of the ICON-EU parameters on the server |
| `dwd.download-pause` | `500ms` | Pause before each download (fair use) |
| `importer.check-interval` | `15m` | How often to look for a new run |
| `importer.last-step` | `12` | Forecast steps 0..n hours of a run are imported |
| `importer.work-dir` | system temp | Directory for raw files, deleted after processing |
| `api.lead-hours` | `6` | Hours after the current hour that can be requested |
| `area.south/west/north/east` | whole grid | Crop the model grid, e.g. to Germany for testing |

## Mock data

`mock/dwd/` contains WireMock mappings, directory listings and GRIB2 files for one run (steps 0–6),
reduced to the native grid cells in Baden-Württemberg (7.5–10.5° E, 47.5–49.8° N). Source: Deutscher
Wetterdienst, ICON-EU run 2026-12-01 06 UTC. To recreate it from the newest DWD run:

```sh
./scripts/create-mock-data.sh
```

The script selects the cells with [CDO](https://code.mpimet.mpg.de/projects/cdo) inside a
temporary Docker container. `AREA` and `LAST_STEP` can be overridden by environment variables.

## Tests

```sh
./gradlew test
```

Tests annotated with `@WithDwdMock` start the WireMock mock with Testcontainers by themselves (one
container per test run). All other tests run without Docker.

`./gradlew check` runs the tests and Checkstyle (rules in `config/checkstyle/checkstyle.xml`, matched
to the existing code: e.g. no `*` imports, one sorted import block, at most 120 characters per line).

GitHub Actions runs `./gradlew check` on every pull request and every push to `main`
(`.github/workflows/ci.yml`). If it fails, the test and Checkstyle reports are attached to the run.
Only when it passes is the Docker image built. Before it is pushed, a smoke test starts the amd64
image with the importer off and expects `/actuator/health` to be UP.

`RegridderDwdComparisonTest` compares our regridding with the regular grid DWD published until
November 2026. Its fixtures in `src/test/resources/regrid/` were
extracted once from run 2026-12-01 06 UTC (source: Deutscher Wetterdienst). DWD no longer publishes
the regular grid, so they cannot be regenerated.

## Structure

Package `de.akaflieg_freiburg.enroute.backend.weather`:

| Package | Content |
|---|---|
| `api` (generated) | Interfaces and models from the OpenAPI file, in `build/generated` |
| `web` | Controllers, error mapping (RFC 9457), health indicator |
| `service` | Builds responses: `WeatherSnapshot` per request, availability, tiles, time notation |
| `parameter` | `WeatherParameter` per parameter (DWD variables, encoding, output) |
| `store` | `ModelRun` with its `EncodedFields` per hour, and `CurrentRunStore` (`InMemoryCurrentRunStore`) |
| `importer` | `ImportScheduler` → `RunUpdater` → `RunFinder` (newest complete run) and `RunProcessor` (download, regrid, encode) |
| `dwd` | DWD client, paths, GRIB2 decoding into `DwdField`s with NetCDF-Java |
| `grid` | `DwdGrid` (DWD's triangle cells), `LatLonGrid` (the grid we serve), `SubGrid`, `Regridder`, tile IDs |

Adding a parameter (e.g. `ceiling`): add it to `ParameterName` and `GridPoint` in the YAML file, then
write a new `WeatherParameter` component.

## Data source

Deutscher Wetterdienst (DWD), ICON-EU. Free to use, including commercial use, with attribution. The
API includes the attribution in every response.

## License

GNU General Public License v3.0, see [`LICENSE`](LICENSE). The weather data itself is subject to the
DWD terms above.
