package de.akaflieg_freiburg.enroute.backend.weather.config;

import de.akaflieg_freiburg.enroute.backend.weather.grid.GeoBox;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.nio.file.Path;
import java.time.Duration;
import org.jspecify.annotations.Nullable;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

@Validated
@ConfigurationProperties("weather")
public record WeatherProperties(
        @Valid @NotNull Dwd dwd,
        @Valid @NotNull Import importer,
        @Valid @NotNull Api api,
        /** Area to keep from the model grid. {@code null} keeps the whole grid. */
        @Nullable GeoBox area) {

    public record Dwd(
            @NotBlank String baseUrl,
            /** Directory of the model's parameters, for example {@code /weather/nwp/v1/m/icon-eu/p}. */
            @NotBlank String modelPath,
            @NotNull Duration downloadPause,
            @NotNull Duration timeout) {
    }

    public record Import(
            boolean schedulerEnabled,
            @NotNull Duration checkInterval,
            /** Forecast steps 0..lastStep (hours after the run start) are imported. */
            @Min(0) int lastStep,
            /** Directory for temporary raw files. {@code null} uses the system temp directory. */
            @Nullable Path workDir) {
    }

    public record Api(
            /** Hours after the current full hour that clients may request. */
            @Min(0) int leadHours) {
    }
}
