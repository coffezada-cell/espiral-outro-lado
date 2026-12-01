package dev.espiral.arsenal.combat;

import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/** Per-viewer delay that resets as soon as that viewer looks away or leaves. */
public final class ContinuousGazeTracker {
    private final Map<UUID, Integer> ticks = new HashMap<>();
    private final int delay;
    private final int interval;

    public ContinuousGazeTracker(int delay, int interval) {
        if (delay < 1 || interval < 1) throw new IllegalArgumentException("Positive gaze timings required");
        this.delay = delay;
        this.interval = interval;
    }

    public boolean observe(UUID viewer) {
        int elapsed = ticks.getOrDefault(viewer, 0) + 1;
        boolean drain = elapsed >= delay && (elapsed - delay) % interval == 0;
        ticks.put(viewer, drain ? delay : elapsed);
        return drain;
    }

    public void retainViewers(Set<UUID> viewers) { ticks.keySet().retainAll(viewers); }
}
