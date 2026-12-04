package de.akaflieg_freiburg.enroute.backend.weather.store;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Encoded values of one forecast hour: one byte per grid point and field. The keys, such as
 * {@code wind/850hPa/speed}, are chosen by the weather parameter that writes and reads them.
 */
public record EncodedFields(Map<String, byte[]> byKey) {

    public EncodedFields {
        byKey = Map.copyOf(byKey);
    }

    /** Merges the fields of several parameters; a key may only occur once. */
    public static EncodedFields combine(List<EncodedFields> parts) {
        var merged = new HashMap<String, byte[]>();
        for (EncodedFields part : parts) {
            for (var field : part.byKey().entrySet()) {
                if (merged.putIfAbsent(field.getKey(), field.getValue()) != null) {
                    throw new IllegalArgumentException("Field " + field.getKey() + " exists twice");
                }
            }
        }
        return new EncodedFields(merged);
    }

    public byte[] get(String key) {
        byte[] values = byKey.get(key);
        if (values == null) {
            throw new IllegalArgumentException("No field " + key);
        }
        return values;
    }
}
