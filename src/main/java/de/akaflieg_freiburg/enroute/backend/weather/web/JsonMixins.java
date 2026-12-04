package de.akaflieg_freiburg.enroute.backend.weather.web;

import com.fasterxml.jackson.annotation.JsonInclude;
import de.akaflieg_freiburg.enroute.backend.weather.api.model.GridPoint;
import de.akaflieg_freiburg.enroute.backend.weather.api.model.ParameterInfo;
import org.springframework.boot.jackson.JacksonMixin;

/**
 * Omits parameters that were not requested and absent levels. Global NON_NULL is not used because
 * {@code windDirection} must be written as {@code null} for calm wind.
 */
final class JsonMixins {

    private JsonMixins() {
    }

    @JacksonMixin(GridPoint.class)
    @JsonInclude(JsonInclude.Include.NON_NULL)
    abstract static class GridPointMixin {
    }

    @JacksonMixin(ParameterInfo.class)
    @JsonInclude(JsonInclude.Include.NON_NULL)
    abstract static class ParameterInfoMixin {
    }
}
