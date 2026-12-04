package de.akaflieg_freiburg.enroute.backend.weather.web;

import static org.assertj.core.api.Assertions.assertThat;

import com.atlassian.oai.validator.OpenApiInteractionValidator;
import com.atlassian.oai.validator.model.Request;
import com.atlassian.oai.validator.model.SimpleResponse;
import de.akaflieg_freiburg.enroute.backend.weather.TestRuns;
import de.akaflieg_freiburg.enroute.backend.weather.parameter.WeatherParameter;
import de.akaflieg_freiburg.enroute.backend.weather.store.CurrentRunStore;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.test.web.servlet.assertj.MvcTestResult;

@SpringBootTest(properties = "weather.importer.scheduler-enabled=false")
@AutoConfigureMockMvc
class WeatherApiTest {

    private static final Instant RUN = Instant.parse("2026-10-25T06:00:00Z");
    private static final String NOW = "2026-10-25T09:42:00Z";
    private static final String TILE = "/weather-api/v1/tiles/N47E007/times/";

    private static final OpenApiInteractionValidator VALIDATOR = OpenApiInteractionValidator
            .createForSpecificationUrl("openapi/weather-api.yaml")
            .withBasePathOverride("/weather-api/v1")
            .build();

    @TestConfiguration
    static class FixedClock {
        @Bean
        @Primary
        Clock fixedClock() {
            return Clock.fixed(Instant.parse(NOW), ZoneOffset.UTC);
        }
    }

    @Autowired
    private MockMvcTester mvc;
    @Autowired
    private CurrentRunStore store;
    @Autowired
    private List<WeatherParameter> parameters;

    @Test
    void tileResponseMatchesSchema() throws Exception {
        store.publish(TestRuns.run(RUN, 12, parameters, 5));
        String path = TILE + "2026-10-25T09Z..2026-10-25T15Z";

        MvcTestResult result = mvc.get().uri(path).exchange();

        assertThat(result).hasStatusOk().hasContentType(MediaType.APPLICATION_JSON);
        assertMatchesSchema("/tiles/N47E007/times/2026-10-25T09Z..2026-10-25T15Z", result);
        assertThat(result).bodyJson().extractingPath("$.timeSlices.length()").isEqualTo(7);
        assertThat(result).bodyJson().extractingPath("$.source.name").isEqualTo("Deutscher Wetterdienst (DWD)");
    }

    @Test
    void availabilityMatchesSchema() throws Exception {
        store.publish(TestRuns.run(RUN, 12, parameters, 5));

        MvcTestResult result = mvc.get().uri("/weather-api/v1/availability").exchange();

        assertThat(result).hasStatusOk();
        assertMatchesSchema("/availability", result);
        assertThat(result).bodyJson().extractingPath("$.availableTimes.from").isEqualTo("2026-10-25T09:00:00Z");
        assertThat(result).bodyJson().extractingPath("$.availableParameters[1]").asMap().doesNotContainKey("levels");
    }

    @Test
    void calmWindHasNullDirectionAndUnrequestedParametersAreOmitted() throws Exception {
        store.publish(TestRuns.run(RUN, 12, parameters, 0));

        MvcTestResult result = mvc.get().uri(TILE + "2026-10-25T09Z?parameters=wind").exchange();

        assertThat(result).hasStatusOk();
        assertMatchesSchema("/tiles/N47E007/times/2026-10-25T09Z", result);
        String body = result.getResponse().getContentAsString();
        assertThat(body).contains("\"windDirection\":null").doesNotContain("cloudCover");
    }

    @Test
    void onlyCloudCover() throws Exception {
        store.publish(TestRuns.run(RUN, 12, parameters, 50));

        MvcTestResult result = mvc.get().uri(TILE + "2026-10-25T09Z?parameters=cloudCover").exchange();

        assertThat(result).hasStatusOk();
        assertThat(result).bodyJson().extractingPath("$.timeSlices[0].gridPoints[0].cloudCover.low").isEqualTo(4);
        assertThat(result.getResponse().getContentAsString()).doesNotContain("\"wind\"");
    }

    @Test
    void badRequests() {
        store.publish(TestRuns.run(RUN, 12, parameters, 5));

        assertProblem("/weather-api/v1/tiles/X47E007/times/2026-10-25T09Z", HttpStatus.BAD_REQUEST);
        assertProblem("/weather-api/v1/tiles/S00E007/times/2026-10-25T09Z", HttpStatus.BAD_REQUEST);
        assertProblem(TILE + "0..6", HttpStatus.BAD_REQUEST);
        assertProblem(TILE + "2026-10-25T12Z..2026-10-25T09Z", HttpStatus.BAD_REQUEST);
        assertProblem(TILE + "2026-10-25T09Z?parameters=ceiling", HttpStatus.BAD_REQUEST);
    }

    @Test
    void notFound() {
        store.publish(TestRuns.run(RUN, 12, parameters, 5));

        assertProblem("/weather-api/v1/tiles/N52E013/times/2026-10-25T09Z", HttpStatus.NOT_FOUND);
        assertProblem(TILE + "2026-10-25T16Z", HttpStatus.NOT_FOUND);
        assertProblem(TILE + "2026-10-25T08Z", HttpStatus.NOT_FOUND);
    }

    @Test
    void serviceUnavailableWithoutCurrentData() {
        store.publish(TestRuns.run(Instant.parse("2026-10-24T06:00:00Z"), 12, parameters, 5));

        assertProblem(TILE + "2026-10-25T09Z", HttpStatus.SERVICE_UNAVAILABLE);
        assertProblem("/weather-api/v1/availability", HttpStatus.SERVICE_UNAVAILABLE);
    }

    @Test
    void healthIsUp() {
        assertThat(mvc.get().uri("/actuator/health").exchange())
                .hasStatusOk()
                .bodyJson().extractingPath("$.status").isEqualTo("UP");
    }

    @Test
    void swaggerUiShowsOpenApiFile() {
        assertThat(mvc.get().uri("/openapi/weather-api.yaml").exchange())
                .hasStatusOk()
                .bodyText().contains("title: Enroute Weather API");
        assertThat(mvc.get().uri("/swagger-ui.html").exchange())
                .hasStatusOk()
                .bodyText().contains("/openapi/weather-api.yaml");
        assertThat(mvc.get().uri("/webjars/swagger-ui/swagger-ui-bundle.js").exchange()).hasStatusOk();
    }

    private void assertProblem(String uri, HttpStatus status) {
        MvcTestResult result = mvc.get().uri(uri).exchange();
        assertThat(result).hasStatus(status).hasContentType(MediaType.APPLICATION_PROBLEM_JSON);
        assertThat(result).bodyJson().extractingPath("$.status").isEqualTo(status.value());
    }

    private static void assertMatchesSchema(String apiPath, MvcTestResult result) throws Exception {
        var response = SimpleResponse.Builder.status(result.getResponse().getStatus())
                .withContentType(result.getResponse().getContentType())
                .withBody(result.getResponse().getContentAsString())
                .build();
        var report = VALIDATOR.validateResponse("/weather-api/v1" + apiPath, Request.Method.GET, response);
        assertThat(report.getMessages()).isEmpty();
    }
}
