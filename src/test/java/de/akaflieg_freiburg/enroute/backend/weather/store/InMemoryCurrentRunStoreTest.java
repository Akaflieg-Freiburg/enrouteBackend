package de.akaflieg_freiburg.enroute.backend.weather.store;

import static org.assertj.core.api.Assertions.assertThat;

import de.akaflieg_freiburg.enroute.backend.weather.grid.LatLonGrid;
import java.time.Duration;
import java.time.Instant;
import java.util.Arrays;
import java.util.Map;
import java.util.TreeMap;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.Test;

class InMemoryCurrentRunStoreTest {

    private static final LatLonGrid GRID = new LatLonGrid(0, 0, 1, 1, 10, 10);
    private static final int HOURS = 13;

    private final InMemoryCurrentRunStore store = new InMemoryCurrentRunStore();

    @Test
    void isEmptyInitially() {
        assertThat(store.currentRun()).isEmpty();
    }

    @Test
    void publishReplacesRun() {
        ModelRun first = run(1);
        ModelRun second = run(2);

        store.publish(first);
        assertThat(store.currentRun()).containsSame(first);

        store.publish(second);
        assertThat(store.currentRun()).containsSame(second);
    }

    @Test
    void readersNeverSeeAHalfRun() throws InterruptedException {
        store.publish(run(0));
        var running = new AtomicBoolean(true);
        var failure = new AtomicReference<String>();

        Thread reader = Thread.ofPlatform().start(() -> {
            while (running.get() && failure.get() == null) {
                ModelRun run = store.currentRun().orElseThrow();
                byte marker = (byte) run.runTime().getEpochSecond();
                if (run.hours().size() != HOURS) {
                    failure.set("Run with " + run.hours().size() + " hours");
                }
                for (EncodedFields fields : run.hours().values()) {
                    for (byte value : fields.get("field")) {
                        if (value != marker) {
                            failure.set("Mixed run " + marker + "/" + value);
                        }
                    }
                }
            }
        });
        for (int i = 1; i <= 200; i++) {
            store.publish(run(i % 100));
        }
        running.set(false);
        reader.join();

        assertThat(failure.get()).isNull();
    }

    @Test
    void runIsImmutable() {
        var hours = new TreeMap<Instant, EncodedFields>();
        hours.put(Instant.EPOCH, field(new byte[GRID.size()]));
        ModelRun run = new ModelRun("test", Instant.EPOCH, GRID, hours);

        hours.put(Instant.EPOCH.plusSeconds(3600), field(new byte[GRID.size()]));

        assertThat(run.hours()).hasSize(1);
    }

    /** All values carry the run's marker, so a mix of two runs would be visible. */
    private static ModelRun run(int marker) {
        Instant runTime = Instant.ofEpochSecond(marker);
        var hours = new TreeMap<Instant, EncodedFields>();
        for (int hour = 0; hour < HOURS; hour++) {
            byte[] values = new byte[GRID.size()];
            Arrays.fill(values, (byte) marker);
            hours.put(runTime.plus(Duration.ofHours(hour)), field(values));
        }
        return new ModelRun("test", runTime, GRID, hours);
    }

    private static EncodedFields field(byte[] values) {
        return new EncodedFields(Map.of("field", values));
    }
}
