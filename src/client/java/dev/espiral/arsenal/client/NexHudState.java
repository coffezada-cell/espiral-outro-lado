package dev.espiral.arsenal.client;

/** Client display preferences and transient feedback; progression remains server-authoritative. */
final class NexHudState {
    static final long DISPLAY_MILLIS = 10_000L;
    private int nex;
    private long visibleUntil;
    private boolean pinned;

    void update(int value) { nex = Math.max(0, Math.min(99, value)); }
    void togglePinned() { pinned = !pinned; }
    boolean pinned() { return pinned; }

    void show(int value, long now) {
        update(value);
        visibleUntil = now + DISPLAY_MILLIS;
    }

    boolean visible(long now) { return pinned || visibleUntil != 0 && now < visibleUntil; }
    int nex() { return nex; }
    int filledWidth(int width) { return Math.max(0, width) * nex / 100; }
    void clear() { nex = 0; visibleUntil = 0; }
}
