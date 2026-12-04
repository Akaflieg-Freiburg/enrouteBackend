package de.akaflieg_freiburg.enroute.backend.weather.grid;

/**
 * Converts values from the {@link DwdGrid} to a {@link LatLonGrid}: every lat/lon point takes the
 * value of the nearest cell centre. Which cell that is gets computed once per DWD grid.
 */
public final class Regridder {

    private final String dwdGridUuid;
    private final int dwdGridSize;
    private final LatLonGrid grid;
    private final int[] nearestCellOfPoint;

    private Regridder(DwdGrid dwdGrid, LatLonGrid grid, int[] nearestCellOfPoint) {
        this.dwdGridUuid = dwdGrid.uuid();
        this.dwdGridSize = dwdGrid.size();
        this.grid = grid;
        this.nearestCellOfPoint = nearestCellOfPoint;
    }

    /**
     * Lat/lon grid with spacing {@code step} that covers as much of the model area as possible.
     * Points are multiples of {@code step}, so tile edges fall on grid points. Only points inside
     * the model area are used: a point inside a cell is never farther from the cell's centre than
     * the centres are from each other.
     */
    public static Regridder forModelArea(DwdGrid dwdGrid, double step) {
        var finder = new NearestCellFinder(dwdGrid);
        double maxDistanceKm = largestCellSpacingKm(dwdGrid, finder);
        LatLonGrid boundingGrid = boundingGrid(dwdGrid, step);

        boolean[] inside = new boolean[boundingGrid.size()];
        int[] nearestCell = new int[boundingGrid.size()];
        for (int row = 0; row < boundingGrid.rows(); row++) {
            for (int col = 0; col < boundingGrid.cols(); col++) {
                int point = boundingGrid.index(row, col);
                double lat = boundingGrid.latitude(row);
                double lon = boundingGrid.longitude(col);
                int cell = finder.nearest(lat, lon);
                nearestCell[point] = cell;
                inside[point] = cell >= 0 && finder.distanceKm(cell, lat, lon) <= maxDistanceKm;
            }
        }

        SubGrid modelArea = shrinkToInside(boundingGrid, inside);
        LatLonGrid grid = modelArea.grid();
        int[] nearestCellOfPoint = new int[grid.size()];
        for (int row = 0; row < grid.rows(); row++) {
            for (int col = 0; col < grid.cols(); col++) {
                nearestCellOfPoint[grid.index(row, col)] = nearestCell[modelArea.parentIndex(row, col)];
            }
        }
        return new Regridder(dwdGrid, grid, nearestCellOfPoint);
    }

    /** The lat/lon grid that {@link #regrid} returns values for. */
    public LatLonGrid grid() {
        return grid;
    }

    /**
     * @param gridUuid UUID of the DWD grid the values belong to; must be the one this regridder was
     *                 built for, otherwise the cells would be mixed up
     */
    public float[] regrid(String gridUuid, float[] dwdValues) {
        if (!gridUuid.equals(dwdGridUuid)) {
            throw new IllegalArgumentException("Values are on DWD grid " + gridUuid + ", expected " + dwdGridUuid);
        }
        if (dwdValues.length != dwdGridSize) {
            throw new IllegalArgumentException("Expected " + dwdGridSize + " DWD values, got " + dwdValues.length);
        }
        float[] values = new float[nearestCellOfPoint.length];
        for (int point = 0; point < values.length; point++) {
            values[point] = dwdValues[nearestCellOfPoint[point]];
        }
        return values;
    }

    private static double largestCellSpacingKm(DwdGrid dwdGrid, NearestCellFinder finder) {
        double largest = 0;
        for (int cell = 0; cell < dwdGrid.size(); cell++) {
            double spacing = finder.distanceToNeighbourKm(cell);
            if (Double.isFinite(spacing)) {
                largest = Math.max(largest, spacing);
            }
        }
        return largest;
    }

    /** Smallest lat/lon grid around all cell centres, with points on multiples of {@code step}. */
    private static LatLonGrid boundingGrid(DwdGrid dwdGrid, double step) {
        GeoBox bounds = dwdGrid.bounds();
        double south = Math.ceil(bounds.south() / step) * step;
        double north = Math.floor(bounds.north() / step) * step;
        double west = Math.ceil(bounds.west() / step) * step;
        double east = Math.floor(bounds.east() / step) * step;
        int rows = (int) Math.round((north - south) / step) + 1;
        int cols = (int) Math.round((east - west) / step) + 1;
        return new LatLonGrid(south, west, step, step, rows, cols);
    }

    /**
     * Moves the edges of {@code grid} inwards until every point is inside. This is not always the
     * largest possible area, but the model area is nearly rectangular, so only a thin margin is lost.
     */
    private static SubGrid shrinkToInside(LatLonGrid grid, boolean[] inside) {
        int south = 0;
        int north = grid.rows() - 1;
        int west = 0;
        int east = grid.cols() - 1;
        boolean shrunk = true;
        while (shrunk && south <= north && west <= east) {
            shrunk = false;
            if (!rowInside(grid, inside, south, west, east)) {
                south++;
                shrunk = true;
            }
            if (south <= north && !rowInside(grid, inside, north, west, east)) {
                north--;
                shrunk = true;
            }
            if (south <= north && !colInside(grid, inside, west, south, north)) {
                west++;
                shrunk = true;
            }
            if (south <= north && west <= east && !colInside(grid, inside, east, south, north)) {
                east--;
                shrunk = true;
            }
        }
        if (south > north || west > east) {
            throw new IllegalStateException("No lat/lon grid point lies inside the model area");
        }
        return grid.subGrid(south, north, west, east);
    }

    private static boolean rowInside(LatLonGrid grid, boolean[] inside, int row, int fromCol, int toCol) {
        for (int col = fromCol; col <= toCol; col++) {
            if (!inside[grid.index(row, col)]) {
                return false;
            }
        }
        return true;
    }

    private static boolean colInside(LatLonGrid grid, boolean[] inside, int col, int fromRow, int toRow) {
        for (int row = fromRow; row <= toRow; row++) {
            if (!inside[grid.index(row, col)]) {
                return false;
            }
        }
        return true;
    }
}
