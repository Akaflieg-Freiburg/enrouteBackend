package de.akaflieg_freiburg.enroute.backend.weather.mock;

import java.nio.file.Path;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.utility.MountableFile;
import org.wiremock.integrations.testcontainers.WireMockContainer;

/** Singleton container: started on first use, shared by all tests, removed when the JVM exits. */
final class DwdMockContainer {

    private static final String IMAGE = "wiremock/wiremock:3.13.2";
    private static final Path MOCK_DIR = Path.of("mock/dwd");
    /** The mock data holds forecast steps 0..6 only. */
    private static final int MOCK_LAST_STEP = 6;

    static final WireMockContainer DWD_MOCK = new WireMockContainer(IMAGE)
            .withCopyFileToContainer(MountableFile.forHostPath(MOCK_DIR.resolve("mappings")), "/home/wiremock/mappings")
            .withCopyFileToContainer(MountableFile.forHostPath(MOCK_DIR.resolve("__files")), "/home/wiremock/__files");

    static {
        DWD_MOCK.start();
    }

    private DwdMockContainer() {
    }

    @DynamicPropertySource
    static void dwdProperties(DynamicPropertyRegistry registry) {
        registry.add("weather.dwd.base-url", DWD_MOCK::getBaseUrl);
        registry.add("weather.dwd.download-pause", () -> "0ms");
        registry.add("weather.importer.last-step", () -> MOCK_LAST_STEP);
    }
}
