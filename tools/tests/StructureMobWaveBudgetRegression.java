package dev.espiral.arsenal.system;

public final class StructureMobWaveBudgetRegression {
    public static void main(String[] args) {
        expect(0, 5, 1, 5, false, false); // First player uses the generated wave.
        expect(5, 5, 2, 5, false, false); // First pair gets two waves total.
        expect(10, 5, 2, 0, false, false); // Empty initial structure.
        expect(5, 5, 1, 0, true, false); // Third player after the pair cleared everything.
        expect(5, 5, 1, 10, true, false); // Third player while the pair's mobs are alive.
        expect(10, 5, 2, 0, true, false); // Two newcomers, regardless of old visitors present.
        expect(0, 5, 0, 0, true, false); // Old visitors alone never refill a wave.
        expect(5, 5, 1, 0, true, false); // Persistent baseline, even when old visitors left.
        expect(0, 1, 3, 1, true, true); // Still only one living miniboss.
        expect(1, 1, 3, 0, true, true);
        System.out.println("PASS: initial group, incremental arrivals, survivors, empty waves and miniboss limit");
    }

    private static void expect(int expected, int authored, int visitors, int living,
                               boolean claimed, boolean miniboss) {
        int actual = StructureMobWaveBudget.additionalMobs(authored, visitors, living, claimed, miniboss);
        if (actual != expected) throw new AssertionError("Expected " + expected + ", got " + actual);
    }
}
