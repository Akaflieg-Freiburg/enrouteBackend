# Enroute Backend

Backend for [Enroute Flight Navigation](https://akaflieg-freiburg.github.io/enroute/). The first
API is the **weather API**: it regularly loads ICON-EU forecasts from the Deutscher Wetterdienst
(DWD), keeps wind and cloud cover for Europe in memory and serves them as JSON tiles.

- [Requirements](#requirements)
- [Running](#running)
- [Docker image](#docker-image)
- [API](#api)
- [Configuration](#configuration)
- [Development](#development)
  - [Tests and Checkstyle](#tests-and-checkstyle)
  - [CI](#ci)
  - [Release](#release)
  - [Mock data](#mock-data)
  - [Structure](#structure)
- [Further documentation](#further-documentation)
- [Data source and license](#data-source-and-license)

## Requirements

- Java 25. Gradle downloads it automatically if it is not installed (toolchain).
- Docker, for the DWD mock, the tests and the image.

## Running

| Command | Data source |
|---|---|
| `./gradlew bootRun` | Real DWD server: newest run for all of Europe, about 200 files and 190 MB per run |
| `./gradlew bootTestRun` | DWD mock, started by Testcontainers; no request to the DWD |

- The mock always serves the same old run. It is shown as if it had started in the current hour
  (`TimeShiftingRunStore`, test code only), so the API has data at any time.
- Until the first run is processed, the API answers `503`. The import is checked right after start
  and then every 15 minutes.
- Memory: about 210 MB per run for all of Europe, and two runs exist briefly while switching, so
  start with at least `-Xmx1g`.

## Docker image

The image only packages the JAR from `build/libs`, so always build the JAR first:

```sh
./gradlew bootJar
docker build -t enroute-backend .
docker run --rm -p 8080:8080 --memory=1536m enroute-backend
```

- Eclipse Temurin 25 (JRE), runs as the non-root user `app`.
- The JVM takes 75 % of the container's memory limit as heap, so give the container at least 1.5 GB.

## API

Base path `/weather-api/v1`; the contract is
[`weather-api.yaml`](src/main/resources/openapi/weather-api.yaml).

| Request | Description |
|---|---|
| `GET /availability` | Model run, available times, parameters and covered area |
| `GET /tiles/N47E007/times/2026-11-28T13Z` | One tile, one time |
| `GET /tiles/N47E007/times/2026-11-28T13Z..2026-11-28T19Z` | Range, every full hour, inclusive |
| `GET /tiles/N47E007/times/2026-11-28T13Z,2026-11-28T16Z` | List |

- Tiles are 1° × 1°, named after their south-west corner. Only tiles completely inside the covered
  area are served.
- Times are full hours in UTC: the current hour up to 6 hours ahead.

Other endpoints:

| URL | Content |
|---|---|
| `/actuator/health` | Always `UP`, shows the loaded model run |
| `/actuator/prometheus` | Metrics; no other actuator endpoints are exposed |
| `/swagger-ui.html` | Swagger UI for `weather-api.yaml`, can send requests ("Try it out") |
| `/openapi/weather-api.yaml` | The API contract itself |

## Configuration

`src/main/resources/application.yml`, prefix `weather`:

| Property | Default | Meaning |
|---|---|---|
| `dwd.base-url` | `https://opendata.dwd.de` | DWD server or mock |
| `dwd.model-path` | `/weather/nwp/v1/m/icon-eu/p` | Directory of the ICON-EU parameters on the server |
| `dwd.download-pause` | `500ms` | Pause before each download (fair use) |
| `importer.scheduler-enabled` | `true` | `false` turns the import off (e.g. for the CI smoke test) |
| `importer.check-interval` | `15m` | How often to look for a new run |
| `importer.last-step` | `12` | Forecast steps 0..n hours of a run are imported |
| `importer.work-dir` | system temp | Directory for raw files, deleted after processing |
| `api.lead-hours` | `6` | Hours after the current hour that can be requested |
| `area.south/west/north/east` | whole grid | Crop the model grid, e.g. to Germany for testing |

## Development

### Tests and Checkstyle

| Command | Runs |
|---|---|
| `./gradlew test` | Tests |
| `./gradlew check` | Tests and Checkstyle |

- Tests annotated with `@WithDwdMock` start the WireMock mock with Testcontainers (one container
  per test run). All other tests run without Docker.
- Checkstyle rules are in `config/checkstyle/checkstyle.xml`, matched to the existing code: e.g. no
  `*` imports, one sorted import block, at most 120 characters per line.
- `RegridderDwdComparisonTest` compares our regridding with the regular grid DWD published until
  November 2026. Its fixtures in `src/test/resources/regrid/` were extracted once from run
  2026-12-01 06 UTC (source: Deutscher Wetterdienst). DWD no longer publishes the regular grid, so
  they cannot be regenerated.

### CI

GitHub Actions ([`.github/workflows/ci.yml`](.github/workflows/ci.yml)) runs on every pull request,
every push to `main` and every version tag (`v1.2.3`):

1. `./gradlew check` ([`test.yml`](.github/workflows/test.yml), shared with the release). If it fails,
   the test and Checkstyle reports are attached to the run.
2. Only if it passes, and only for version tags or a manual start (Actions → CI → Run workflow, pick
   the branch): build the JAR and the image. A smoke test starts the amd64 image with the importer
   off and expects `/actuator/health` to be UP.
3. Push images for `linux/amd64` and `linux/arm64` under one tag to
   `ghcr.io/akaflieg-freiburg/enroute-backend`, for `main` and version tags only. Other branches are
   only built.

| Event | Image | Tags |
|---|---|---|
| Pull request, push to `main` | not built | – |
| Manual run on `main` | pushed | `main`, `sha-<commit>` |
| Manual run on another branch | built, not pushed | – |
| Tag `v1.2.3` (also from the release workflow) | pushed | `1.2.3`, `latest`, `sha-<commit>` |
| Pre-release tag `v1.3.0-rc.1` | pushed | `1.3.0-rc.1`, `sha-<commit>` (no `latest`) |

### Release

[`.github/workflows/release.yml`](.github/workflows/release.yml), started by hand: Actions → Release →
Run workflow, on `main`. [semantic-release](https://semantic-release.gitbook.io/) derives the version
from the [conventional commits](https://www.conventionalcommits.org/) since the last tag. Only if the
tests pass, it creates the tag and a GitHub Release with the notes, then starts `ci.yml` on the tag to
build the image.

- **Dry run** is ticked by default: it only shows the next version and the notes in the log.
- `feat:` → minor, `fix:`/`perf:` → patch, `!` or `BREAKING CHANGE` → major. Other types (`chore:`,
  `ci:`, `docs:` …) cause no release. With squash merges, the PR title is the commit message.
- Configuration: [`.releaserc.json`](.releaserc.json). The first release is `v1.0.0`.

### Mock data

`mock/dwd/` contains WireMock mappings, directory listings and GRIB2 files for one run (steps 0–6),
reduced to the native grid cells in Baden-Württemberg (7.5–10.5° E, 47.5–49.8° N). Source: Deutscher
Wetterdienst, ICON-EU run 2026-12-01 06 UTC. To recreate it from the newest DWD run:

```sh
./scripts/create-mock-data.sh
```

The script selects the cells with [CDO](https://code.mpimet.mpg.de/projects/cdo) inside a
temporary Docker container. `AREA` and `LAST_STEP` can be overridden by environment variables.

### Structure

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
| `config` | `WeatherProperties` (the `weather.*` settings), UTC `Clock` |
| `grid` | `DwdGrid` (DWD's triangle cells), `LatLonGrid` (the grid we serve), `SubGrid`, `Regridder`, tile IDs |

Adding a parameter (e.g. `ceiling`): add it to `ParameterName` and `GridPoint` in the YAML file, then
write a new `WeatherParameter` component.

## Further documentation

- [`docs/architecture.md`](docs/architecture.md): design decisions, storage format, memory, roadmap
- [`docs/dwd-data-model.md`](docs/dwd-data-model.md): how the DWD data is organised

## Data source and license

- Weather data: Deutscher Wetterdienst (DWD), ICON-EU. Free to use, including commercial use, with
  attribution. The API includes the attribution in every response.
- Code: GNU General Public License v3.0, see [`LICENSE`](LICENSE). The weather data itself is
  subject to the DWD terms above.
