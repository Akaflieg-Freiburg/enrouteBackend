package de.akaflieg_freiburg.enroute.backend.weather.grid;

/** Geographic extent in decimal degrees (WGS84), longitudes in -180..180. */
public record GeoBox(double south, double west, double north, double east) {

    public GeoBox {
        if (!(south < north) || !(west < east)) {
            throw new IllegalArgumentException("Invalid box: south=%s west=%s north=%s east=%s"
                    .formatted(south, west, north, east));
        }
    }
}
