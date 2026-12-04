package de.akaflieg_freiburg.enroute.backend.weather.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Instant;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class TimeSelectionTest {

    private static final Instant T10 = Instant.parse("2026-10-25T10:00:00Z");
    private static final Instant T11 = Instant.parse("2026-10-25T11:00:00Z");
    private static final Instant T13 = Instant.parse("2026-10-25T13:00:00Z");

    @ParameterizedTest
    @ValueSource(strings = {"2026-10-25T10Z", "2026-10-25T10:00Z", "2026-10-25T10:00:00Z"})
    void parsesSingleTime(String text) {
        assertThat(TimeSelection.parse(text)).containsExactly(T10);
    }

    @Test
    void parsesInclusiveRange() {
        assertThat(TimeSelection.parse("2026-10-25T10Z..2026-10-25T13Z"))
                .containsExactly(T10, T11, Instant.parse("2026-10-25T12:00:00Z"), T13);
    }

    @Test
    void rangeMayCrossMidnight() {
        assertThat(TimeSelection.parse("2026-10-25T23Z..2026-10-26T01Z")).hasSize(3);
    }

    @Test
    void rangeOfOneHour() {
        assertThat(TimeSelection.parse("2026-10-25T10Z..2026-10-25T10Z")).containsExactly(T10);
    }

    @Test
    void listIsSortedWithoutDuplicates() {
        assertThat(TimeSelection.parse("2026-10-25T13Z,2026-10-25T10Z,2026-10-25T13Z")).containsExactly(T10, T13);
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "", "3", "0..6", "2026-10-25", "2026-10-25T10", "2026-10-25T10:30Z", "2026-10-25T10:00:01Z",
            "2026-10-25T24Z", "2026-02-30T10Z", "2026-10-25T10+01:00", "2026-10-25T10Z,", ",2026-10-25T10Z",
            "2026-10-25T10Z..", "2026-10-25T10Z..2026-10-25T11Z..2026-10-25T12Z",
            "2026-10-25T10Z..2026-10-25T11Z,2026-10-25T12Z"})
    void rejectsInvalidNotation(String text) {
        assertThatThrownBy(() -> TimeSelection.parse(text)).isInstanceOf(InvalidRequestException.class);
    }

    @Test
    void rejectsReversedRange() {
        assertThatThrownBy(() -> TimeSelection.parse("2026-10-25T13Z..2026-10-25T10Z"))
                .isInstanceOf(InvalidRequestException.class);
    }

    @Test
    void rejectsHugeRange() {
        assertThatThrownBy(() -> TimeSelection.parse("2026-01-01T00Z..2027-01-01T00Z"))
                .isInstanceOf(InvalidRequestException.class);
    }
}
