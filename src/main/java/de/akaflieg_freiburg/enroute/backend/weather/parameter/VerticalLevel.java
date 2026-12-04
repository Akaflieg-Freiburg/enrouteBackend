package de.akaflieg_freiburg.enroute.backend.weather.parameter;

import de.akaflieg_freiburg.enroute.backend.weather.api.model.Level;

/** Vertical level of a value, for example 10 m above ground or 850 hPa. */
public record VerticalLevel(Type type, int value) {

    public enum Type {
        HEIGHT_ABOVE_GROUND("m"),
        PRESSURE("hPa");

        private final String unit;

        Type(String unit) {
            this.unit = unit;
        }

        public String unit() {
            return unit;
        }
    }

    public static VerticalLevel heightAboveGround(int metres) {
        return new VerticalLevel(Type.HEIGHT_ABOVE_GROUND, metres);
    }

    public static VerticalLevel pressure(int hPa) {
        return new VerticalLevel(Type.PRESSURE, hPa);
    }

    /** Short unique key, for example {@code 850hPa}. */
    public String key() {
        return value + type.unit();
    }

    public Level toApi() {
        return new Level(Level.TypeEnum.fromValue(type.name()), (double) value, Level.UnitEnum.fromValue(type.unit()));
    }
}
