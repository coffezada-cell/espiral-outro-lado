package dev.espiral.arsenal.system;

/** One purchase at each NEX milestone, with existing purchases deducted from the total. */
public final class TranscendProgress {
    private static final int[] THRESHOLDS = {25, 35, 50, 60, 75, 90};

    private TranscendProgress() {}

    public static int nextPointNex(int nex) {
        for (int threshold : THRESHOLDS) if (nex < threshold) return threshold;
        return -1;
    }

    public static int availablePoints(int nex, int spent) {
        int granted = 0;
        for (int threshold : THRESHOLDS) if (nex >= threshold) granted++;
        return Math.max(0, granted - Math.max(0, spent));
    }
}
