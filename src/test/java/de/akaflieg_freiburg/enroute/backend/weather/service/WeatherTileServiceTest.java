package de.akaflieg_freiburg.enroute.backend.weather.service;

import static de.akaflieg_freiburg.enroute.backend.weather.service.ServiceTestSupport.PARAMETERS;
import static de.akaflieg_freiburg.enroute.backend.weather.service.ServiceTestSupport.run;
import static de.akaflieg_freiburg.enroute.backend.weather.service.ServiceTestSupport.snapshots;
import static de.akaflieg_freiburg.enroute.backend.weather.service.ServiceTestSupport.speedOfStep;
import static de.akaflieg_freiburg.enroute.backend.weather.service.ServiceTestSupport.stepMarkedRun;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import de.akaflieg_freiburg.enroute.backend.weather.api.model.ParameterName;
import de.akaflieg_freiburg.enroute.backend.weather.api.model.TileTimeSlice;
import de.akaflieg_freiburg.enroute.backend.weather.api.model.WeatherTile;
import de.akaflieg_freiburg.enroute.backend.weather.store.InMemoryCurrentRunStore;
import java.time.OffsetDateTime;
import java.util.List;
import org.junit.jupiter.api.Test;

class WeatherTileServiceTest {

    private final InMemoryCurrentRunStore store = new InMemoryCurrentRunStore();

    @Test
    void mapsRequestedTimesToSteps() {
        store.publish(stepMarkedRun());
        WeatherTile tile = service("2026-10-25T09:42:00Z")
                .tile("N47E007", "2026-10-25T09Z,2026-10-25T12Z", List.of(ParameterName.WIND));

        assertThat(tile.getTimeSlices()).extracting(TileTimeSlice::getValidTime)
                .containsExactly(OffsetDateTime.parse("2026-10-25T09:00:00Z"), OffsetDateTime.parse("2026-10-25T12:00:00Z"));
        assertThat(speedAt(tile, 0)).isEqualTo(speedOfStep(3));
        assertThat(speedAt(tile, 1)).isEqualTo(speedOfStep(6));
    }

    @Test
    void timeOutsideAvailableRangeIsNotFound() {
        store.publish(run(50));
        var service = service("2026-10-25T09:42:00Z");

        assertThatThrownBy(() -> service.tile("N47E007", "2026-10-25T08Z", null))
                .isInstanceOf(NotFoundException.class);
        assertThatThrownBy(() -> service.tile("N47E007", "2026-10-25T09Z..2026-10-25T16Z", null))
                .isInstanceOf(NotFoundException.class);
    }

    @Test
    void tileOutsideCoverageIsNotFound() {
        store.publish(run(50));

        assertThatThrownBy(() -> service("2026-10-25T09:42:00Z").tile("N52E013", "2026-10-25T09Z", null))
                .isInstanceOf(NotFoundException.class);
    }

    @Test
    void invalidRequestIsCheckedBeforeData() {
        assertThatThrownBy(() -> service("2026-10-25T09:00:00Z").tile("X47E007", "2026-10-25T09Z", null))
                .isInstanceOf(InvalidRequestException.class);
    }

    @Test
    void returnsOnlyRequestedParameters() {
        store.publish(run(50));
        var point = service("2026-10-25T09:00:00Z")
                .tile("N47E007", "2026-10-25T09Z", List.of(ParameterName.CLOUD_COVER))
                .getTimeSlices().getFirst().getGridPoints().getFirst();

        assertThat(point.getWind()).isNull();
        assertThat(point.getCloudCover().getLow()).isEqualTo(4);
    }

    @Test
    void gridPointsFromSouthWestToNorthEast() {
        store.publish(run(50));
        var points = service("2026-10-25T09:00:00Z")
                .tile("N47E007", "2026-10-25T09Z", null)
                .getTimeSlices().getFirst().getGridPoints();

        assertThat(points).hasSize(17 * 17);
        assertThat(points.getFirst().getLatitude()).isEqualTo(47.0);
        assertThat(points.getFirst().getLongitude()).isEqualTo(7.0);
        assertThat(points.get(1).getLongitude()).isEqualTo(7.0625);
        assertThat(points.getLast().getLatitude()).isEqualTo(48.0);
        assertThat(points.getLast().getLongitude()).isEqualTo(8.0);
    }

    private WeatherTileService service(String now) {
        return new WeatherTileService(snapshots(store, now), PARAMETERS);
    }

    private static double speedAt(WeatherTile tile, int slice) {
        return tile.getTimeSlices().get(slice).getGridPoints().getFirst().getWind().getFirst().getWindSpeed();
    }
}
