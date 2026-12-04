package de.akaflieg_freiburg.enroute.backend.weather.store;

import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicReference;
import org.springframework.stereotype.Component;

@Component
public class InMemoryCurrentRunStore implements CurrentRunStore {

    private final AtomicReference<ModelRun> current = new AtomicReference<>();

    @Override
    public Optional<ModelRun> currentRun() {
        return Optional.ofNullable(current.get());
    }

    @Override
    public void publish(ModelRun run) {
        current.set(Objects.requireNonNull(run));
    }
}
