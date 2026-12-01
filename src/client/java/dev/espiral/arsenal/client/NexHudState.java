package dev.espiral.arsenal.client;

/** Transient display state; NEX progression remains authoritative on the server. */
final class NexHudState {
    static final long DISPLAY_MILLIS = 10_000L;
    private int nex;
    private long visibleUntil;

    void show(int value, long now) {
        nex = Math.max(0, Math.min(99, value));
        visibleUntil = now + DISPLAY_MILLIS;
    }

    boolean visible(long now) { return visibleUntil != 0 && now < visibleUntil; }
    int nex() { return nex; }
    int filledWidth(int width) { return Math.max(0, width) * nex / 100; }
    void clear() { nex = 0; visibleUntil = 0; }
}
