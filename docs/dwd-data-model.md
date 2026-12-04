# DWD open data: how the ICON data is organised

This page describes the parts of the DWD open-data server that the backend uses. The details were
checked against the live server on 2026-12-01. The authoritative references are:
- the DWD [ICON database reference](https://www.dwd.de/DWD/forschung/nwv/fepub/icon_database_main.pdf)
- the [Open Data news](https://www.dwd.de/DE/leistungen/opendata/neuigkeiten/opendata_september2026_1.html) about the path structure used since September 2026

## Models

| Model | Area | Native grid | Vertical levels |
|---|---|---|---|
| `icon` (global) | world | triangles, ~13 km | 120 (121 half levels) |
| `icon-eu` | Europe | triangles, ~6.5 km, 768,608 cells | 74 (75 half levels) |
| `icon-d2` | Germany and surroundings | triangles, ~2.2 km | 65 (66 half levels) |

The backend uses **ICON-EU**.

## Native grid and regridding

**Native grid:**
- The model computes on **triangles** (an icosahedral grid), not on a lat/lon raster.
- A field is a plain list of values, one per triangle ("cell"), without coordinates. In the code this grid is `DwdGrid`, a field on it `DwdField`.
- The coordinates of the cell centres are published as separate fields: **`CLAT`** (latitude) and **`CLON`** (longitude). The value at index *i* belongs to the cell centred at (`CLAT[i]`, `CLON[i]`).

**Since December 2026 DWD only publishes the native grid:**
- Until 30 November 2026, DWD also published ICON-EU on a regular 0.0625° lat/lon grid.
- The backend now converts the native grid itself (`grid.Regridder`). Every point of its regular 0.0625° grid (`LatLonGrid`) takes the value of the **nearest cell centre**.
- **Grid extent:** the largest grid that lies completely inside the model area. A point counts as inside if a cell centre is no farther away than the largest distance between neighbouring centres.
- For the run of 2026-12-01 this is 25.0625–71.375° N, 25.125° W–63.6875° E (742 × 1422 points).

**Identifying the layout:**
- The cell layout is identified by the GRIB2 grid UUID (and the grid number, 62 for ICON-EU since October 2026).
- `CLAT`/`CLON` and all fields of a run must have the same UUID. The importer checks this.

**Comparison with DWD's former regular grid** (same run, area around Freiburg, `RegridderDwdComparisonTest`):
- 10 m wind: the median difference is below 0.1 m/s.
- Low cloud cover: 75 % of points give the same okta and 96 % are at most one okta apart. Larger differences occur at cloud edges.

## Runs and forecast steps

- A **run** is one model calculation, named by its start time (UTC).
- In the listings, ICON-EU runs start every 3 hours. The backend does not rely on this: it takes the runs from the listing.
- A **step** is the forecast hour relative to the run start. The valid time is the run time plus the step.

Steps as of 2026-12-01:

| Runs | Steps |
|---|---|
| 00, 06, 12, 18 UTC | hourly 0–120 |
| 03, 09, 15, 21 UTC | hourly 0–51 |

Publishing:
- Files appear gradually, starting about 2 h 40 min after the run start.
- A run counts as complete for the backend when all needed variables have steps 0..`last-step`, plus `CLAT`/`CLON` for step 0. `RunFinder` checks this.
- The server keeps only the last few runs (about one day). There is no archive.

## Paths

```
https://opendata.dwd.de/weather/nwp/v1/m/<model>/p/<PARAM>[/lvt1/<level type>/lv1/<level>]/r/<run>/s/<step>.grib2
```

| Part | Example | Meaning |
|---|---|---|
| `<PARAM>` | `U_10M`, `CLCH` | DWD short name, upper case |
| `lvt1/<level type>/lv1/<level>` | `lvt1/100/lv1/85000` | only for variables with several levels; level type 100 = pressure level, level in **Pa** |
| `r/<run>` | `r/2026-12-01T06:00` | run start, ISO 8601 (listed as `2026-12-01T06%3A00`) |
| `s/<step>.grib2` | `s/PT003H00M.grib2` | forecast step as ISO 8601 duration |

Examples:
- `…/p/U_10M/r/2026-12-01T06:00/s/PT003H00M.grib2`: 10 m wind (u), step 3
- `…/p/U/lvt1/100/lv1/85000/r/2026-12-01T06:00/s/PT003H00M.grib2`: wind (u) at 850 hPa
- `…/p/CLAT/r/2026-12-01T06:00/s/PT000H00M.grib2`: cell latitudes (step 0 only)

The directories are plain Apache-style HTML listings, and there is no API. The backend reads:
1. `…/p/<PARAM>/r/` to find the runs.
2. `…/r/<run>/s/` to check which steps are complete.

## File format

- Every file is one **uncompressed GRIB2** message (no bz2 anymore) containing **exactly one field**: one variable, one level and one valid time.
- The data inside the GRIB2 message is **CCSDS (AEC) compressed**. NetCDF-Java needs the native libaec library for it, which the backend gets as `edu.ucar:libaec-native`.
- The grid is GRIB2 template 101 ("unstructured grid"). NetCDF-Java cannot open it as a grid (`GridDataset`), but it reads it as a plain variable with one dimension (cells). `GribDecoder` reads:
  - the values,
  - the grid UUID (attribute `uuid` of `GdsUnstructured_Projection`),
  - and run and valid time (`reftime`, `time`).

## Vertical coordinate

- **Model levels** are counted from the top (level 1 ≈ 22 km) down to the ground (ICON-EU level 74). They follow the terrain near the ground and become flat higher up.
- **Half levels** are the boundaries between model levels. Full level *k* lies between half level *k+1* (below) and half level *k* (above), and half level 75 is the ground.
- **HHL** gives the geometric height of each half level in m above MSL.
- Model levels are thin near the ground and thicker higher up. For example, near Freiburg:

  | Height (m AMSL) | Level thickness |
  |---|---|
  | 250 | 20 m |
  | 2 km | 200 m |
  | above 4 km | ~290 m |

- **Pressure levels** are interpolated from model levels.
- **Single-level fields** are either at a fixed height (for example `U_10M` at 10 m above ground) or a column value (for example `CLCL`, `CEILING`).

## Variables used or examined

| Variable | Levels | Meaning | Unit / special values |
|---|---|---|---|
| `CLAT`, `CLON` | single, step 0 | latitude and longitude of the cell centres | degrees |
| `U_10M`, `V_10M` | single | wind components 10 m above ground | m/s |
| `U`, `V` | pressure, model | wind components (eastward, northward) | m/s |
| `CLCL`, `CLCM`, `CLCH` | single | low (ground–800 hPa), medium (800–400 hPa) and high (above 400 hPa) cloud cover | % |
| `CLC` | model, pressure | cloud cover per level (fraction of the cell) | % |
| `HHL` | model | height of half levels | m AMSL |
| `CEILING` | single | lowest height where non-convective cloud cover exceeds 50 % | m AMSL; **no missing value**, "no ceiling" is a very large height (7–17 km observed) |
| `HBAS_CON`, `HTOP_CON` | single | base and top of convective clouds | m AMSL; **−500** = no convection |

All of these are instantaneous values at the valid time.

## Usage rules

- **License:** the data is free to use, including commercially, with the attribution "Deutscher Wetterdienst". The API includes the attribution in every response.
- **Fair use:** there are no published rate limits. The backend pauses between downloads (`weather.dwd.download-pause`) and identifies itself with the User-Agent `enroute-backend`.
- **Changes** are announced in the [Open Data newsletter (RSS)](https://www.dwd.de/SiteGlobals/Functions/RSSFeed/DE/opendata/opendata_lsb.xml).
