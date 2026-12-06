package de.akaflieg_freiburg.enroute.backend.weather.service;

import static de.akaflieg_freiburg.enroute.backend.weather.service.ServiceTestSupport.PARAMETERS;
import static de.akaflieg_freiburg.enroute.backend.weather.service.ServiceTestSupport.run;
import static de.akaflieg_freiburg.enroute.backend.weather.service.ServiceTestSupport.snapshots;
import static org.assertj.core.api.Assertions.assertThat;

import de.akaflieg_freiburg.enroute.backend.weather.api.model.BoundingBox;
import de.akaflieg_freiburg.enroute.backend.weather.api.model.ParameterInfo;
import de.akaflieg_freiburg.enroute.backend.weather.api.model.ParameterName;
import de.akaflieg_freiburg.enroute.backend.weather.api.model.WeatherAvailability;
import de.akaflieg_freiburg.enroute.backend.weather.store.InMemoryCurrentRunStore;
import java.time.OffsetDateTime;
import org.junit.jupiter.api.Test;

class AvailabilityServiceTest {

    private final InMemoryCurrentRunStore store = new InMemoryCurrentRunStore();

    @Test
    void reportsRunTimesParametersAndCoverage() {
        store.publish(run(50));
        WeatherAvailability availability =
                new AvailabilityService(snapshots(store, "2026-10-25T09:42:00Z"), PARAMETERS).availability();

        assertThat(availability.getModelRun()).isEqualTo(OffsetDateTime.parse("2026-10-25T06:00:00Z"));
        assertThat(availability.getAvailableTimes().getFrom()).isEqualTo(OffsetDateTime.parse("2026-10-25T09:00:00Z"));
        assertThat(availability.getAvailableTimes().getTo()).isEqualTo(OffsetDateTime.parse("2026-10-25T15:00:00Z"));
        assertThat(availability.getAvailableParameters()).extracting(ParameterInfo::getName)
                .containsExactly(ParameterName.WIND, ParameterName.CLOUD_COVER);
        assertThat(availability.getAvailableParameters().get(0).getLevels()).hasSize(6);
        assertThat(availability.getAvailableParameters().get(1).getLevels()).isEmpty();
        assertThat(availability.getCoverage()).containsExactly(new BoundingBox(46.0, 6.0, 49.0, 10.0));
    }
}
