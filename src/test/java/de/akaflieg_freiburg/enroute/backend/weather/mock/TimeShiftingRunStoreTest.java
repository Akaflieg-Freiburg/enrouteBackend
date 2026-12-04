package de.akaflieg_freiburg.enroute.backend.weather.mock;

import static org.assertj.core.api.Assertions.assertThat;

import de.akaflieg_freiburg.enroute.backend.weather.TestRuns;
import de.akaflieg_freiburg.enroute.backend.weather.parameter.WindParameter;
import de.akaflieg_freiburg.enroute.backend.weather.store.ModelRun;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import org.junit.jupiter.api.Test;

class TimeShiftingRunStoreTest {

    private static final ModelRun OLD_RUN =
            TestRuns.run(Instant.parse("2026-12-01T06:00:00Z"), 6, List.of(new WindParameter()), 5);

    @Test
    void oldRunAppearsToStartInCurrentHour() {
        var store = new TimeShiftingRunStore(Clock.fixed(Instant.parse("2026-12-04T14:37:00Z"), ZoneOffset.UTC));
        store.publish(OLD_RUN);

        ModelRun shifted = store.currentRun().orElseThrow();

        assertThat(shifted.runTime()).isEqualTo("2026-12-04T14:00:00Z");
        assertThat(shifted.firstValidTime()).isEqualTo("2026-12-04T14:00:00Z");
        assertThat(shifted.lastValidTime()).isEqualTo("2026-12-04T20:00:00Z");
        // 16:00 is step 2 of the old run; its values are reused, not copied.
        assertThat(shifted.hours().get(Instant.parse("2026-12-04T16:00:00Z")))
                .isSameAs(OLD_RUN.hours().get(Instant.parse("2026-12-01T08:00:00Z")));
    }

    @Test
    void isEmptyBeforeFirstRun() {
        assertThat(new TimeShiftingRunStore(Clock.systemUTC()).currentRun()).isEmpty();
    }
}
