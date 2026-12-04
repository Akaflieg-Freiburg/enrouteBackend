package de.akaflieg_freiburg.enroute.backend.weather.parameter;

import de.akaflieg_freiburg.enroute.backend.weather.api.model.GridPoint;
import de.akaflieg_freiburg.enroute.backend.weather.api.model.ParameterName;
import de.akaflieg_freiburg.enroute.backend.weather.dwd.DwdVariable;
import de.akaflieg_freiburg.enroute.backend.weather.store.EncodedFields;
import java.util.List;
import java.util.Map;

/**
 * A weather parameter offered by the API. Covers the whole path from DWD variables to the stored
 * bytes and the JSON output, so a new parameter is one new implementation.
 */
public interface WeatherParameter {

    ParameterName name();

    String description();

    /** Levels the parameter is given for; empty if it has no selectable levels. */
    List<VerticalLevel> levels();

    /** DWD variables needed per forecast hour. */
    List<DwdVariable> dwdVariables();

    /**
     * Encodes the values of all {@link #dwdVariables()} of one forecast hour, one byte per grid
     * point. Only this parameter reads the result back, in {@link #writeTo}.
     */
    EncodedFields encode(Map<DwdVariable, float[]> valuesByVariable);

    /** Writes this parameter's values at grid point {@code index} into the API {@code point}. */
    void writeTo(GridPoint point, EncodedFields fields, int index);
}
