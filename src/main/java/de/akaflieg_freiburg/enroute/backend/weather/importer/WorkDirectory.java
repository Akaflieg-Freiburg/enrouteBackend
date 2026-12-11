package de.akaflieg_freiburg.enroute.backend.weather.importer;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.stream.Stream;
import lombok.extern.slf4j.Slf4j;
import org.jspecify.annotations.Nullable;

/** Temporary directory for the downloads of one import, removed with everything in it on close. */
@Slf4j
final class WorkDirectory implements AutoCloseable {

    private final Path dir;

    private WorkDirectory(Path dir) {
        this.dir = dir;
    }

    /** @param parent where to create it; {@code null} for the system's temporary directory */
    static WorkDirectory create(@Nullable Path parent) {
        try {
            if (parent == null) {
                return new WorkDirectory(Files.createTempDirectory("icon-"));
            }
            Files.createDirectories(parent);
            return new WorkDirectory(Files.createTempDirectory(parent, "icon-"));
        } catch (IOException e) {
            throw new UncheckedIOException("Cannot create temporary directory", e);
        }
    }

    Path file(String name) {
        return dir.resolve(name);
    }

    /** Frees disk space early; failures are only logged, as {@link #close()} tries again. */
    void delete(Path file) {
        try {
            Files.deleteIfExists(file);
        } catch (IOException e) {
            log.warn("Cannot delete {}", file, e);
        }
    }

    @Override
    public void close() {
        try (Stream<Path> paths = Files.walk(dir)) {
            paths.sorted(Comparator.reverseOrder()).forEach(this::delete);
        } catch (IOException e) {
            log.warn("Cannot clean up {}", dir, e);
        }
    }
}
