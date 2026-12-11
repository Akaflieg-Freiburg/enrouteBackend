package de.akaflieg_freiburg.enroute.backend.weather.service;

import de.akaflieg_freiburg.enroute.backend.weather.config.WeatherProperties;
import de.akaflieg_freiburg.enroute.backend.weather.store.CurrentRunStore;
import de.akaflieg_freiburg.enroute.backend.weather.store.ModelRun;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/** Creates the snapshot a request works on. */
@Component
@RequiredArgsConstructor
public class WeatherSnapshotProvider {

    private final CurrentRunStore store;
    private final Clock clock;
    private final WeatherProperties properties;

    /** @throws NoDataAvailableException if there is no run or it no longer covers the current hour */
    public WeatherSnapshot current() {
        ModelRun run = store.currentRun()
                .orElseThrow(() -> new NoDataAvailableException("No model run has been processed yet"));
        Instant currentHour = clock.instant().truncatedTo(ChronoUnit.HOURS);
        if (currentHour.isBefore(run.firstValidTime()) || currentHour.isAfter(run.lastValidTime())) {
            throw new NoDataAvailableException(
                    "The available model run does not cover the current hour " + currentHour
            );
        }
        Instant lastRequestableHour = currentHour.plus(Duration.ofHours(properties.api().leadHours()));
        return new WeatherSnapshot(
                run,
                currentHour,
                lastRequestableHour.isAfter(run.lastValidTime()) ? run.lastValidTime() : lastRequestableHour
        );
    }
}
