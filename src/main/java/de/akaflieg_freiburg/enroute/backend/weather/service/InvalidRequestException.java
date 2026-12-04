package de.akaflieg_freiburg.enroute.backend.weather.service;

/** The request is malformed, for example an invalid tile ID or time notation. */
public class InvalidRequestException extends RuntimeException {

    public InvalidRequestException(String message) {
        super(message);
    }
}
