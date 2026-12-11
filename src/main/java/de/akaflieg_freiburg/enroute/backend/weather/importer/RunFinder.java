package de.akaflieg_freiburg.enroute.backend.weather.importer;

import de.akaflieg_freiburg.enroute.backend.weather.dwd.DwdClient;
import de.akaflieg_freiburg.enroute.backend.weather.dwd.DwdVariable;
import java.time.Instant;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Component;

/** Finds the newest run whose files are all on the server, relying only on what the server lists. */
@Slf4j
@Component
@RequiredArgsConstructor
public class RunFinder {

    private final DwdClient client;

    /**
     * @param variables variables that must be present for every step
     * @param lastStep  steps 0..lastStep must be present
     * @param newerThan only runs after this time count; {@code null} accepts any run
     */
    public Optional<Instant> findNewestCompleteRun(List<DwdVariable> variables, int lastStep,
                                                   @Nullable Instant newerThan) {
        // Any variable works for finding candidates: a complete run has files of all of them.
        return listRuns(variables.getFirst()).stream()
                .filter(run -> newerThan == null || run.isAfter(newerThan))
                .sorted(Comparator.reverseOrder())
                .filter(run -> isComplete(run, variables, lastStep))
                .findFirst();
    }

    private List<Instant> listRuns(DwdVariable variable) {
        String path = variable.runListingPath();
        return client.list(path).orElse(Set.of()).stream()
                .flatMap(name -> {
                    Optional<Instant> run = DwdVariable.parseRunDirectory(name);
                    if (run.isEmpty()) {
                        log.debug("Skipping {} in {}: not a run directory", name, path);
                    }
                    return run.stream();
                })
                .toList();
    }

    private boolean isComplete(Instant run, List<DwdVariable> variables, int lastStep) {
        // The run processor needs the cell coordinates, which are published for step 0 only.
        if (!hasSteps(run, DwdVariable.CELL_LATITUDE, 0) || !hasSteps(run, DwdVariable.CELL_LONGITUDE, 0)) {
            return false;
        }
        for (DwdVariable variable : variables) {
            if (!hasSteps(run, variable, lastStep)) {
                return false;
            }
        }
        return true;
    }

    private boolean hasSteps(Instant run, DwdVariable variable, int lastStep) {
        Set<String> files = client.list(variable.stepListingPath(run)).orElse(Set.of());
        for (int step = 0; step <= lastStep; step++) {
            if (!files.contains(DwdVariable.stepFileName(step))) {
                return false;
            }
        }
        return true;
    }
}
