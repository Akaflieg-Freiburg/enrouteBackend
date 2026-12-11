package de.akaflieg_freiburg.enroute.backend.weather.parameter;

import lombok.experimental.UtilityClass;
import org.jspecify.annotations.Nullable;

/**
 * One-byte encoding of wind. Speed in steps of 0.5 m/s (0–127.5 m/s). Direction in tens of
 * degrees, 1–36 with 36 = north, 0 = calm. Calm means the speed rounds to 0.
 */
@UtilityClass
public class WindEncoding {

    private static final int MAX_SPEED_STEPS = 255;
    private static final int CALM = 0;

    public static byte encodeSpeed(double u, double v) {
        return (byte) speedSteps(u, v);
    }

    public static byte encodeDirection(double u, double v) {
        if (speedSteps(u, v) == 0) {
            return CALM;
        }
        double degrees = (270 - Math.toDegrees(Math.atan2(v, u))) % 360;
        if (degrees < 0) {
            degrees += 360;
        }
        int tens = (int) Math.round(degrees / 10);
        return (byte) (tens == 0 ? 36 : tens);
    }

    public static double decodeSpeed(byte encoded) {
        return Byte.toUnsignedInt(encoded) / 2.0;
    }

    public static @Nullable Integer decodeDirection(byte encoded) {
        int tens = Byte.toUnsignedInt(encoded);
        return tens == CALM ? null : tens * 10;
    }

    private static int speedSteps(double u, double v) {
        return (int) Math.min(MAX_SPEED_STEPS, Math.round(Math.hypot(u, v) * 2));
    }
}
