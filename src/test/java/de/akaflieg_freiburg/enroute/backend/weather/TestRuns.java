package de.akaflieg_freiburg.enroute.backend.weather;

import de.akaflieg_freiburg.enroute.backend.weather.dwd.DwdVariable;
import de.akaflieg_freiburg.enroute.backend.weather.grid.LatLonGrid;
import de.akaflieg_freiburg.enroute.backend.weather.parameter.WeatherParameter;
import de.akaflieg_freiburg.enroute.backend.weather.store.EncodedFields;
import de.akaflieg_freiburg.enroute.backend.weather.store.ModelRun;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.TreeMap;

/** Synthetic model runs for tests. */
public final class TestRuns {

    /** 46–49° N, 6–10° E at ICON-EU spacing. */
    public static final LatLonGrid GRID = new LatLonGrid(46, 6, 0.0625, 0.0625, 49, 65);

    private TestRuns() {
    }

    /** Every raw value of every variable is {@code rawValue}. */
    public static ModelRun run(Instant runTime, int lastStep, List<WeatherParameter> parameters, float rawValue) {
        var hours = new TreeMap<Instant, EncodedFields>();
        for (int step = 0; step <= lastStep; step++) {
            var encoded = new ArrayList<EncodedFields>();
            for (WeatherParameter parameter : parameters) {
                var values = new HashMap<DwdVariable, float[]>();
                for (DwdVariable variable : parameter.dwdVariables()) {
                    float[] raw = new float[GRID.size()];
                    Arrays.fill(raw, rawValue);
                    values.put(variable, raw);
                }
                encoded.add(parameter.encode(values));
            }
            hours.put(runTime.plus(Duration.ofHours(step)), EncodedFields.combine(encoded));
        }
        return new ModelRun("ICON-EU", runTime, GRID, hours);
    }
}
