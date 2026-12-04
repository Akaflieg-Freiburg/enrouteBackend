package de.akaflieg_freiburg.enroute.backend.weather.service;

/** The requested tile or time is not available. */
public class NotFoundException extends RuntimeException {

    public NotFoundException(String message) {
        super(message);
    }
}
