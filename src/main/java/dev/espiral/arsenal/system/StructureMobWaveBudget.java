package dev.espiral.arsenal.system;

/** Counts new wave entitlements, never refilling waves already assigned to other visitors. */
final class StructureMobWaveBudget {
    private StructureMobWaveBudget() {}

    static int additionalMobs(int authoredCount, int newVisitors, int livingCount,
                              boolean baselineClaimed, boolean miniboss) {
        if (authoredCount <= 0 || newVisitors <= 0) return 0;
        if (miniboss) return livingCount > 0 ? 0 : 1;
        // World generation supplies one initial wave. Only the first group can claim it.
        int initialWave = baselineClaimed ? 0 : Math.min(authoredCount, Math.max(0, livingCount));
        return Math.max(0, authoredCount * newVisitors - initialWave);
    }
}
