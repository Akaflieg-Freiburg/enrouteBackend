package de.akaflieg_freiburg.enroute.backend.weather.store;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class EncodedFieldsTest {

    @Test
    void combineMergesParameters() {
        var wind = new EncodedFields(Map.of("wind", new byte[] {1}));
        var clouds = new EncodedFields(Map.of("clouds", new byte[] {2}));

        EncodedFields combined = EncodedFields.combine(List.of(wind, clouds));

        assertThat(combined.get("wind")).containsExactly(1);
        assertThat(combined.get("clouds")).containsExactly(2);
    }

    @Test
    void combineRejectsDuplicateKeys() {
        var first = new EncodedFields(Map.of("wind", new byte[] {1}));
        var second = new EncodedFields(Map.of("wind", new byte[] {2}));

        assertThatThrownBy(() -> EncodedFields.combine(List.of(first, second)))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void getRejectsUnknownKey() {
        assertThatThrownBy(() -> new EncodedFields(Map.of()).get("wind"))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
