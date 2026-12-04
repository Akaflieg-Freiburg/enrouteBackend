package de.akaflieg_freiburg.enroute.backend.weather.service;

import static de.akaflieg_freiburg.enroute.backend.weather.service.ApiMapping.utc;

import de.akaflieg_freiburg.enroute.backend.weather.api.model.GridPoint;
import de.akaflieg_freiburg.enroute.backend.weather.api.model.GridSpacing;
import de.akaflieg_freiburg.enroute.backend.weather.api.model.ParameterName;
import de.akaflieg_freiburg.enroute.backend.weather.api.model.TileTimeSlice;
import de.akaflieg_freiburg.enroute.backend.weather.api.model.WeatherTile;
import de.akaflieg_freiburg.enroute.backend.weather.grid.LatLonGrid;
import de.akaflieg_freiburg.enroute.backend.weather.grid.SubGrid;
import de.akaflieg_freiburg.enroute.backend.weather.grid.TileId;
import de.akaflieg_freiburg.enroute.backend.weather.parameter.WeatherParameter;
import de.akaflieg_freiburg.enroute.backend.weather.store.EncodedFields;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Service;
import org.springframework.util.CollectionUtils;

/** Cuts one tile out of the current run for the requested times and parameters. */
@Service
@RequiredArgsConstructor
public class WeatherTileService {

    private static final double COORDINATE_PRECISION = 1e6;

    private final WeatherSnapshotProvider snapshots;
    private final List<WeatherParameter> parameters;

    /**
     * Malformed input is rejected before data is looked at, so it is reported as 400 even while no
     * data is available.
     */
    public WeatherTile tile(String tileIdText, String timesText, @Nullable List<ParameterName> names) {
        TileId tileId = parseTile(tileIdText);
        List<Instant> times = TimeSelection.parse(timesText);
        List<WeatherParameter> selected = filterParameters(names);

        WeatherSnapshot snapshot = snapshots.current();
        for (Instant time : times) {
            if (!snapshot.isAvailable(time)) {
                throw new NotFoundException("Time " + time + " is not available, available are "
                        + snapshot.firstAvailableHour() + " to " + snapshot.lastAvailableHour());
            }
        }
        LatLonGrid grid = snapshot.run().grid();
        SubGrid tile = grid.subGridIfInside(tileId.box())
                .orElseThrow(() -> new NotFoundException("Tile " + tileId + " is outside the covered area"));

        var timeSlices = new ArrayList<TileTimeSlice>(times.size());
        for (Instant time : times) {
            timeSlices.add(new TileTimeSlice(utc(time), gridPoints(tile, snapshot.fieldsAt(time), selected)));
        }
        return new WeatherTile(
                ApiMapping.source(),
                snapshot.run().model(),
                utc(snapshot.run().runTime()),
                tileId.toString(),
                ApiMapping.boundingBox(tileId.box()),
                new GridSpacing(grid.latStep(), grid.lonStep()),
                timeSlices);
    }

    private static List<GridPoint> gridPoints(SubGrid tile, EncodedFields fields, List<WeatherParameter> selected) {
        LatLonGrid tileGrid = tile.grid();
        var points = new ArrayList<GridPoint>(tileGrid.size());
        for (int row = 0; row < tileGrid.rows(); row++) {
            for (int col = 0; col < tileGrid.cols(); col++) {
                var point = new GridPoint(round(tileGrid.latitude(row)), round(tileGrid.longitude(col)));
                point.setWind(null);
                int index = tile.parentIndex(row, col);
                for (WeatherParameter parameter : selected) {
                    parameter.writeTo(point, fields, index);
                }
                points.add(point);
            }
        }
        return points;
    }

    private List<WeatherParameter> filterParameters(@Nullable List<ParameterName> names) {
        if (CollectionUtils.isEmpty(names)) {
            return parameters;
        }
        return parameters.stream().filter(p -> names.contains(p.name())).toList();
    }

    private static TileId parseTile(String text) {
        try {
            return TileId.parse(text);
        } catch (IllegalArgumentException e) {
            throw new InvalidRequestException(e.getMessage());
        }
    }

    private static double round(double coordinate) {
        return Math.round(coordinate * COORDINATE_PRECISION) / COORDINATE_PRECISION;
    }
}
