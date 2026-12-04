package de.akaflieg_freiburg.enroute.backend.weather.grid;

/**
 * Rectangular part of a {@code parent} grid, for example one tile. Its south-west point is the
 * parent's point at {@code firstRow}/{@code firstCol}; {@code grid} describes the part on its own.
 */
public record SubGrid(LatLonGrid parent, int firstRow, int firstCol, LatLonGrid grid) {

    public static SubGrid whole(LatLonGrid grid) {
        return new SubGrid(grid, 0, 0, grid);
    }

    /** Index in the parent grid of the point at {@code row}/{@code col} of this part. */
    public int parentIndex(int row, int col) {
        return parent.index(firstRow + row, firstCol + col);
    }

    /** Copies the values of this part out of the parent grid's values. */
    public float[] extractFrom(float[] parentValues) {
        if (parentValues.length != parent.size()) {
            throw new IllegalArgumentException("Expected " + parent.size() + " values, got " + parentValues.length);
        }
        float[] result = new float[grid.size()];
        for (int row = 0; row < grid.rows(); row++) {
            System.arraycopy(parentValues, parentIndex(row, 0), result, row * grid.cols(), grid.cols());
        }
        return result;
    }
}
