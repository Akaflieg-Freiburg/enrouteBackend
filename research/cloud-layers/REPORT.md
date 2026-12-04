# Cloud layers from ICON open data: feasibility for "VFR on top"

Date: 2026-11-29. Data: ICON-EU run 2026-11-29 00 UTC, steps 0 and 6. All listings were checked on
opendata.dwd.de on that day. The PoC is in [`poc/`](poc/) and its raw output is in `poc/layers_*.txt`.

> Note (2026-12-01): DWD stopped the `icon-eu/grib/` paths and the regular grid used in this report after
> 2026-11-30. The same fields now exist under `weather/nwp/v1/m/icon-eu/p/` on the native grid; see
> [`docs/dwd-data-model.md`](../../docs/dwd-data-model.md). Sizes and level counts still apply.

**Short answer:** yes, it is feasible for all of Europe with ICON-EU. CLC and HHL are both available
on the regular grid, and 30–32 model levels cover the ground up to FL200. The download is the main cost:
about 250 MB and 416 files per run for steps 0–12, roughly 1.3× the current import.

## 1. Availability and file patterns

| Model | CLC (model levels) | HHL | Grid |
|---|---|---|---|
| ICON-EU | `icon-eu/grib/HH/clc/icon-eu_europe_regular-lat-lon_model-level_<YYYYMMDDHH>_<SSS>_<LEVEL>_CLC.grib2.bz2`, levels 1–74, steps 0–120 (93 steps) | `icon-eu/grib/HH/hhl/icon-eu_europe_regular-lat-lon_time-invariant_<YYYYMMDDHH>_<LEVEL>_HHL.grib2.bz2`, levels 1–75 | regular 0.0625°, same as the current import |
| ICON-D2 | `icon-d2/grib/HH/clc/icon-d2_germany_regular-lat-lon_model-level_<run>_<SSS>_<LEVEL>_clc.grib2.bz2`, levels 1–65, steps 0–48 (also `icosahedral`) | `icon-d2/grib/HH/hhl/icon-d2_germany_regular-lat-lon_time-invariant_<run>_000_<LEVEL>_hhl.grib2.bz2`, levels 1–66 | Germany only, ~2.2 km |
| ICON global | `icon/grib/HH/clc/icon_global_icosahedral_model-level_<run>_<SSS>_<LEVEL>_CLC.grib2.bz2` | `icon_global_icosahedral_time-invariant_<run>_<LEVEL>_HHL.grib2.bz2`, levels 1–121 | **icosahedral only**, would need remapping |

Notes:
- The ICON-EU `clc/` directory also holds `pressure-level` CLC files (20 levels, 50–1000 hPa) under the same name pattern, so the importer must match `model-level` explicitly.
- HHL is published with every run, even though it only changes with the model orography.
- The definitions come from the DWD ICON database reference (`icon_database_main.pdf`, section 6.1):
  - **CEILING** is the "height above MSL where the large scale cloud coverage (… without the convective contribution) first exceeds 50 % when starting from ground".
  - **HBAS_CON/HTOP_CON** are heights above MSL and are set to **−500 m** where there is no convection.

## 2. Levels from the ground to FL200

HHL holds half-level heights (m AMSL, level 75 is the surface). Full level *k* lies between HHL *k+1* and HHL *k*.

Freiburg (48.0 N, 7.8125 E, ground 247 m), thickness per level:

| Levels | Height range (m AMSL) | Thickness |
|---|---|---|
| 74–70 | 247–544 | 20 → 93 m |
| 69–60 | 544–2139 | 107 → 209 m |
| 59–52 | 2139–4166 | 219 → 288 m |
| 51–45 | 4166–6209 | ~291–293 m |
| 44–43 | 6209–6797 | 294 m |

- **30 levels (45–74)** reach FL200 (6096 m) at Freiburg and at every point of the European grid. Each point has 27–30 levels below FL200; the Alps have fewer.
- I recommend **levels 43–74 (32 levels)** as the margin for the difference between pressure altitude and geometric height (see pitfalls).
- Resolution above ~4 km is about 290 m (roughly 1000 ft), so a layer top is only known to ±150 m there.

## 3. Download volume per run (ICON-EU, steps 0–12)

Sizes were taken from the DWD listing of run 2026112900.

| What | Files | Size |
|---|---|---|
| CLC levels 45–74 | 390 | 232 MB |
| CLC levels 43–74 (recommended) | 416 | 246 MB |
| HHL levels 43–75 (once, not per run) | 33 | ~24 MB |
| For comparison: the whole current import (15 variables × 13 steps, measured 2026-12-01) | 195 | ~187 MB |

One step is about 19 MB and 32 files. With the current 0.5 s pause, the pause alone adds about 3.5 min per run.

ICON-D2 for comparison: levels 33–65, steps 0–12, 429 files, 123 MB (Germany only).

## 4. PoC: tile N47E007, steps 0 and 6

Method:
- The PoC reads every field with NetCDF-Java 5.11 and the same libraries as the app (`poc/Grib.java`). Reading worked without problems.
- A layer is a run of consecutive levels with CLC > 50 % below FL200. Its base and top are the HHL edges, and its cover is the maximum CLC in the layer.
- An interpolated base is computed between level mid heights.
- The comparison covers all 289 grid points of the tile (17 × 17).

