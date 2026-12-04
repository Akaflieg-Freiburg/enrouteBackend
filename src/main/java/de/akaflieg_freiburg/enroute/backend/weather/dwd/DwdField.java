package de.akaflieg_freiburg.enroute.backend.weather.dwd;

import java.time.Instant;

/**
 * Values of one variable at one time on the DWD grid, one value per cell.
 *
 * @param gridUuid identifies the cell layout the values belong to
 */
public record DwdField(String gridUuid, float[] values, Instant runTime, Instant validTime) {
}
