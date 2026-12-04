package de.akaflieg_freiburg.enroute.backend;

import de.akaflieg_freiburg.enroute.backend.weather.mock.DwdMockConfiguration;
import org.springframework.boot.SpringApplication;

/**
 * Entry point for {@code ./gradlew bootTestRun}: runs the service against the DWD mock, started
 * with Testcontainers, see {@link DwdMockConfiguration}.
 */
public class TestEnrouteBackendApplication {

    public static void main(String[] args) {
        SpringApplication.from(EnrouteBackendApplication::main)
                .with(DwdMockConfiguration.class)
                .run(args);
    }
}
