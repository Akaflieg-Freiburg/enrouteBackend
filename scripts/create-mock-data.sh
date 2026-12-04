#!/usr/bin/env bash
# Creates the DWD mock data in mock/dwd/: downloads the newest ICON-EU run (native grid), keeps
# only the cells in a small area (cdo in Docker, development only), and writes listings and
# WireMock mappings that imitate the DWD server.
#
# Environment (optional):
#   AREA       west,east,south,north in degrees   (default 7.5,10.5,47.5,49.8 – Baden-Württemberg)
#   LAST_STEP  forecast steps 0..LAST_STEP       (default 6)
set -euo pipefail

AREA="${AREA:-7.5,10.5,47.5,49.8}"
LAST_STEP="${LAST_STEP:-6}"
DWD="https://opendata.dwd.de"
MODEL_PATH="/weather/nwp/v1/m/icon-eu/p"
CDO_IMAGE="debian:stable-slim"

ROOT="$(cd "$(dirname "$0")/.." && pwd)"
OUT="$ROOT/mock/dwd"
WORK="$(mktemp -d)"
trap 'rm -rf "$WORK"' EXIT

# NAME[:pressure level in hPa] – must match the parameters in the code.
VARIABLES=(
  U_10M V_10M
  U:925 V:925 U:850 V:850 U:700 V:700 U:600 V:600 U:500 V:500
  CLCL CLCM CLCH
)
# Cell coordinates, published for step 0 only.
COORDINATES=(CLAT CLON)

variable_dir() { # NAME[:level] -> path below MODEL_PATH
  IFS=: read -r name level <<<"$1"
  if [[ -n "${level:-}" ]]; then echo "$name/lvt1/100/lv1/$((level * 100))"; else echo "$name"; fi
}
step_file() { printf 'PT%03dH00M.grib2' "$1"; }
local_name() { echo "$1" | tr ':/' '__'; } # file name for the work directory

echo "Looking for the newest run with steps 0..$LAST_STEP ..."
RUN=""
for run in $(curl -sf "$DWD$MODEL_PATH/CLCH/r/" | grep -oE 'href="[0-9]{4}-[^"]+/"' | cut -d'"' -f2 | sed 's/%3A/:/; s#/$##' | sort -r); do
  if curl -sf "$DWD$MODEL_PATH/CLCH/r/$run/s/" | grep -q "$(step_file "$LAST_STEP")"; then
    RUN="$run"
    break
  fi
done
[[ -z "$RUN" ]] && { echo "No suitable run found" >&2; exit 1; }
echo "Using run $RUN"

download() { # variable step
  local dir; dir=$(variable_dir "$1")
  echo "Downloading $dir step $2"
  curl -sf -o "$WORK/raw/$(local_name "$1")_$2.grib2" "$DWD$MODEL_PATH/$dir/r/$RUN/s/$(step_file "$2")"
  sleep 0.5 # fair use
}
mkdir -p "$WORK/raw" "$WORK/cut"
for variable in "${COORDINATES[@]}"; do download "$variable" 0; done
for variable in "${VARIABLES[@]}"; do
  for step in $(seq 0 "$LAST_STEP"); do download "$variable" "$step"; done
done

echo "Keeping cells with centres in $AREA (west,east,south,north) ..."
docker run --rm -v "$WORK:/work" "$CDO_IMAGE" bash -euc "
  apt-get update -qq && apt-get install -y -qq cdo >/dev/null
  cd /work/raw
  IFS=, read -r west east south north <<<'$AREA'
  # 1-based indexes of the cells inside the area, from the cell centre coordinates
  cdo -s outputf,%.6f,1 CLAT_0.grib2 > /tmp/lat
  cdo -s outputf,%.6f,1 CLON_0.grib2 > /tmp/lon
  cells=\$(paste -d' ' /tmp/lat /tmp/lon | awk -v w=\$west -v e=\$east -v s=\$south -v n=\$north \
    '\$1 >= s && \$1 <= n && \$2 >= w && \$2 <= e { printf \"%s%d\", sep, NR; sep = \",\" }')
  for f in *.grib2; do
    cdo -s selgridcell,\$cells \"\$f\" \"/work/cut/\$f\"
  done
  echo \"\$(tr ',' '\n' <<<\"\$cells\" | wc -l) cells per field\"
  chown -R $(id -u):$(id -g) /work/cut
"

echo "Writing mock data to $OUT ..."
rm -rf "$OUT/__files" "$OUT/mappings"
mkdir -p "$OUT/mappings" "$OUT/__files/listings"

listing() { # url-path entries... -> HTML like the DWD server
  local path=$1; shift
  echo "<html>"
  echo "<head><title>Index of $path</title></head>"
  echo "<body>"
  echo "<h1>Index of $path</h1><hr><pre><a href=\"../\">../</a>"
  for entry in "$@"; do echo "<a href=\"${entry//:/%3A}\">$entry</a> 01-Jan-2000 00:00:00 -"; done
  echo "</pre><hr></body>"
  echo "</html>"
}
serve_listing() { # url-path id entries...
  local path=$1 id=$2; shift 2
  listing "$path" "$@" >"$OUT/__files/listings/$id.html"
  cat >"$OUT/mappings/listing-$id.json" <<JSON
{
  "request": { "method": "GET", "url": "$path" },
  "response": {
    "status": 200,
    "headers": { "Content-Type": "text/html" },
    "bodyFileName": "listings/$id.html"
  }
}
JSON
}

for variable in "${COORDINATES[@]}" "${VARIABLES[@]}"; do
  dir=$(variable_dir "$variable")
  id=$(local_name "$variable")
  [[ " ${COORDINATES[*]} " == *" $variable "* ]] && last=0 || last=$LAST_STEP
  target="$OUT/__files$MODEL_PATH/$dir/r/$RUN/s"
  mkdir -p "$target"
  steps=()
  for step in $(seq 0 "$last"); do
    cp "$WORK/cut/${id}_$step.grib2" "$target/$(step_file "$step")"
    steps+=("$(step_file "$step")")
  done
  serve_listing "$MODEL_PATH/$dir/r/" "$id-runs" "$RUN/"
  serve_listing "$MODEL_PATH/$dir/r/$RUN/s/" "$id-steps" "${steps[@]}"
done
echo "Done: run $RUN, $(find "$OUT/__files$MODEL_PATH" -name '*.grib2' | wc -l | tr -d ' ') files, $(du -sh "$OUT" | cut -f1)"
