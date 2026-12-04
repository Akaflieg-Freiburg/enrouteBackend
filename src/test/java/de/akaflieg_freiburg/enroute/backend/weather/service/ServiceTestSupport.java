package de.akaflieg_freiburg.enroute.backend.weather.service;

import de.akaflieg_freiburg.enroute.backend.weather.TestRuns;
import de.akaflieg_freiburg.enroute.backend.weather.config.WeatherProperties;
import de.akaflieg_freiburg.enroute.backend.weather.parameter.CloudCoverParameter;
import de.akaflieg_freiburg.enroute.backend.weather.parameter.WeatherParameter;
import de.akaflieg_freiburg.enroute.backend.weather.parameter.WindParameter;
import de.akaflieg_freiburg.enroute.backend.weather.store.CurrentRunStore;
import de.akaflieg_freiburg.enroute.backend.weather.store.EncodedFields;
import de.akaflieg_freiburg.enroute.backend.weather.store.ModelRun;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.TreeMap;

/** Shared setup for the service tests: a run starting at {@link #RUN} and a fixed clock. */
final class ServiceTestSupport {

    static final Instant RUN = Instant.parse("2026-10-25T06:00:00Z");
    static final List<WeatherParameter> PARAMETERS = List.of(new WindParameter(), new CloudCoverParameter());

    private ServiceTestSupport() {
    }

    /** Lead time 6 h. */
    static WeatherSnapshotProvider snapshots(CurrentRunStore store, String now) {
        var properties = new WeatherProperties(
                new WeatherProperties.Dwd("http://localhost", "/grib", Duration.ZERO, Duration.ofSeconds(1)),
                new WeatherProperties.Import(false, Duration.ofMinutes(15), 12, null),
                new WeatherProperties.Api(6),
                null);
        Clock clock = Clock.fixed(Instant.parse(now), ZoneOffset.UTC);
        return new WeatherSnapshotProvider(store, clock, properties);
    }

    static ModelRun run(float rawValue) {
        return TestRuns.run(RUN, 12, PARAMETERS, rawValue);
    }

    /** u and v equal the step number at every point, so each step has its own wind speed. */
    static ModelRun stepMarkedRun() {
        var hours = new TreeMap<Instant, EncodedFields>();
        for (int step = 0; step <= 12; step++) {
            Instant validTime = RUN.plus(Duration.ofHours(step));
            hours.put(validTime, TestRuns.run(validTime, 0, List.of(new WindParameter()), step).hours().firstEntry().getValue());
        }
        return new ModelRun("ICON-EU", RUN, TestRuns.GRID, hours);
    }

    static double speedOfStep(int step) {
        return Math.round(Math.hypot(step, step) * 2) / 2.0;
    }
}
