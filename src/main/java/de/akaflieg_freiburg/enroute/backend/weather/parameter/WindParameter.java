package de.akaflieg_freiburg.enroute.backend.weather.parameter;

import de.akaflieg_freiburg.enroute.backend.weather.api.model.GridPoint;
import de.akaflieg_freiburg.enroute.backend.weather.api.model.ParameterName;
import de.akaflieg_freiburg.enroute.backend.weather.api.model.Wind;
import de.akaflieg_freiburg.enroute.backend.weather.dwd.DwdVariable;
import de.akaflieg_freiburg.enroute.backend.weather.store.EncodedFields;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

/** Wind direction and speed at 10 m above ground and on several pressure levels. */
@Component
@Order(1)
public class WindParameter implements WeatherParameter {

    private static final List<Integer> PRESSURE_LEVELS_HPA = List.of(925, 850, 700, 600, 500);

    /** The DWD variables of the eastward (u) and northward (v) wind component on one level. */
    private record WindLevel(VerticalLevel level, DwdVariable u, DwdVariable v) {
        String directionKey() {
            return "wind/" + level.key() + "/direction";
        }

        String speedKey() {
            return "wind/" + level.key() + "/speed";
        }
    }

    private final List<WindLevel> windLevels;

    public WindParameter() {
        var levels = new ArrayList<WindLevel>();
        levels.add(new WindLevel(VerticalLevel.heightAboveGround(10),
                DwdVariable.singleLevel("U_10M"), DwdVariable.singleLevel("V_10M")));
        for (int hPa : PRESSURE_LEVELS_HPA) {
            levels.add(new WindLevel(VerticalLevel.pressure(hPa),
                    DwdVariable.pressureLevel("U", hPa), DwdVariable.pressureLevel("V", hPa)));
        }
        this.windLevels = List.copyOf(levels);
    }

    @Override
    public ParameterName name() {
        return ParameterName.WIND;
    }

    @Override
    public String description() {
        return "Wind direction and wind speed";
    }

    @Override
    public List<VerticalLevel> levels() {
        return windLevels.stream().map(WindLevel::level).toList();
    }

    @Override
    public List<DwdVariable> dwdVariables() {
        return windLevels.stream().flatMap(level -> Stream.of(level.u(), level.v())).toList();
    }

    @Override
    public EncodedFields encode(Map<DwdVariable, float[]> valuesByVariable) {
        var fields = new HashMap<String, byte[]>();
        for (WindLevel level : windLevels) {
            float[] u = valuesByVariable.get(level.u());
            float[] v = valuesByVariable.get(level.v());
            byte[] direction = new byte[u.length];
            byte[] speed = new byte[u.length];
            for (int i = 0; i < u.length; i++) {
                direction[i] = WindEncoding.encodeDirection(u[i], v[i]);
                speed[i] = WindEncoding.encodeSpeed(u[i], v[i]);
            }
            fields.put(level.directionKey(), direction);
            fields.put(level.speedKey(), speed);
        }
        return new EncodedFields(fields);
    }

    @Override
    public void writeTo(GridPoint point, EncodedFields fields, int index) {
        var winds = new ArrayList<Wind>(windLevels.size());
        for (WindLevel level : windLevels) {
            double speed = WindEncoding.decodeSpeed(fields.get(level.speedKey())[index]);
            Integer direction = WindEncoding.decodeDirection(fields.get(level.directionKey())[index]);
            winds.add(new Wind(level.level().toApi(), speed).windDirection(direction));
        }
        point.setWind(winds);
    }
}
