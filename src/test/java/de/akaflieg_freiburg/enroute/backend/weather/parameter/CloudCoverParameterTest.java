package de.akaflieg_freiburg.enroute.backend.weather.parameter;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class CloudCoverParameterTest {

    @ParameterizedTest
    @CsvSource({
            "0,     0",   "6.2, 0",    " 6.25, 1",
            "12.5,  1",   "50,  4",    " 93.7, 7",
            "93.75, 8",   "100, 8",    "100.4, 8",
            "-0.1, 0"
    })
    void percentToOktas(double percent, int oktas) {
        assertThat(CloudCoverParameter.toOktas(percent)).isEqualTo((byte) oktas);
    }
}
