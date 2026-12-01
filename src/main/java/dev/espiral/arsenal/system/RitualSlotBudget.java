package dev.espiral.arsenal.system;

/** Class/admin values define the base capacity; equipped powers add slots above that base. */
public final class RitualSlotBudget {
    private RitualSlotBudget() {}

    public static int calculate(int nex, NexClass chosen, int override, boolean hiddenKnowledge, int expansion) {
        int bonus = (hiddenKnowledge ? 1 : 0) + Math.max(0, Math.min(2, expansion));
        if (override >= 0) return Math.min(10, override) + bonus;
        int slots;
        if (chosen == NexClass.COMBATENTE) {
            slots = 1 + (nex >= 25 ? 1 : 0) + (nex >= 45 ? 1 : 0) + (nex >= 65 ? 1 : 0);
        } else if (chosen == NexClass.ESPECIALISTA) {
            slots = 1 + (nex >= 20 ? 1 : 0) + (nex >= 35 ? 1 : 0)
                    + (nex >= 50 ? 1 : 0) + (nex >= 65 ? 1 : 0) + (nex >= 80 ? 1 : 0);
        } else if (chosen == NexClass.OCULTISTA) {
            slots = 2 + (nex >= 15 ? 1 : 0) + (nex >= 25 ? 1 : 0)
                    + (nex >= 35 ? 1 : 0) + (nex >= 45 ? 1 : 0)
                    + (nex >= 50 ? 1 : 0) + (nex >= 55 ? 1 : 0)
                    + (nex >= 65 ? 1 : 0) + (nex >= 75 ? 1 : 0);
        } else {
            slots = (nex >= 10 ? 1 : 0) + (nex >= 35 ? 1 : 0)
                    + (nex >= 55 ? 1 : 0) + (nex >= 90 ? 1 : 0);
        }
        return slots + bonus;
    }
}
