package de.akaflieg_freiburg.enroute.backend.weather.web;

import lombok.experimental.UtilityClass;

/** Path prefix of the weather API. Other APIs of this service get their own prefixes. */
@UtilityClass
class WeatherApiConstants {

    static final String BASE_PATH = "/weather-api/v1";
}
