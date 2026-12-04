package de.akaflieg_freiburg.enroute.backend.weather.grid;

import java.util.Optional;

/**
 * Regular latitude/longitude grid: the grid the API serves. Values are stored row by row from
 * south to north, and within a row from west to east.
 */
public record LatLonGrid(double south, double west, double latStep, double lonStep, int rows, int cols) {

    /** Tolerance for comparing coordinates, far below any realistic grid spacing. */
    private static final double EPSILON = 1e-6;

    public LatLonGrid {
        if (latStep <= 0 || lonStep <= 0 || rows < 1 || cols < 1) {
            throw new IllegalArgumentException("Invalid grid: " + latStep + "/" + lonStep + " " + rows + "x" + cols);
        }
    }

    public int size() {
        return rows * cols;
    }

    public double north() {
        return south + (rows - 1) * latStep;
    }

    public double east() {
        return west + (cols - 1) * lonStep;
    }

    public double latitude(int row) {
        return south + row * latStep;
    }

    public double longitude(int col) {
        return west + col * lonStep;
    }

    /** Position of the point at {@code row}/{@code col} in the value array. */
    public int index(int row, int col) {
        return row * cols + col;
    }

    /** The grid points inside {@code box} (edges inclusive); parts of the box outside this grid are ignored. */
    public Optional<SubGrid> subGridClippedTo(GeoBox box) {
        int firstRow = Math.max(0, firstIndex(box.south(), south, latStep));
        int lastRow = Math.min(rows - 1, lastIndex(box.north(), south, latStep));
        int firstCol = Math.max(0, firstIndex(box.west(), west, lonStep));
        int lastCol = Math.min(cols - 1, lastIndex(box.east(), west, lonStep));
        if (firstRow > lastRow || firstCol > lastCol) {
            return Optional.empty();
        }
        return Optional.of(subGrid(firstRow, lastRow, firstCol, lastCol));
    }

    /** The grid points inside {@code box}, but only if the box lies completely within this grid. */
    public Optional<SubGrid> subGridIfInside(GeoBox box) {
        boolean inside = box.south() >= south - EPSILON && box.north() <= north() + EPSILON
                && box.west() >= west - EPSILON && box.east() <= east() + EPSILON;
        return inside ? subGridClippedTo(box) : Optional.empty();
    }

    SubGrid subGrid(int firstRow, int lastRow, int firstCol, int lastCol) {
        var grid = new LatLonGrid(latitude(firstRow), longitude(firstCol), latStep, lonStep,
                lastRow - firstRow + 1, lastCol - firstCol + 1);
        return new SubGrid(this, firstRow, firstCol, grid);
    }

    private static int firstIndex(double value, double origin, double step) {
        return (int) Math.ceil((value - origin) / step - EPSILON);
    }

    private static int lastIndex(double value, double origin, double step) {
        return (int) Math.floor((value - origin) / step + EPSILON);
    }
}
