# Architecture

## Design decisions

- **No database.** Each model run lives only in memory. After a restart the API answers `503` until
  the first run is processed.
- **Atomic swap.** A new run is built completely and then published through one reference
  (`AtomicReference` in `InMemoryCurrentRunStore`), so the API never reads a half-built run.
- **`CurrentRunStore` as the seam.** A variant with a database or memory-mapped files can replace
  `InMemoryCurrentRunStore` later without changing the API.
- **One `byte[]` per field.** One array over the whole grid per hour, parameter and level; no objects
  per grid point or tile. Tiles are cut out and turned into JSON only when requested.

## Storage format

One byte per value:

| Value | Stored as | Range |
|---|---|---|
| Wind direction | Direction / 10, rounded | 1–36 (36 = north), 0 = calm |
| Wind speed | Steps of 0.5 m/s | 0–255 (0–127.5 m/s) |
| Cloud cover low/medium/high | Oktas: `round(percent / 12.5)` | 0–8 |

Wind speed and direction are computed from U and V while importing (`WindEncoding`):

- `speed = sqrt(u² + v²)`
- `direction = (270 − atan2(v, u) · 180/π) mod 360`, rounded to tens, 0° → 360°
- Calm: the speed rounds to 0 steps (below 0.25 m/s); the direction is then 0, and `null` in the API.

## Memory

Per run for all of Europe: about 1.06 million grid points × 15 bytes × 13 hours (steps 0–12)
≈ **206 MB**. The 15 bytes are 12 for wind (6 levels × direction and speed) and 3 for cloud cover.
While switching to a new run, two runs exist briefly, so the heap needs at least `-Xmx1g`.

## Later, not part of the current version

- Database (PostgreSQL with Liquibase, e.g. table `tile_forecast` keyed by valid time and tile),
  Testcontainers for PostgreSQL
- More models (ICON-D2, ICON global, GFS), rain radar
- More parameters (temperature, ceiling, precipitation)
- Binary format for the app, ETag/caching
- Deployment to a server
- Display in the app
