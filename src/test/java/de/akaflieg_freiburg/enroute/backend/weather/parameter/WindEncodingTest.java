package de.akaflieg_freiburg.enroute.backend.weather.parameter;

import static de.akaflieg_freiburg.enroute.backend.weather.parameter.WindEncoding.decodeDirection;
import static de.akaflieg_freiburg.enroute.backend.weather.parameter.WindEncoding.decodeSpeed;
import static de.akaflieg_freiburg.enroute.backend.weather.parameter.WindEncoding.encodeDirection;
import static de.akaflieg_freiburg.enroute.backend.weather.parameter.WindEncoding.encodeSpeed;
import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class WindEncodingTest {

    /** u is positive towards east, v towards north; direction is where the wind comes from. */
    @ParameterizedTest
    @CsvSource({
            "0, -5, 360",   // from north
            "-5, 0, 90",    // from east
            "0, 5, 180",    // from south
            "5, 0, 270",    // from west
    })
    void mainDirections(double u, double v, int expected) {
        assertThat(decodeDirection(encodeDirection(u, v))).isEqualTo(expected);
    }

    @Test
    void roundsDirectionToTens() {
        // from 244° → 240, from 246° → 250
        assertThat(decodeDirection(encodeDirection(fromDirection(244).u, fromDirection(244).v))).isEqualTo(240);
        assertThat(decodeDirection(encodeDirection(fromDirection(246).u, fromDirection(246).v))).isEqualTo(250);
    }

    @Test
    void directionNearNorthBecomes360() {
        var w = fromDirection(357);
        assertThat(encodeDirection(w.u, w.v)).isEqualTo((byte) 36);
        var e = fromDirection(3);
        assertThat(decodeDirection(encodeDirection(e.u, e.v))).isEqualTo(360);
    }

    @Test
    void calmHasNoDirection() {
        assertThat(encodeDirection(0, 0)).isZero();
        assertThat(decodeDirection(encodeDirection(0.1, -0.1))).isNull();
        assertThat(decodeSpeed(encodeSpeed(0.1, -0.1))).isZero();
    }

    @Test
    void justAboveCalmHasDirection() {
        assertThat(decodeSpeed(encodeSpeed(0, -0.3))).isEqualTo(0.5);
        assertThat(decodeDirection(encodeDirection(0, -0.3))).isEqualTo(360);
    }

    @Test
    void speedInHalfMetreSteps() {
        assertThat(decodeSpeed(encodeSpeed(3, 4))).isEqualTo(5.0);
        assertThat(decodeSpeed(encodeSpeed(0, 7.3))).isEqualTo(7.5);
        assertThat(decodeSpeed(encodeSpeed(0, 7.2))).isEqualTo(7.0);
    }

    @Test
    void speedIsCappedAtMaximum() {
        assertThat(decodeSpeed(encodeSpeed(200, 0))).isEqualTo(127.5);
    }

    private record Uv(double u, double v) {
    }

    private static Uv fromDirection(double degrees) {
        double rad = Math.toRadians(degrees);
        return new Uv(-10 * Math.sin(rad), -10 * Math.cos(rad));
    }
}
