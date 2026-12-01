package dev.espiral.arsenal.client;

import java.util.function.LongSupplier;

/** A sub-frame clock that ignores server time corrections and stops in the pause menu. */
final class ProjectileVisualClock {
    private final LongSupplier nanos;
    private long previous;
    private long elapsed;
    private boolean initialized;

    ProjectileVisualClock() { this(System::nanoTime); }
    ProjectileVisualClock(LongSupplier nanos) { this.nanos = nanos; }

    double now(boolean paused) {
        long current = nanos.getAsLong();
        if (initialized && !paused) elapsed += Math.max(0, current - previous);
        previous = current;
        initialized = true;
        return elapsed / 1_000_000_000.0D;
    }

    void reset() {
        initialized = false;
        elapsed = 0L;
    }
}
