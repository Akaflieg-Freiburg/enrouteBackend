package de.akaflieg_freiburg.enroute.backend.weather.dwd;

import java.time.Instant;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.Optional;
import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;

/**
 * One ICON variable on the DWD open data server, for example {@code U} on 850 hPa. Paths follow
 * the DWD pattern {@code <name>[/lvt1/100/lv1/<level in Pa>]/r/<run>/s/<step>.grib2}, relative to
 * the model's parameter directory.
 *
 * @param name          DWD short name, for example {@code U_10M}
 * @param pressureLevel pressure level in hPa, {@code null} for single-level variables
 */
public record DwdVariable(String name, @Nullable Integer pressureLevel) {

    /** Latitude and longitude of the DWD grid cell centres. Published for step 0 only. */
    public static final DwdVariable CELL_LATITUDE = singleLevel("CLAT");
    public static final DwdVariable CELL_LONGITUDE = singleLevel("CLON");

    private static final DateTimeFormatter RUN_FORMAT = DateTimeFormatter
            .ofPattern("yyyy-MM-dd'T'HH:mm")
            .withZone(ZoneOffset.UTC);
    /** GRIB2 level type 100: isobaric surface, level given in Pa. */
    private static final int ISOBARIC_LEVEL_TYPE = 100;

    public static DwdVariable singleLevel(String name) {
        return new DwdVariable(name, null);
    }

    public static DwdVariable pressureLevel(String name, int hPa) {
        return new DwdVariable(name, hPa);
    }

    /** Directory listing all runs of this variable. */
    public String runListingPath() {
        return pressureLevel == null
                ? name + "/r/"
                : "%s/lvt1/%d/lv1/%d/r/".formatted(name, ISOBARIC_LEVEL_TYPE, pressureLevel * 100);
    }

    /** Directory listing all step files of one run. */
    public String stepListingPath(Instant runTime) {
        return runListingPath() + RUN_FORMAT.format(runTime) + "/s/";
    }

    public String filePath(Instant runTime, int step) {
        return stepListingPath(runTime) + stepFileName(step);
    }

    public static String stepFileName(int step) {
        return "PT%03dH00M.grib2".formatted(step);
    }

    /** Parses a run directory name such as {@code 2026-12-01T06:00}. */
    public static Optional<Instant> parseRunDirectory(String name) {
        try {
            return Optional.of(RUN_FORMAT.parse(name, Instant::from));
        } catch (DateTimeParseException _) {
            return Optional.empty();
        }
    }

    @Override
    public @NonNull String toString() {
        return pressureLevel == null ? name : name + "@" + pressureLevel + "hPa";
    }
}
