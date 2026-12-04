package de.akaflieg_freiburg.enroute.backend.weather.web;

import de.akaflieg_freiburg.enroute.backend.weather.store.CurrentRunStore;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.health.contributor.Health;
import org.springframework.boot.health.contributor.HealthIndicator;
import org.springframework.stereotype.Component;

/** Always UP: missing data is reported by the API (503), it is no reason to restart the service. */
@Component("weatherData")
@RequiredArgsConstructor
public class WeatherDataHealthIndicator implements HealthIndicator {

    private final CurrentRunStore store;

    @Override
    public Health health() {
        return store.currentRun()
                .map(run -> Health.up().withDetail("modelRun", run.runTime().toString()).build())
                .orElseGet(() -> Health.up().withDetail("modelRun", "none").build());
    }
}
