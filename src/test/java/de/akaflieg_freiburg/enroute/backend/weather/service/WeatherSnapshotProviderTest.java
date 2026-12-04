package de.akaflieg_freiburg.enroute.backend.weather.service;

import static de.akaflieg_freiburg.enroute.backend.weather.service.ServiceTestSupport.run;
import static de.akaflieg_freiburg.enroute.backend.weather.service.ServiceTestSupport.snapshots;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import de.akaflieg_freiburg.enroute.backend.weather.store.InMemoryCurrentRunStore;
import org.junit.jupiter.api.Test;

class WeatherSnapshotProviderTest {

    private final InMemoryCurrentRunStore store = new InMemoryCurrentRunStore();

    @Test
    void currentHourAndLeadHoursAreAvailable() {
        store.publish(run(50));
        WeatherSnapshot snapshot = snapshots(store, "2026-10-25T09:42:00Z").current();

        assertThat(snapshot.firstAvailableHour()).isEqualTo("2026-10-25T09:00:00Z");
        assertThat(snapshot.lastAvailableHour()).isEqualTo("2026-10-25T15:00:00Z");
        assertThat(snapshot.run().runTime()).isEqualTo("2026-10-25T06:00:00Z");
    }

    @Test
    void availableTimesShrinkAtEndOfRun() {
        store.publish(run(50));
        WeatherSnapshot snapshot = snapshots(store, "2026-10-25T16:10:00Z").current();

        assertThat(snapshot.firstAvailableHour()).isEqualTo("2026-10-25T16:00:00Z");
        assertThat(snapshot.lastAvailableHour()).isEqualTo("2026-10-25T18:00:00Z");
    }

    @Test
    void noDataBeforeFirstRun() {
        assertThatThrownBy(() -> snapshots(store, "2026-10-25T09:00:00Z").current())
                .isInstanceOf(NoDataAvailableException.class);
    }

    @Test
    void noDataWhenRunNoLongerCoversCurrentHour() {
        store.publish(run(50));

        assertThatThrownBy(() -> snapshots(store, "2026-10-25T19:00:00Z").current())
                .isInstanceOf(NoDataAvailableException.class);
    }
}
