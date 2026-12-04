package de.akaflieg_freiburg.enroute.backend.weather.importer;

import static org.assertj.core.api.Assertions.assertThat;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import de.akaflieg_freiburg.enroute.backend.weather.mock.WithDwdMock;
import de.akaflieg_freiburg.enroute.backend.weather.store.ModelRun;
import java.time.Clock;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.test.web.servlet.assertj.MvcTestResult;

/** Whole flow against the DWD mock: detect run, download, process, serve. */
@WithDwdMock
@SpringBootTest(properties = "weather.importer.scheduler-enabled=false")
@AutoConfigureMockMvc
class ImportIntegrationTest {

    @Autowired
    private RunUpdater runUpdater;
    @Autowired
    private MockMvcTester mvc;
    @Autowired
    private Clock clock;

    @Test
    void importsMockRunAndServesTile() throws Exception {
        ModelRun run = runUpdater.importNewestRun().orElseThrow();

        assertThat(run.hours()).hasSize(7);
        assertThat(runUpdater.importNewestRun()).as("same run is not imported twice").isEmpty();

        Instant now = clock.instant().truncatedTo(ChronoUnit.HOURS);
        String times = hour(now) + ".." + hour(now.plus(6, ChronoUnit.HOURS));
        // The mock covers Baden-Württemberg (47.5–49.8° N, 7.5–10.5° E); this tile lies completely inside.
        MvcTestResult result = mvc.get().uri("/weather-api/v1/tiles/N48E008/times/" + times).exchange();

        assertThat(result).hasStatusOk();
        assertThat(result).bodyJson().extractingPath("$.timeSlices.length()").isEqualTo(7);
        assertThat(result).bodyJson().extractingPath("$.timeSlices[0].gridPoints.length()").isEqualTo(17 * 17);
        assertThat(result).bodyJson().extractingPath("$.timeSlices[0].gridPoints[0].wind.length()").isEqualTo(6);
        assertPlausible(result);
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    record Body(List<Map<String, Object>> timeSlices) {
    }

    @SuppressWarnings("unchecked")
    private static void assertPlausible(MvcTestResult result) {
        assertThat(result).bodyJson().convertTo(Body.class).satisfies(tile -> {
            for (var slice : tile.timeSlices()) {
                for (var point : (List<Map<String, Object>>) slice.get("gridPoints")) {
                    for (var wind : (List<Map<String, Object>>) point.get("wind")) {
                        assertThat(((Number) wind.get("windSpeed")).doubleValue()).isBetween(0.0, 80.0);
                    }
                    var clouds = (Map<String, Number>) point.get("cloudCover");
                    assertThat(clouds.values()).allSatisfy(okta -> assertThat(okta.intValue()).isBetween(0, 8));
                }
            }
        });
    }

    private static String hour(Instant time) {
        return time.toString().substring(0, 13) + "Z";
    }
}
