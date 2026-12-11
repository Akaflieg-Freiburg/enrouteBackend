package de.akaflieg_freiburg.enroute.backend.weather.importer;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class WorkDirectoryTest {

    @TempDir
    Path parent;

    @Test
    void closeRemovesEverythingInside() throws IOException {
        Path file;
        try (var workDir = WorkDirectory.create(parent.resolve("not-yet-there"))) {
            file = workDir.file("u_000.grib2");
            Files.writeString(file, "data");
            // NetCDF-Java may leave index files next to the GRIB file.
            Files.writeString(workDir.file("u_000.grib2.ncx4"), "index");
        }

        assertThat(file).doesNotExist();
        assertThat(file.getParent()).doesNotExist();
        assertThat(parent.resolve("not-yet-there")).isEmptyDirectory();
    }

    @Test
    void deleteRemovesOneFile() throws IOException {
        try (var workDir = WorkDirectory.create(parent)) {
            Path file = workDir.file("v_000.grib2");
            Files.writeString(file, "data");

            workDir.delete(file);

            assertThat(file).doesNotExist();
        }
    }
}
