package dev.espiral.arsenal.system;

/** Pure progression rule: one purchase at each of four NEX thresholds. */
public final class TranscendProgress {
    private TranscendProgress() {}
    public static int availablePoints(int nex, int spent) {
        int granted = (nex >= 35 ? 1 : 0) + (nex >= 50 ? 1 : 0)
                + (nex >= 75 ? 1 : 0) + (nex >= 90 ? 1 : 0);
        return Math.max(0, granted - Math.max(0, spent));
    }
}
