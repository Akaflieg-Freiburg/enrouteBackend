package de.akaflieg_freiburg.enroute.backend.weather.store;

import java.util.Optional;

/** Holds the model run the API serves. Readers always see either the old or the new run, never a mix. */
public interface CurrentRunStore {

    Optional<ModelRun> currentRun();

    /** Replaces the current run with a completely built new one. */
    void publish(ModelRun run);
}
