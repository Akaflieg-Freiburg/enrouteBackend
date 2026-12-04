package de.akaflieg_freiburg.enroute.backend.weather.service;

import de.akaflieg_freiburg.enroute.backend.weather.store.EncodedFields;
import de.akaflieg_freiburg.enroute.backend.weather.store.ModelRun;
import java.time.Instant;

/**
 * Taken once per request: the current run and the hours clients may request (from the current
 * hour to the last available one). All parts of a response refer to the same moment, even if the
 * hour changes or a new run arrives.
 */
public record WeatherSnapshot(ModelRun run, Instant firstAvailableHour, Instant lastAvailableHour) {

    public boolean isAvailable(Instant hour) {
        return !hour.isBefore(firstAvailableHour) && !hour.isAfter(lastAvailableHour);
    }

    /** Stored fields valid at {@code hour}, which must be available. */
    public EncodedFields fieldsAt(Instant hour) {
        if (!isAvailable(hour)) {
            throw new IllegalArgumentException("Hour " + hour + " is not available");
        }
        return run.hours().get(hour);
    }
}