| | Step 0 | Step 6 |
|---|---|---|
| Points with ≥ 1 layer below FL200 | 97 | 78 |
| Layer count (0 / 1 / 2 / 3 / >3) | 192 / 90 / 5 / 2 / 0 | 211 / 78 / 0 / 0 / 0 |
| Gaps < 150 m between layers | 4 | 0 |
| CEILING < FL200 | 108 | 93 |
| Both a layer and CEILING | 96 | 74 |
| Base vs CEILING: median \|diff\| | **62 m** | **187 m** |
| Base vs CEILING: p75 / p90 \|diff\| | 621 / 2214 m | 573 / 1545 m |
| CEILING only, no layer | 12 | 19 |
| Layer only, no CEILING | 1 | 4 |
| HTOP_CON > 0 (of those below FL200) | 19 (0) | 50 (19) |
| Layer top within 100 m of HTOP_CON | 2 | 2 |

Examples (step 0):

```
47.0000N 7.0000E gnd 507 | CEILING 593 | layers: [629-1008 m, 100%]
47.2500N 8.0000E gnd 579 | CEILING 726 | layers: [769-952 m, 78%]
48.0000N 7.5000E gnd 196 | CEILING 3868 | HBAS/HTOP_CON 5893/6188 | layers: [5891-6187 m, 53%]
```

Interpretation:
- **Bases agree well with CEILING where the cloud is clearly > 50 %**: half the points are within 62–187 m, which is less than one level.
- **The large differences and the "CEILING only" points are cloud edges.** At these points the column maximum is 44–49 % CLC, just below the threshold. Their CEILING values lie between the neighbouring cloud bases (~500 m) and the "no ceiling" values (7–17 km), for example 3939 or 4568 m with no cloud at that height. Because of these intermediate values, I assume CEILING was interpolated from the native grid to the regular grid. In that case the regular-grid CEILING is unreliable at cloud edges, while CLC per level stays consistent.
- **CEILING has no missing value.** "No ceiling" is a large height (7–17 km in the sample), so it must be read as "CEILING > FL200 = none".
- **Convective clouds are mostly not visible as layers.** Convective CLC rarely exceeds 50 %. Only 2 points have a layer top at HTOP_CON, and HTOP_CON was up to 8 km at points with a low stratus layer. Where convective clouds show up at all, base and top match HBAS/HTOP_CON exactly, for example 5891–6187 vs 5893/6188.
- In November and for this tile, the sample never had more than 3 layers. With 1–2 runs this proves little: summer and frontal situations still need to be checked.

## 5. Verdict

**Feasible for all of Europe with ICON-EU**, as a separate parameter `cloudLayers` with up to 3 layers (base, top, oktas). It fits the existing import pipeline: same grid, same decoder, same file pattern with an extra level.

Estimated cost:
- **Download:** about 250 MB per run, 1.3× the current import, which more than doubles the total. Every 3 h that is ~2 GB/day extra. Since DWD runs are every 3 h, we should consider importing only every 2nd run, or only steps 0–6 (~130 MB).
- **CPU:** decoding took ~0.5 s per file in the PoC (62 HHL files in 34 s with bz2), so ~3–4 min per run.
- **Memory:** heights in 100 ft steps up to FL200 fit in 1 byte. 3 layers × (base, top, cover) = 9 bytes per point, which is ~8 MB per hour or ~105 MB for 13 h on top of the current ~175 MB. During the import, process level by level to avoid holding 32 float fields per step (~116 MB).

Pitfalls:
1. **The threshold is sharp.** Many cloud-edge points sit at 44–49 %, so layers flicker between runs and steps. We should also deliver the layer cover (oktas) or the maximum CLC, and possibly use a lower "scattered" threshold.
2. **FL200 is a pressure altitude, while HHL is geometric (AMSL).** The difference is up to several hundred metres. Use the margin of levels 43–74, or add model-level `P` (another ~19 MB per step) for an exact cut.
3. **Coarse vertical resolution aloft (~290 m).** The layer top is ±150 m, so the safety margin for "on top" should be at least one level.
4. **Convection (CB/TCU) is not in the layers.** HTOP_CON/HBAS_CON (2 small files per step, −500 = none) must be delivered in addition, or "on top" may hide embedded convection.
5. **Gaps of one level (< 150 m)** between layers should be merged, otherwise one layer splits into two.
6. **Layers with base at the surface** (fog, low stratus in valleys) need their own flag ("base = ground").
7. **More than 3 layers:** keep the lowest 3 after merging gaps, and mark the result as truncated.
8. **Model cloud cover ≠ observed layer.** CLC is the fraction of a ~6.5 km cell. Like the rest of the API, this is guidance, not an official product.

Alternatives, if the cost is too high:
- **Cheap: single-level fields only.** CEILING (the lowest base > 50 %) plus CLCL/CLCM/CLCH plus HBAS_CON/HTOP_CON give "ceiling + rough layer classes + convection" with ~5 files per step. "VFR on top" is then only approximate, because there is no top for stratiform clouds.
- **Pressure-level CLC** (`pressure-level`, 1000…400 hPa, 13 levels, ~7 MB per step) is cheaper, but the spacing 700→600→500 hPa is ~1.2 km. That is too coarse for tops.
- **ICON-D2** gives a finer grid (2.2 km, 65 levels) for about half the volume, but covers only Germany and its surroundings. It could be an optional high-resolution source later.

## Reproducing

The downloaded data is not in the repository. To reproduce:
- Download HHL levels 14–75 and CLC levels 43–74 plus CEILING, HTOP_CON, HBAS_CON, CLCL/M/H/T for steps 000/006 from `icon-eu/grib/00/` of a current run (0.5 s pause).
- Then run (Java 25, classpath = the app's runtime classpath):

```sh
java -cp "$CP" poc/HhlStats.java <hhlDir>
java -cp "$CP" poc/Layers.java <hhlDir> <clcDir> <singleLevelDir> 000
```
