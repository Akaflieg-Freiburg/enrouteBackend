package de.akaflieg_freiburg.enroute.backend.weather.grid;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;

class FloatArraysTest {

    @Test
    void findsMinAndMax() {
        float[] values = {3f, -7.5f, 12f, 0f};

        assertThat(FloatArrays.min(values)).isEqualTo(-7.5f);
        assertThat(FloatArrays.max(values)).isEqualTo(12f);
    }

    @Test
    void rejectsEmptyArray() {
        assertThatThrownBy(() -> FloatArrays.min(new float[0])).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> FloatArrays.max(new float[0])).isInstanceOf(IllegalArgumentException.class);
    }
}
