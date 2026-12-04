package de.akaflieg_freiburg.enroute.backend.weather.grid;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.ArrayList;
import java.util.List;
import java.util.function.BiPredicate;
import org.junit.jupiter.api.Test;

/** Regridding on small synthetic DWD grids, checked against a brute-force search. */
class RegridderTest {

    private static final double STEP = 0.0625;
    /** Synthetic cells: centres every 0.1°, offset so they never fall exactly on a grid point. */
    private static final double CELL_SPACING = 0.1;

    @Test
    void everyPointTakesTheValueOfTheNearestCell() {
        DwdGrid cells = cells(47, 49, 7, 9, (lat, lon) -> true);
        float[] values = cellIndexes(cells);

        Regridder regridder = Regridder.forModelArea(cells, STEP);
        float[] regridded = regridder.regrid(cells.uuid(), values);

        LatLonGrid grid = regridder.grid();
        for (int row = 0; row < grid.rows(); row++) {
            for (int col = 0; col < grid.cols(); col++) {
                int expected = bruteForceNearest(cells, grid.latitude(row), grid.longitude(col));
                assertThat(regridded[grid.index(row, col)]).isEqualTo(expected);
            }
        }
    }

    @Test
    void gridPointsAreMultiplesOfTheStepAndInsideTheCells() {
        DwdGrid cells = cells(47, 49, 7, 9, (lat, lon) -> true);

        LatLonGrid grid = Regridder.forModelArea(cells, STEP).grid();

        assertThat(grid.latStep()).isEqualTo(STEP);
        assertThat(grid.lonStep()).isEqualTo(STEP);
        assertThat(grid.south() / STEP).isEqualTo(Math.rint(grid.south() / STEP));
        assertThat(grid.west() / STEP).isEqualTo(Math.rint(grid.west() / STEP));
        GeoBox centres = cells.bounds();
        assertThat(grid.south()).isGreaterThanOrEqualTo(centres.south());
        assertThat(grid.north()).isLessThanOrEqualTo(centres.north());
        assertThat(grid.west()).isGreaterThanOrEqualTo(centres.west());
        assertThat(grid.east()).isLessThanOrEqualTo(centres.east());
        assertThat(grid.rows()).as("only a thin margin is lost").isGreaterThan(28);
        assertThat(grid.cols()).isGreaterThan(28);
    }

    @Test
    void leavesOutPointsWithoutCellsNearby() {
        // No cells in the north-east corner: the model area is not a full rectangle.
        DwdGrid cells = cells(47, 49, 7, 9, (lat, lon) -> !(lat > 48.5 && lon > 8.5));

        LatLonGrid grid = Regridder.forModelArea(cells, STEP).grid();

        double maxDistanceKm = CELL_SPACING * 111.2;
        for (int row = 0; row < grid.rows(); row++) {
            for (int col = 0; col < grid.cols(); col++) {
                double lat = grid.latitude(row);
                double lon = grid.longitude(col);
                int nearest = bruteForceNearest(cells, lat, lon);
                assertThat(distanceKm(cells, nearest, lat, lon))
                        .as("point %s/%s", lat, lon)
                        .isLessThanOrEqualTo(maxDistanceKm);
            }
        }
        assertThat(grid.north() > 48.6 && grid.east() > 8.6).as("corner without cells is excluded").isFalse();
    }

    @Test
    void rejectsFieldOfAnotherSize() {
        DwdGrid cells = cells(47, 48, 7, 8, (lat, lon) -> true);
        Regridder regridder = Regridder.forModelArea(cells, STEP);

        assertThatThrownBy(() -> regridder.regrid(cells.uuid(), new float[cells.size() + 1]))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void rejectsFieldOfAnotherGrid() {
        DwdGrid cells = cells(47, 48, 7, 8, (lat, lon) -> true);
        Regridder regridder = Regridder.forModelArea(cells, STEP);

        assertThatThrownBy(() -> regridder.regrid("other", new float[cells.size()]))
                .isInstanceOf(IllegalArgumentException.class);
    }

    private static DwdGrid cells(double south, double north, double west, double east,
                                 BiPredicate<Double, Double> keep) {
        List<Float> lats = new ArrayList<>();
        List<Float> lons = new ArrayList<>();
        for (double lat = south + 0.03; lat < north; lat += CELL_SPACING) {
            for (double lon = west + 0.04; lon < east; lon += CELL_SPACING) {
                if (keep.test(lat, lon)) {
                    lats.add((float) lat);
                    lons.add((float) lon);
                }
            }
        }
        return new DwdGrid("test", toArray(lats), toArray(lons));
    }

    private static float[] cellIndexes(DwdGrid cells) {
        float[] values = new float[cells.size()];
        for (int i = 0; i < values.length; i++) {
            values[i] = i;
        }
        return values;
    }

    private static int bruteForceNearest(DwdGrid cells, double lat, double lon) {
        int best = -1;
        for (int i = 0; i < cells.size(); i++) {
            if (best < 0 || distanceKm(cells, i, lat, lon) < distanceKm(cells, best, lat, lon)) {
                best = i;
            }
        }
        return best;
    }

    private static double distanceKm(DwdGrid cells, int cell, double lat, double lon) {
        double dLat = (cells.latitudes()[cell] - lat) * 111.2;
        double dLon = (cells.longitudes()[cell] - lon) * 111.2 * Math.cos(Math.toRadians(lat));
        return Math.sqrt(dLat * dLat + dLon * dLon);
    }

    private static float[] toArray(List<Float> values) {
        float[] array = new float[values.size()];
        for (int i = 0; i < array.length; i++) {
            array[i] = values.get(i);
        }
        return array;
    }
}
