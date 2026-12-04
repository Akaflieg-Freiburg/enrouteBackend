package de.akaflieg_freiburg.enroute.backend.weather.service;

import static de.akaflieg_freiburg.enroute.backend.weather.service.ApiMapping.utc;

import de.akaflieg_freiburg.enroute.backend.weather.api.model.BoundingBox;
import de.akaflieg_freiburg.enroute.backend.weather.api.model.ParameterInfo;
import de.akaflieg_freiburg.enroute.backend.weather.api.model.TimeRange;
import de.akaflieg_freiburg.enroute.backend.weather.api.model.WeatherAvailability;
import de.akaflieg_freiburg.enroute.backend.weather.grid.GeoBox;
import de.akaflieg_freiburg.enroute.backend.weather.grid.LatLonGrid;
import de.akaflieg_freiburg.enroute.backend.weather.parameter.VerticalLevel;
import de.akaflieg_freiburg.enroute.backend.weather.parameter.WeatherParameter;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

/** Tells clients what they can currently request. */
@Service
@RequiredArgsConstructor
public class AvailabilityService {

    /** Tolerance for grid edges that lie on whole degrees. */
    private static final double EPSILON = 1e-6;

    private final WeatherSnapshotProvider snapshots;
    private final List<WeatherParameter> parameters;

    public WeatherAvailability availability() {
        WeatherSnapshot snapshot = snapshots.current();
        return new WeatherAvailability(
                ApiMapping.source(),
                snapshot.run().model(),
                utc(snapshot.run().runTime()),
                new TimeRange(utc(snapshot.firstAvailableHour()), utc(snapshot.lastAvailableHour())),
                parameters.stream().map(AvailabilityService::parameterInfo).toList(),
                coverage(snapshot.run().grid()));
    }

    /** Areas whose tiles can be served: the grid extent, shrunk to whole degrees. */
    private static List<BoundingBox> coverage(LatLonGrid grid) {
        double south = Math.ceil(grid.south() - EPSILON);
        double west = Math.ceil(grid.west() - EPSILON);
        double north = Math.floor(grid.north() + EPSILON);
        double east = Math.floor(grid.east() + EPSILON);
        if (south >= north || west >= east) {
            return List.of();
        }
        return List.of(ApiMapping.boundingBox(new GeoBox(south, west, north, east)));
    }

    private static ParameterInfo parameterInfo(WeatherParameter parameter) {
        var info = new ParameterInfo(parameter.name(), parameter.description());
        info.setLevels(parameter.levels().isEmpty() ? null : parameter.levels().stream().map(VerticalLevel::toApi).toList());
        return info;
    }
}
