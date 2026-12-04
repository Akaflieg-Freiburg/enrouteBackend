package de.akaflieg_freiburg.enroute.backend.weather.grid;

import static org.assertj.core.api.Assertions.assertThat;

import de.akaflieg_freiburg.enroute.backend.weather.parameter.CloudCoverParameter;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.List;
import java.util.function.DoubleUnaryOperator;
import org.junit.jupiter.api.Test;

/**
 * Compares our regridding of real ICON-EU data on the DWD grid around Freiburg with the regular grid DWD
 * published for the same run until November 2026. The values cannot be identical, because DWD
 * converted with its own method, but they must be close.
 * The fixtures were extracted once from run 2026-12-01 06 UTC; DWD no longer publishes the regular
 * grid, so they cannot be regenerated.
 */
class RegridderDwdComparisonTest {

    private static final int U_10M = 2;
    private static final int CLCL = 3;

    @Test
    void windMatchesDwdRegularGrid() throws IOException {
        double[] differences = differences(U_10M);

        // m/s; the API encodes wind speed in 0.5 m/s steps
        assertThat(percentile(differences, 50)).isLessThan(0.1);
        assertThat(percentile(differences, 99)).isLessThan(1.0);
    }

    /**
     * Compared in oktas, as the API delivers them. At cloud edges, where cover changes sharply
     * between neighbouring cells, the two conversion methods can differ by more at single points.
     */
    @Test
    void cloudCoverMatchesDwdRegularGrid() throws IOException {
        double[] differences = differences(CLCL, CloudCoverParameter::toOktas);

        assertThat(share(differences, 0)).as("same okta").isGreaterThan(0.7);
        assertThat(share(differences, 1)).as("at most one okta apart").isGreaterThan(0.95);
    }

    private static double[] differences(int column) throws IOException {
        return differences(column, value -> value);
    }

    /**
     * Absolute differences between our value and DWD's at every point of {@code dwd-regular.csv},
     * after applying {@code encoding} to both.
     */
    private static double[] differences(int column, DoubleUnaryOperator encoding) throws IOException {
        List<double[]> cells = read("native-cells.csv");
        float[] lats = new float[cells.size()];
        float[] lons = new float[cells.size()];
        float[] values = new float[cells.size()];
        for (int i = 0; i < cells.size(); i++) {
            lats[i] = (float) cells.get(i)[0];
            lons[i] = (float) cells.get(i)[1];
            values[i] = (float) cells.get(i)[column];
        }
        Regridder regridder = Regridder.forModelArea(new DwdGrid("fixture", lats, lons), 0.0625);
        float[] ours = regridder.regrid("fixture", values);
        LatLonGrid grid = regridder.grid();

        List<double[]> dwd = read("dwd-regular.csv");
        double[] differences = new double[dwd.size()];
        for (int i = 0; i < dwd.size(); i++) {
            double[] point = dwd.get(i);
            int row = (int) Math.round((point[0] - grid.south()) / grid.latStep());
            int col = (int) Math.round((point[1] - grid.west()) / grid.lonStep());
            assertThat(row).isBetween(0, grid.rows() - 1);
            assertThat(col).isBetween(0, grid.cols() - 1);
            differences[i] = Math.abs(encoding.applyAsDouble(ours[grid.index(row, col)])
                    - encoding.applyAsDouble(point[column]));
        }
        return differences;
    }

    private static double share(double[] values, double atMost) {
        return Arrays.stream(values).filter(value -> value <= atMost).count() / (double) values.length;
    }

    private static double percentile(double[] values, int percent) {
        double[] sorted = values.clone();
        Arrays.sort(sorted);
        return sorted[(sorted.length - 1) * percent / 100];
    }

    private static List<double[]> read(String name) throws IOException {
        try (InputStream in = RegridderDwdComparisonTest.class.getResourceAsStream("/regrid/" + name)) {
            if (in == null) {
                throw new IOException("Missing fixture " + name);
            }
            return new String(in.readAllBytes(), StandardCharsets.UTF_8).lines()
                    .filter(line -> !line.startsWith("#") && !line.startsWith("lat"))
                    .map(line -> Arrays.stream(line.split(",")).mapToDouble(Double::parseDouble).toArray())
                    .toList();
        }
    }
}
