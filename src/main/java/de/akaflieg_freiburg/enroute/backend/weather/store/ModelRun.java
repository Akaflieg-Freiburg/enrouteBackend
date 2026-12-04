package de.akaflieg_freiburg.enroute.backend.weather.store;

import de.akaflieg_freiburg.enroute.backend.weather.grid.LatLonGrid;
import java.time.Duration;
import java.time.Instant;
import java.util.Collections;
import java.util.NavigableMap;
import java.util.TreeMap;

/**
 * A fully processed model run. Immutable once built, so it can be shared between threads.
 *
 * @param hours encoded fields per valid time; consecutive full hours
 */
public record ModelRun(String model, Instant runTime, LatLonGrid grid, NavigableMap<Instant, EncodedFields> hours) {

    public ModelRun {
        if (hours.isEmpty()) {
            throw new IllegalArgumentException("A model run needs at least one hour");
        }
        Instant expected = hours.firstKey();
        for (var hour : hours.entrySet()) {
            if (!hour.getKey().equals(expected)) {
                throw new IllegalArgumentException("Hours must be consecutive, missing " + expected);
            }
            for (var field : hour.getValue().byKey().entrySet()) {
                if (field.getValue().length != grid.size()) {
                    throw new IllegalArgumentException("Field " + field.getKey() + " does not match the grid size");
                }
            }
            expected = expected.plus(Duration.ofHours(1));
        }
        hours = Collections.unmodifiableNavigableMap(new TreeMap<>(hours));
    }

    public Instant firstValidTime() {
        return hours.firstKey();
    }

    public Instant lastValidTime() {
        return hours.lastKey();
    }
}
