package de.akaflieg_freiburg.enroute.backend.weather.grid;

import java.util.regex.Pattern;

/** Tile of 1° × 1°, identified by its south-west corner, for example {@code N47E007}. */
public record TileId(int south, int west) {

    private static final Pattern FORMAT = Pattern.compile("([NS])(\\d{2})([EW])(\\d{3})");

    public TileId {
        if (south < -90 || south > 89 || west < -180 || west > 179) {
            throw new IllegalArgumentException("Tile corner out of range: " + south + "/" + west);
        }
    }

    /** Parses canonical IDs only, so {@code S00} and {@code W000} are rejected. */
    public static TileId parse(String text) {
        var matcher = FORMAT.matcher(text);
        if (!matcher.matches()) {
            throw new IllegalArgumentException("Malformed tile ID: " + text);
        }
        int lat = Integer.parseInt(matcher.group(2));
        int lon = Integer.parseInt(matcher.group(4));
        boolean south = matcher.group(1).equals("S");
        boolean west = matcher.group(3).equals("W");
        if ((south && lat == 0) || (west && lon == 0)) {
            throw new IllegalArgumentException("Non-canonical tile ID: " + text);
        }
        return new TileId(south ? -lat : lat, west ? -lon : lon);
    }

    public GeoBox box() {
        return new GeoBox(south, west, south + 1, west + 1);
    }

    @Override
    public String toString() {
        return "%s%02d%s%03d".formatted(
                south < 0 ? "S" : "N", Math.abs(south),
                west < 0 ? "W" : "E", Math.abs(west));
    }
}
