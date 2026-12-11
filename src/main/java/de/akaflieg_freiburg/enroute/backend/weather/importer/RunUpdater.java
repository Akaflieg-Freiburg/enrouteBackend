package de.akaflieg_freiburg.enroute.backend.weather.importer;

import de.akaflieg_freiburg.enroute.backend.weather.config.WeatherProperties;
import de.akaflieg_freiburg.enroute.backend.weather.dwd.DwdVariable;
import de.akaflieg_freiburg.enroute.backend.weather.parameter.WeatherParameter;
import de.akaflieg_freiburg.enroute.backend.weather.store.CurrentRunStore;
import de.akaflieg_freiburg.enroute.backend.weather.store.ModelRun;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

/** Keeps the served run up to date: finds a newer complete run on the DWD server, processes it and publishes it. */
@Service
@RequiredArgsConstructor
@Slf4j
public class RunUpdater {

    private final RunFinder runFinder;
    private final RunProcessor runProcessor;
    private final CurrentRunStore store;
    private final List<WeatherParameter> parameters;
    private final WeatherProperties properties;

    /** @return the newly published run, or empty if there was nothing newer */
    public synchronized Optional<ModelRun> importNewestRun() {
        List<DwdVariable> relevantVariables = parameters.stream()
                .flatMap(p -> p.dwdVariables().stream())
                .toList();
        Instant currentRunTime = store.currentRun()
                .map(ModelRun::runTime)
                .orElse(null);
        int lastStep = properties.importer().lastStep();
        Optional<Instant> newestRun = runFinder.findNewestCompleteRun(relevantVariables, lastStep, currentRunTime);
        if (newestRun.isEmpty()) {
            log.info("No newer complete run than {}", currentRunTime);
            return Optional.empty();
        }
        log.info("Importing run {} (steps 0..{})", newestRun.get(), lastStep);
        ModelRun run = runProcessor.process(newestRun.get(), lastStep);
        store.publish(run);
        log.info("Published run {}", run.runTime());
        return Optional.of(run);
    }
}
