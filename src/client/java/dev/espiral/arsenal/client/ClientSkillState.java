package dev.espiral.arsenal.client;

import dev.espiral.arsenal.system.SkillDefinition;

import java.util.List;

public final class ClientSkillState {
    private static List<String> active = List.of();
    private static List<String> permanent = List.of();
    private static int unlockedSlots = 2;
    private static boolean counterAttackReady;

    private ClientSkillState() {}

    public static void update(List<String> ids) {
        update(ids, 2);
    }

    public static void update(List<String> ids, int slots) {
        active = List.copyOf(ids);
        unlockedSlots = Math.max(2, Math.min(8, slots));
        if (!has(SkillDefinition.COUNTER_ATTACKER)) counterAttackReady = false;
    }

    public static void setCounterAttackReady(boolean ready) {
        counterAttackReady = ready;
    }

    public static boolean isCounterAttackReady() {
        return counterAttackReady && has(SkillDefinition.COUNTER_ATTACKER);
    }

    public static void updatePermanent(List<String> ids) {
        permanent = List.copyOf(ids);
        if (!has(SkillDefinition.COUNTER_ATTACKER)) counterAttackReady = false;
    }

    public static boolean has(SkillDefinition skill) {
        return active.contains(skill.id()) || permanent.contains(skill.id());
    }

    public static List<String> activeIds() {
        return active;
    }

    public static int unlockedSlots() { return unlockedSlots; }
}
