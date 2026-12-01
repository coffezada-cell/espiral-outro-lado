package dev.espiral.arsenal.client;

public final class ClientEffortState {
    private static int current = 2;
    private static int maximum = 2;

    private ClientEffortState() {
    }

    public static void update(int newCurrent, int newMaximum) {
        current = Math.max(0, newCurrent);
        maximum = Math.max(2, newMaximum);
    }

    public static int current() {
        return current;
    }

    public static int maximum() {
        return maximum;
    }
}
