package dev.espiral.arsenal.system;

import java.util.function.BooleanSupplier;

/** Bounded acceleration of the vanilla cooking operation; stops immediately if output cannot fit. */
public final class TemporalCookingBatch {
    private TemporalCookingBatch() {}

    public static int finish(int inputCount, BooleanSupplier cookOne, Runnable recordRecipe) {
        int cooked = 0;
        int limit = Math.min(64, Math.max(0, inputCount));
        while (cooked < limit && cookOne.getAsBoolean()) {
            recordRecipe.run();
            cooked++;
        }
        return cooked;
    }
}
