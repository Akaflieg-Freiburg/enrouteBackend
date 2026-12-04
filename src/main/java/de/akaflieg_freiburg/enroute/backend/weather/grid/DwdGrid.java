package de.akaflieg_freiburg.enroute.backend.weather.grid;

/**
 * The grid DWD publishes ICON data on: a list of triangular cells, each known only by the
 * coordinates of its centre. The value at index {@code i} of a DWD field belongs to cell {@code i}.
 *
 * @param uuid identifies the cell layout; values can only be used with the grid of the same UUID
 */
public record DwdGrid(String uuid, float[] latitudes, float[] longitudes) {

    public DwdGrid {
        if (latitudes.length != longitudes.length || latitudes.length == 0) {
            throw new IllegalArgumentException(
                    "Need the same number of latitudes and longitudes, got " + latitudes.length + "/" + longitudes.length);
        }
    }

    public int size() {
        return latitudes.length;
    }

    /** Smallest box containing all cell centres. */
    public GeoBox bounds() {
        return new GeoBox(min(latitudes), min(longitudes), max(latitudes), max(longitudes));
    }

    private static float min(float[] values) {
        float min = Float.POSITIVE_INFINITY;
        for (float value : values) {
            min = Math.min(min, value);
        }
        return min;
    }

    private static float max(float[] values) {
        float max = Float.NEGATIVE_INFINITY;
        for (float value : values) {
            max = Math.max(max, value);
        }
        return max;
    }
}
