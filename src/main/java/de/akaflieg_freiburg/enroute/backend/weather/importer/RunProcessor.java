package de.akaflieg_freiburg.enroute.backend.weather.importer;

import de.akaflieg_freiburg.enroute.backend.weather.config.WeatherProperties;
import de.akaflieg_freiburg.enroute.backend.weather.dwd.DwdClient;
import de.akaflieg_freiburg.enroute.backend.weather.dwd.DwdField;
import de.akaflieg_freiburg.enroute.backend.weather.dwd.DwdVariable;
import de.akaflieg_freiburg.enroute.backend.weather.dwd.GribDecoder;
import de.akaflieg_freiburg.enroute.backend.weather.grid.DwdGrid;
import de.akaflieg_freiburg.enroute.backend.weather.grid.GeoBox;
import de.akaflieg_freiburg.enroute.backend.weather.grid.LatLonGrid;
import de.akaflieg_freiburg.enroute.backend.weather.grid.Regridder;
import de.akaflieg_freiburg.enroute.backend.weather.grid.SubGrid;
import de.akaflieg_freiburg.enroute.backend.weather.parameter.WeatherParameter;
import de.akaflieg_freiburg.enroute.backend.weather.store.EncodedFields;
import de.akaflieg_freiburg.enroute.backend.weather.store.ModelRun;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.TreeMap;
import java.util.stream.Stream;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

/** Turns one model run on the DWD server into a {@link ModelRun}: download, decode, regrid, crop, encode. */
@Component
@RequiredArgsConstructor
@Slf4j
public class RunProcessor {

    public static final String MODEL = "ICON-EU";
    /** Spacing of the lat/lon grid we serve; the same as DWD's former regular ICON-EU grid. */
    static final double GRID_STEP_DEGREES = 0.0625;

    private final DwdClient client;
    private final GribDecoder decoder;
    private final List<WeatherParameter> parameters;
    private final WeatherProperties properties;

    /** Processes forecast steps 0..{@code lastStep} of the run starting at {@code runTime}. */
    public ModelRun process(Instant runTime, int lastStep) {
        Path tempDir = createTempDir();
        try {
            var dwdGrid = downloadDwdGrid(tempDir, runTime);
            Regridder regridder = Regridder.forModelArea(dwdGrid, GRID_STEP_DEGREES);
            SubGrid area = configuredArea(regridder.grid());
            var hours = new TreeMap<Instant, EncodedFields>();
            for (int step = 0; step <= lastStep; step++) {
                hours.put(validTime(runTime, step), processStep(tempDir, runTime, step, regridder, area));
                log.info("Processed run {} step {}/{}", runTime, step, lastStep);
            }
            return new ModelRun(MODEL, runTime, area.grid(), hours);
        } finally {
            deleteRecursively(tempDir);
        }
    }

    /** Downloads every variable of one forecast step, converts it to the configured area and encodes it. */
    private EncodedFields processStep(Path tempDir, Instant runTime, int step, Regridder regridder, SubGrid area) {
        var encoded = new ArrayList<EncodedFields>();
        for (WeatherParameter parameter : parameters) {
            var valuesByVariable = new HashMap<DwdVariable, float[]>();
            for (DwdVariable variable : parameter.dwdVariables()) {
                DwdField field = download(tempDir, variable, runTime, step);
                float[] latLonValues = regridder.regrid(field.gridUuid(), field.values());
                valuesByVariable.put(variable, area.extractFrom(latLonValues));
            }
            encoded.add(parameter.encode(valuesByVariable));
        }
        return EncodedFields.combine(encoded);
    }

    /** The cell centres of the run's DWD grid. */
    private DwdGrid downloadDwdGrid(Path tempDir, Instant runTime) {
        DwdField latitudes = download(tempDir, DwdVariable.CELL_LATITUDE, runTime, 0);
        DwdField longitudes = download(tempDir, DwdVariable.CELL_LONGITUDE, runTime, 0);
        if (!latitudes.gridUuid().equals(longitudes.gridUuid())) {
            throw new IllegalStateException("Cell latitudes and longitudes belong to different grids");
        }
        return new DwdGrid(latitudes.gridUuid(), latitudes.values(), longitudes.values());
    }

    /** The part of {@code grid} to keep: the configured area, or everything. */
    private SubGrid configuredArea(LatLonGrid grid) {
        GeoBox area = properties.area();
        if (area == null) {
            return SubGrid.whole(grid);
        }
        return grid.subGridClippedTo(area).orElseThrow(() ->
                new IllegalStateException("Configured area " + area + " is outside the model grid " + grid));
    }

    private DwdField download(Path tempDir, DwdVariable variable, Instant runTime, int step) {
        Path file = tempDir.resolve("%s_%03d.grib2".formatted(variable, step));
        try {
            client.download(variable.filePath(runTime, step), file);
            DwdField field = decoder.decode(file);
            if (!field.runTime().equals(runTime) || !field.validTime().equals(validTime(runTime, step))) {
                throw new IllegalStateException("Unexpected times in " + variable.filePath(runTime, step)
                        + ": run " + field.runTime() + ", valid " + field.validTime());
            }
            return field;
        } finally {
            // NetCDF-Java may write index files next to the GRIB file; the whole directory goes at the end.
            deleteQuietly(file);
        }
    }

    private static Instant validTime(Instant runTime, int step) {
        return runTime.plus(Duration.ofHours(step));
    }

    private Path createTempDir() {
        Path workDir = properties.importer().workDir();
        try {
            if (workDir != null) {
                Files.createDirectories(workDir);
                return Files.createTempDirectory(workDir, "icon-");
            }
            return Files.createTempDirectory("icon-");
        } catch (IOException e) {
            throw new UncheckedIOException("Cannot create temporary directory", e);
        }
    }

    private static void deleteRecursively(Path dir) {
        try (Stream<Path> paths = Files.walk(dir)) {
            paths.sorted(Comparator.reverseOrder()).forEach(RunProcessor::deleteQuietly);
        } catch (IOException e) {
            log.warn("Cannot clean up {}", dir, e);
        }
    }

    private static void deleteQuietly(Path path) {
        try {
            Files.deleteIfExists(path);
        } catch (IOException e) {
            log.warn("Cannot delete {}", path, e);
        }
    }
}
