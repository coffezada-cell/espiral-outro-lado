import dev.espiral.arsenal.system.TranscendProgress;

public final class TranscendProgressRegression {
    public static void main(String[] args) {
        check(0, 0, 0);
        check(34, 0, 0);
        check(35, 0, 1);
        check(50, 1, 1);
        check(75, 2, 1);
        check(90, 3, 1);
        check(99, 4, 0);
        check(35, 4, 0);
        System.out.println("PASS: four NEX power milestones; purchases never become negative");
    }

    private static void check(int nex, int spent, int expected) {
        int actual = TranscendProgress.availablePoints(nex, spent);
        if (actual != expected) throw new AssertionError(
                "NEX " + nex + ", spent " + spent + ": expected " + expected + ", got " + actual);
    }
}
