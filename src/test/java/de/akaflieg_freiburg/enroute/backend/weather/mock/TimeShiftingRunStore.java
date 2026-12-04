package de.akaflieg_freiburg.enroute.backend.weather.mock;

import de.akaflieg_freiburg.enroute.backend.weather.store.CurrentRunStore;
import de.akaflieg_freiburg.enroute.backend.weather.store.EncodedFields;
import de.akaflieg_freiburg.enroute.backend.weather.store.InMemoryCurrentRunStore;
import de.akaflieg_freiburg.enroute.backend.weather.store.ModelRun;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Optional;
import java.util.TreeMap;

/**
 * Makes the DWD mock usable at any time: the mock always serves the same old run, so this store
 * returns it with all times moved, as if the run had started in the current hour. The values stay
 * those of the old run. Shifted on every read, so the run keeps moving along with the clock.
 */
public class TimeShiftingRunStore implements CurrentRunStore {

    private final CurrentRunStore realRun = new InMemoryCurrentRunStore();
    private final Clock clock;

    public TimeShiftingRunStore(Clock clock) {
        this.clock = clock;
    }

    @Override
    public Optional<ModelRun> currentRun() {
        return realRun.currentRun().map(this::startingInCurrentHour);
    }

    @Override
    public void publish(ModelRun run) {
        realRun.publish(run);
    }

    private ModelRun startingInCurrentHour(ModelRun run) {
        Duration shift = Duration.between(run.runTime(), clock.instant().truncatedTo(ChronoUnit.HOURS));
        var hours = new TreeMap<Instant, EncodedFields>();
        run.hours().forEach((validTime, fields) -> hours.put(validTime.plus(shift), fields));
        return new ModelRun(run.model(), run.runTime().plus(shift), run.grid(), hours);
    }
}
