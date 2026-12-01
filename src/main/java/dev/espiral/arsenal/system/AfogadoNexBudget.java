package dev.espiral.arsenal.system;

/** Shared, lifetime limit for both drowned variants, persisted separately for each player. */
public final class AfogadoNexBudget {
    private static final int LIMIT = 10;
    private AfogadoNexBudget() {}
    public static boolean canAward(int previousKills) { return previousKills < LIMIT; }
    public static int nextCount(int previousKills) { return (int) Math.min(LIMIT, Math.max(0L, previousKills) + 1L); }
}
