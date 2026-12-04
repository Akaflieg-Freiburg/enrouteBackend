package de.akaflieg_freiburg.enroute.backend.weather.grid;

import java.util.ArrayList;
import java.util.List;

/**
 * Finds the cell centre of a {@link DwdGrid} nearest to a coordinate. Centres are sorted into
 * boxes of {@link #BOX_DEGREES}, so a search only looks at the boxes around the coordinate.
 */
final class NearestCellFinder {

    /** Much larger than a cell, so the 3 x 3 boxes around a point always contain its nearest centre. */
    static final double BOX_DEGREES = 0.25;
    private static final double KM_PER_DEGREE = 111.2;

    private final DwdGrid grid;
    private final double south;
    private final double west;
    private final int boxRows;
    private final int boxCols;
    private final List<List<Integer>> boxes;

    NearestCellFinder(DwdGrid grid) {
        this.grid = grid;
        GeoBox bounds = grid.bounds();
        this.south = bounds.south();
        this.west = bounds.west();
        this.boxRows = boxRow(bounds.north()) + 1;
        this.boxCols = boxCol(bounds.east()) + 1;
        this.boxes = new ArrayList<>(boxRows * boxCols);
        for (int i = 0; i < boxRows * boxCols; i++) {
            boxes.add(new ArrayList<>());
        }
        for (int cell = 0; cell < grid.size(); cell++) {
            boxes.get(boxRow(grid.latitudes()[cell]) * boxCols + boxCol(grid.longitudes()[cell])).add(cell);
        }
    }

    /** Index of the nearest cell centre, or -1 if there is none within the surrounding boxes. */
    int nearest(double lat, double lon) {
        return nearest(lat, lon, -1);
    }

    /** Distance from the centre of {@code cell} to the nearest other centre. */
    double distanceToNeighbourKm(int cell) {
        double lat = grid.latitudes()[cell];
        double lon = grid.longitudes()[cell];
        int neighbour = nearest(lat, lon, cell);
        return neighbour < 0 ? Double.POSITIVE_INFINITY : distanceKm(neighbour, lat, lon);
    }

    /**
     * Flat-earth approximation, accurate enough for the few kilometres between neighbouring
     * points.
     */
    double distanceKm(int cell, double lat, double lon) {
        double dLat = (grid.latitudes()[cell] - lat) * KM_PER_DEGREE;
        double dLon = (grid.longitudes()[cell] - lon) * KM_PER_DEGREE * Math.cos(Math.toRadians(lat));
        return Math.sqrt(dLat * dLat + dLon * dLon);
    }

    private int nearest(double lat, double lon, int excluded) {
        int best = -1;
        double bestDistance = Double.POSITIVE_INFINITY;
        int row = boxRow(lat);
        int col = boxCol(lon);
        for (int r = row - 1; r <= row + 1; r++) {
            for (int c = col - 1; c <= col + 1; c++) {
                if (r < 0 || c < 0 || r >= boxRows || c >= boxCols) {
                    continue;
                }
                for (int cell : boxes.get(r * boxCols + c)) {
                    double distance = distanceKm(cell, lat, lon);
                    if (cell != excluded && distance < bestDistance) {
                        best = cell;
                        bestDistance = distance;
                    }
                }
            }
        }
        return best;
    }

    private int boxRow(double lat) {
        return (int) Math.floor((lat - south) / BOX_DEGREES);
    }

    private int boxCol(double lon) {
        return (int) Math.floor((lon - west) / BOX_DEGREES);
    }
}
