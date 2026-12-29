package dev.espiral.arsenal.client;

public final class NexHudRegression {
    public static void main(String[] args) {
        NexHudState state = new NexHudState();
        require(!state.visible(1_000), "HUD hidden before a kill");
        state.show(35, 1_000);
        require(state.nex() == 35 && state.filledWidth(182) == 63, "NEX value and fill");
        require(state.visible(1_000) && state.visible(10_999), "visible for the full ten seconds");
        require(!state.visible(11_000), "expires at ten seconds");
        state.show(35, 20_000);
        state.show(35, 25_000);
        require(state.visible(34_999) && !state.visible(35_000),
                "another kill restarts the timer even without increasing NEX");
        for (int nex = 0; nex <= 99; nex++) {
            state.show(nex, 40_000);
            require(state.visible(40_000), "zero and maximum NEX still show the HUD");
            require(state.filledWidth(182) == 182 * nex / 100, "fill follows NEX percentage");
        }
        state.show(Integer.MAX_VALUE, 40_000);
        require(state.nex() == 99, "upper bound");
        state.show(-1, 40_000);
        require(state.nex() == 0 && state.filledWidth(182) == 0, "lower bound");
        state.clear();
        require(!state.visible(40_001), "disconnect/death clears the HUD");
        require(!state.pinned(), "always-on mode defaults off");
        state.update(60);
        state.togglePinned();
        require(state.visible(Long.MAX_VALUE) && state.filledWidth(182) == 109,
                "pinned NEX stays visible without triggering a kill timer");
        state.update(61);
        require(state.nex() == 61, "server sync updates pinned bar");
        state.clear();
        require(state.pinned(), "death/disconnect retains the selected session display mode");
        state.togglePinned();
        require(!state.visible(50_000), "second press restores XP after transient feedback expires");
        System.out.println("PASS: 10-second timeout, repeated kills, unchanged NEX, 0..99% fill, bounds and cleanup");
    }

    private static void require(boolean value, String message) {
        if (!value) throw new AssertionError(message);
    }
}
