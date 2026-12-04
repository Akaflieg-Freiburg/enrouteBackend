package de.akaflieg_freiburg.enroute.backend.weather.importer;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBooleanProperty;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.Scheduled;

/** Checks for new runs right after start and then periodically. Failed imports are retried at the next check. */
@Configuration(proxyBeanMethods = false)
@EnableScheduling
@ConditionalOnBooleanProperty("weather.importer.scheduler-enabled")
@RequiredArgsConstructor
@Slf4j
public class ImportScheduler {

    private final RunUpdater runUpdater;

    @Scheduled(initialDelay = 0, fixedDelayString = "${weather.importer.check-interval}")
    public void checkForNewRun() {
        try {
            runUpdater.importNewestRun();
        } catch (RuntimeException e) {
            log.error("Import failed, retrying at the next check", e);
        }
    }
}
