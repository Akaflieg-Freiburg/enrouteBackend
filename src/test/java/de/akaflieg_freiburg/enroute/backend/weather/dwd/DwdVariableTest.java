package de.akaflieg_freiburg.enroute.backend.weather.dwd;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import org.junit.jupiter.api.Test;

class DwdVariableTest {

    private static final Instant RUN = Instant.parse("2026-12-01T06:00:00Z");

    @Test
    void singleLevelPath() {
        assertThat(DwdVariable.singleLevel("U_10M").filePath(RUN, 3))
                .isEqualTo("U_10M/r/2026-12-01T06:00/s/PT003H00M.grib2");
    }

    @Test
    void pressureLevelPathUsesPascal() {
        assertThat(DwdVariable.pressureLevel("U", 850).filePath(RUN, 12))
                .isEqualTo("U/lvt1/100/lv1/85000/r/2026-12-01T06:00/s/PT012H00M.grib2");
    }

    @Test
    void parsesRunDirectory() {
        assertThat(DwdVariable.parseRunDirectory("2026-12-01T06:00")).contains(RUN);
        assertThat(DwdVariable.parseRunDirectory("latest")).isEmpty();
    }

    @Test
    void parsesListingWithFilesAndDirectories() {
        String html = """
                <html><body><pre><a href="../">../</a>
                <a href="2026-11-30T21%3A00/">2026-11-30T21:00/</a>                  30-Nov-2026 23:50:01 -
                <a href="PT000H00M.grib2">PT000H00M.grib2</a>                        01-Dec-2026 08:37:30 520003
                <a href="?C=M;O=A">sort</a>
                </pre></body></html>
                """;

        assertThat(DwdClient.parseListing(html)).containsExactly("2026-11-30T21:00", "PT000H00M.grib2");
    }
}
