package de.akaflieg_freiburg.enroute.backend.weather.parameter;

import de.akaflieg_freiburg.enroute.backend.weather.api.model.CloudCover;
import de.akaflieg_freiburg.enroute.backend.weather.api.model.GridPoint;
import de.akaflieg_freiburg.enroute.backend.weather.api.model.ParameterName;
import de.akaflieg_freiburg.enroute.backend.weather.dwd.DwdVariable;
import de.akaflieg_freiburg.enroute.backend.weather.store.EncodedFields;
import java.util.List;
import java.util.Map;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

/** Cloud cover of the low, medium and high layer, stored in oktas. */
@Component
@Order(2)
public class CloudCoverParameter implements WeatherParameter {

    private static final DwdVariable LOW = DwdVariable.singleLevel("CLCL");
    private static final DwdVariable MEDIUM = DwdVariable.singleLevel("CLCM");
    private static final DwdVariable HIGH = DwdVariable.singleLevel("CLCH");

    @Override
    public ParameterName name() {
        return ParameterName.CLOUD_COVER;
    }

    @Override
    public String description() {
        return "Cloud cover of the low, medium and high cloud layer, in oktas";
    }

    @Override
    public List<VerticalLevel> levels() {
        return List.of();
    }

    @Override
    public List<DwdVariable> dwdVariables() {
        return List.of(LOW, MEDIUM, HIGH);
    }

    @Override
    public EncodedFields encode(Map<DwdVariable, float[]> valuesByVariable) {
        return new EncodedFields(Map.of(
                key(LOW), toOktas(valuesByVariable.get(LOW)),
                key(MEDIUM), toOktas(valuesByVariable.get(MEDIUM)),
                key(HIGH), toOktas(valuesByVariable.get(HIGH))));
    }

    @Override
    public void writeTo(GridPoint point, EncodedFields fields, int index) {
        point.setCloudCover(new CloudCover(
                (int) fields.get(key(LOW))[index],
                (int) fields.get(key(MEDIUM))[index],
                (int) fields.get(key(HIGH))[index]));
    }

    /** Percent to oktas: {@code round(percent / 12.5)}, limited to 0–8. */
    public static byte toOktas(double percent) {
        return (byte) Math.clamp(Math.round(percent / 12.5), 0, 8);
    }

    private static byte[] toOktas(float[] percent) {
        byte[] oktas = new byte[percent.length];
        for (int i = 0; i < percent.length; i++) {
            oktas[i] = toOktas(percent[i]);
        }
        return oktas;
    }

    private static String key(DwdVariable variable) {
        return "cloudCover/" + variable.name();
    }
}
