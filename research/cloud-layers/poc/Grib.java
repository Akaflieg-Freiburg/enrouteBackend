import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import org.apache.commons.compress.compressors.bzip2.BZip2CompressorInputStream;
import ucar.nc2.dt.grid.GridDataset;

/** Reads the single field of a DWD regular-lat-lon .grib2.bz2 into a south-to-north float array. */
final class Grib {
    record Field(double south, double west, double step, int rows, int cols, float[] v) {
        int index(double lat, double lon) {
            return (int) Math.round((lat - south) / step) * cols + (int) Math.round((lon - west) / step);
        }
        float at(double lat, double lon) { return v[index(lat, lon)]; }
    }

    static Field read(Path bz2) throws Exception {
        Path grib = Files.createTempFile("poc", ".grib2");
        try (InputStream in = new BZip2CompressorInputStream(Files.newInputStream(bz2));
             OutputStream out = Files.newOutputStream(grib)) {
            in.transferTo(out);
        }
        try (GridDataset ds = GridDataset.open(grib.toString())) {
            var g = ds.getGrids().getFirst();
            var lat = (ucar.nc2.dataset.CoordinateAxis1D) g.getCoordinateSystem().getYHorizAxis();
            var lon = (ucar.nc2.dataset.CoordinateAxis1D) g.getCoordinateSystem().getXHorizAxis();
            int rows = (int) lat.getSize(), cols = (int) lon.getSize();
            float[] raw = (float[]) g.readDataSlice(0, 0, -1, -1).get1DJavaArray(float.class);
            boolean flip = lat.getCoordValue(1) < lat.getCoordValue(0);
            float[] v = raw;
            if (flip) {
                v = new float[raw.length];
                for (int r = 0; r < rows; r++) System.arraycopy(raw, r * cols, v, (rows - 1 - r) * cols, cols);
            }
            double south = Math.min(lat.getCoordValue(0), lat.getCoordValue(rows - 1));
            double west = ((lon.getCoordValue(0) + 180) % 360 + 360) % 360 - 180;
            return new Field(south, west, lon.getCoordValue(1) - lon.getCoordValue(0), rows, cols, v);
        } finally {
            Files.deleteIfExists(grib);
            for (Path p : new Path[] {Path.of(grib + ".gbx9"), Path.of(grib + ".ncx4")}) Files.deleteIfExists(p);
        }
    }
}
