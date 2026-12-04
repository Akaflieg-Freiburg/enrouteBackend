package de.akaflieg_freiburg.enroute.backend.weather.service;

/** No processed model run is available yet. */
public class NoDataAvailableException extends RuntimeException {

    public NoDataAvailableException(String message) {
        super(message);
    }
}
