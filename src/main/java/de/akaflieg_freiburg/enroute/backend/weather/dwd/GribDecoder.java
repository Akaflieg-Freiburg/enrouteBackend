package de.akaflieg_freiburg.enroute.backend.weather.dwd;

import java.io.IOException;
import java.nio.file.Path;
import java.time.Instant;
import ucar.nc2.Attribute;
import ucar.nc2.NetcdfFile;
import ucar.nc2.NetcdfFiles;
import ucar.nc2.Variable;
import ucar.nc2.time.CalendarDateUnit;
import org.springframework.stereotype.Component;

/**
 * Decodes ICON GRIB2 files from DWD with NetCDF-Java. Each file holds one field on the DWD grid
 * (GRIB2 "unstructured grid"): a plain list of values, one per cell. The cell positions come from
 * {@link DwdVariable#CELL_LATITUDE} and {@link DwdVariable#CELL_LONGITUDE}.
 */
@Component
public class GribDecoder {

    /** Name NetCDF-Java gives the grid description of unstructured GRIB2 grids. */
    private static final String GRID_VARIABLE = "GdsUnstructured_Projection";

    /** Reads the only field of {@code gribFile}. Missing values are not expected and fail the decoding. */
    public DwdField decode(Path gribFile) {
        try (NetcdfFile file = NetcdfFiles.open(gribFile.toString())) {
            Variable grid = file.findVariable(GRID_VARIABLE);
            if (grid == null) {
                throw new GribException(gribFile + " is not on an unstructured grid");
            }
            Variable field = dataVariable(file, gribFile);
            float[] values = (float[]) field.read().copyTo1DJavaArray();
            for (int i = 0; i < values.length; i++) {
                if (Float.isNaN(values[i])) {
                    throw new GribException(gribFile + " contains a missing value at index " + i);
                }
            }
            return new DwdField(attribute(grid, "uuid", gribFile), values,
                    time(file, "reftime", gribFile), time(file, "time", gribFile));
        } catch (IOException e) {
            throw new GribException("Cannot read " + gribFile, e);
        }
    }

    private static Variable dataVariable(NetcdfFile file, Path gribFile) {
        var fields = file.getRootGroup().getVariables().stream()
                .filter(v -> GRID_VARIABLE.equals(v.attributes().findAttributeString("grid_mapping", null)))
                .toList();
        if (fields.size() != 1) {
            throw new GribException(gribFile + " contains " + fields.size() + " fields, expected 1");
        }
        return fields.getFirst();
    }

    private static Instant time(NetcdfFile file, String name, Path gribFile) throws IOException {
        Variable variable = file.findVariable(name);
        if (variable == null || variable.getSize() != 1) {
            throw new GribException(gribFile + " must contain exactly one " + name);
        }
        String units = attribute(variable, "units", gribFile);
        return CalendarDateUnit.of(null, units)
                .makeCalendarDate(variable.read().getDouble(0))
                .toDate().toInstant();
    }

    private static String attribute(Variable variable, String name, Path gribFile) {
        Attribute attribute = variable.findAttribute(name);
        if (attribute == null || attribute.getStringValue() == null) {
            throw new GribException(gribFile + ": " + variable.getShortName() + " has no attribute " + name);
        }
        return attribute.getStringValue();
    }

    public static class GribException extends RuntimeException {
        public GribException(String message) {
            super(message);
        }

        public GribException(String message, Throwable cause) {
            super(message, cause);
        }
    }
}
