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
                    "Need the same number of latitudes and longitudes, got "
                            + latitudes.length + "/" + longitudes.length
            );
        }
    }

    public int size() {
        return latitudes.length;
    }

    /** Smallest box containing all cell centres. */
    public GeoBox bounds() {
        return new GeoBox(FloatArrays.min(latitudes), FloatArrays.min(longitudes),
                FloatArrays.max(latitudes), FloatArrays.max(longitudes));
    }
}
