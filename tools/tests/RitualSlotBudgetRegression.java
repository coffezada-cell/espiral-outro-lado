import dev.espiral.arsenal.system.NexClass;
import dev.espiral.arsenal.system.RitualSlotBudget;

public final class RitualSlotBudgetRegression {
    public static void main(String[] args) {
        expect(0, 0, null, -1, false, 0);
        expect(1, 0, null, -1, true, 0);
        expect(1, 24, NexClass.COMBATENTE, -1, false, 0);
        expect(2, 25, NexClass.COMBATENTE, -1, false, 0);
        expect(5, 99, NexClass.COMBATENTE, -1, true, 0);
        expect(7, 99, NexClass.ESPECIALISTA, -1, true, 0);
        expect(11, 99, NexClass.OCULTISTA, -1, true, 0);
        expect(13, 99, NexClass.OCULTISTA, -1, true, 2);
        expect(9, 99, NexClass.OCULTISTA, 8, true, 0);
        expect(11, 99, NexClass.OCULTISTA, 10, true, 0);
        for (NexClass chosen : new NexClass[]{null, NexClass.COMBATENTE, NexClass.ESPECIALISTA, NexClass.OCULTISTA})
            for (int nex = 0; nex <= 99; nex++)
                for (int expansion = 0; expansion <= 2; expansion++)
                    for (int override : new int[]{-1, 0, 2, 8, 10}) {
                        int unequipped = RitualSlotBudget.calculate(nex, chosen, override, false, expansion);
                        int equipped = RitualSlotBudget.calculate(nex, chosen, override, true, expansion);
                        if (equipped != unequipped + 1)
                            throw new AssertionError("Hidden Knowledge must add exactly one slot in every configuration");
                    }
        System.out.println("PASS: all NEX levels/classes, class caps, admin overrides and power stacking");
    }
    private static void expect(int expected, int nex, NexClass chosen, int override, boolean hidden, int expansion) {
        int actual = RitualSlotBudget.calculate(nex, chosen, override, hidden, expansion);
        if (actual != expected) throw new AssertionError(expected + " != " + actual);
    }
}
