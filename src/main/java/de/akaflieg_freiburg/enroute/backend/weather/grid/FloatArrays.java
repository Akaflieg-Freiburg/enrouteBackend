package de.akaflieg_freiburg.enroute.backend.weather.grid;

import lombok.experimental.UtilityClass;

/** Min and max of float arrays, which neither the JDK nor Spring offer. */
@UtilityClass
class FloatArrays {
    static float min(float[] values) {
        requireNotEmpty(values);
        float min = Float.POSITIVE_INFINITY;
        for (float value : values) {
            min = Math.min(min, value);
        }
        return min;
    }

    static float max(float[] values) {
        requireNotEmpty(values);
        float max = Float.NEGATIVE_INFINITY;
        for (float value : values) {
            max = Math.max(max, value);
        }
        return max;
    }

    private static void requireNotEmpty(float[] values) {
        if (values.length == 0) {
            throw new IllegalArgumentException("Array is empty");
        }
    }
}
