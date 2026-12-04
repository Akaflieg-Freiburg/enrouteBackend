package de.akaflieg_freiburg.enroute.backend.weather.importer;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import de.akaflieg_freiburg.enroute.backend.weather.dwd.DwdClient;
import de.akaflieg_freiburg.enroute.backend.weather.dwd.DwdVariable;
import java.time.Instant;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class RunFinderTest {

    private static final DwdVariable CLCH = DwdVariable.singleLevel("CLCH");
    private static final DwdVariable U = DwdVariable.pressureLevel("U", 850);
    private static final List<DwdVariable> VARIABLES = List.of(CLCH, U);
    private static final Instant RUN_06 = Instant.parse("2026-11-28T06:00:00Z");
    private static final Instant RUN_09 = Instant.parse("2026-11-28T09:00:00Z");
    private static final Instant RUN_10 = Instant.parse("2026-11-28T10:00:00Z");

    private final DwdClient client = mock(DwdClient.class);
    private final RunFinder runFinder = new RunFinder(client);
    /** Simulated server: directory path -> names listed in it. */
    private final Map<String, Set<String>> server = new HashMap<>();

    @BeforeEach
    void serveFromMap() {
        when(client.list(anyString())).thenAnswer(call -> Optional.ofNullable(server.get(call.<String>getArgument(0))));
    }

    @Test
    void findsNewestCompleteRun() {
        publish(RUN_06, 12, VARIABLES);
        publish(RUN_09, 12, VARIABLES);

        assertThat(runFinder.findNewestCompleteRun(VARIABLES, 12, null)).contains(RUN_09);
    }

    @Test
    void doesNotAssumeARunSchedule() {
        publish(RUN_09, 12, VARIABLES);
        publish(RUN_10, 12, VARIABLES);

        assertThat(runFinder.findNewestCompleteRun(VARIABLES, 12, null)).contains(RUN_10);
    }

    @Test
    void ignoresIncompleteRun() {
        publish(RUN_06, 12, VARIABLES);
        publish(RUN_09, 5, VARIABLES);

        assertThat(runFinder.findNewestCompleteRun(VARIABLES, 12, null)).contains(RUN_06);
    }

    @Test
    void ignoresRunWithMissingVariable() {
        publish(RUN_06, 12, VARIABLES);
        publish(RUN_09, 12, List.of(CLCH));

        assertThat(runFinder.findNewestCompleteRun(VARIABLES, 12, null)).contains(RUN_06);
    }

    @Test
    void ignoresRunWithoutCellCoordinates() {
        publish(RUN_06, 12, VARIABLES);
        publish(RUN_09, 12, VARIABLES);
        server.remove(DwdVariable.CELL_LONGITUDE.stepListingPath(RUN_09));

        assertThat(runFinder.findNewestCompleteRun(VARIABLES, 12, null)).contains(RUN_06);
    }

    @Test
    void nothingNewerThanCurrentRun() {
        publish(RUN_09, 12, VARIABLES);

        assertThat(runFinder.findNewestCompleteRun(VARIABLES, 12, RUN_09)).isEmpty();
    }

    @Test
    void nothingPublished() {
        assertThat(runFinder.findNewestCompleteRun(VARIABLES, 12, null)).isEmpty();
    }

    private void publish(Instant run, int lastStep, List<DwdVariable> variables) {
        for (DwdVariable variable : variables) {
            addSteps(variable, run, lastStep);
        }
        addSteps(DwdVariable.CELL_LATITUDE, run, 0);
        addSteps(DwdVariable.CELL_LONGITUDE, run, 0);
    }

    private void addSteps(DwdVariable variable, Instant run, int lastStep) {
        String runDirectory = variable.stepListingPath(run).replace(variable.runListingPath(), "").replace("/s/", "");
        server.computeIfAbsent(variable.runListingPath(), path -> new HashSet<>()).add(runDirectory);
        Set<String> files = server.computeIfAbsent(variable.stepListingPath(run), path -> new HashSet<>());
        for (int step = 0; step <= lastStep; step++) {
            files.add(DwdVariable.stepFileName(step));
        }
    }
}
