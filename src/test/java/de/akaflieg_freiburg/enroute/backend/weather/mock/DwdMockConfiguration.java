package de.akaflieg_freiburg.enroute.backend.weather.mock;

import de.akaflieg_freiburg.enroute.backend.weather.store.CurrentRunStore;
import java.time.Clock;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.testcontainers.context.ImportTestcontainers;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;

/**
 * Runs the service against the DWD mock: starts the mock container and makes its old run look
 * current. Used by {@link WithDwdMock} tests and by {@code ./gradlew bootTestRun}.
 */
@TestConfiguration(proxyBeanMethods = false)
@ImportTestcontainers(DwdMockContainer.class)
public class DwdMockConfiguration {

    @Bean
    @Primary
    CurrentRunStore timeShiftingRunStore(Clock clock) {
        return new TimeShiftingRunStore(clock);
    }
}
