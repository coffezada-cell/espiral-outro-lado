package dev.espiral.arsenal.client;

import java.util.List;
import dev.espiral.arsenal.system.RitualVersion;
import java.util.Objects;

public final class ClientRitualState {
    private static final long SELECTED_HUD_DURATION_NANOS = 10_000_000_000L;
    private static List<String> active = List.of();
    private static List<String> effortCosts = List.of();
    private static List<RitualVersion> versions = List.of();
    private static List<Float> damageBonuses = List.of();
    private static List<Float> weaponBonuses = List.of();
    private static int selected;
    private static boolean whisperZone;
    private static boolean otherSideStrength;
    private static long selectedHudExpiresAt;

    private ClientRitualState() {}

    public static void update(List<String> rituals, List<String> costs, List<RitualVersion> ritualVersions, int selectedIndex,
                              boolean insideWhisperZone, boolean strengthened) {
        String previousRitual = selectedId();
        active = List.copyOf(rituals);
        effortCosts = List.copyOf(costs);
        versions = List.copyOf(ritualVersions);
        selected = active.isEmpty() ? 0 : Math.floorMod(selectedIndex, active.size());
        whisperZone = insideWhisperZone;
        otherSideStrength = strengthened;
        if (!Objects.equals(previousRitual, selectedId())) showSelectedHud();
    }

    public static void updateDamage(List<Float> bonuses, List<Float> weapons) {
        damageBonuses = List.copyOf(bonuses);
        weaponBonuses = List.copyOf(weapons);
    }

    public static float damageBonus(String id, boolean weapon) {
        int index = active.indexOf(id);
        var bonuses = weapon ? weaponBonuses : damageBonuses;
        return index >= 0 && index < bonuses.size() ? bonuses.get(index) : 0;
    }

    public static void select(int selectedIndex) {
        selected = active.isEmpty() ? 0 : Math.floorMod(selectedIndex, active.size());
        showSelectedHud();
    }

    public static void showSelectedHud() {
        selectedHudExpiresAt = active.isEmpty() ? 0L : System.nanoTime() + SELECTED_HUD_DURATION_NANOS;
    }

    public static boolean isSelectedHudVisible() {
        return !active.isEmpty() && System.nanoTime() - selectedHudExpiresAt < 0L;
    }

    public static void clear() {
        active = List.of();
        damageBonuses = List.of();
        weaponBonuses = List.of();
        effortCosts = List.of();
        versions = List.of();
        selected = 0;
        whisperZone = false;
        otherSideStrength = false;
        selectedHudExpiresAt = 0L;
    }

    private static String selectedId() {
        return active.isEmpty() ? null : active.get(selected);
    }

    public static List<String> active() { return active; }
    public static int selected() { return selected; }
    public static boolean insideWhisperZone() { return whisperZone; }
    public static boolean otherSideStrength() { return otherSideStrength; }
    public static RitualVersion version(String ritualId) {
        int index = active.indexOf(ritualId);
        return index >= 0 && index < versions.size() ? versions.get(index) : RitualVersion.PADRAO;
    }

    public static String effortCost(int index) {
        return index >= 0 && index < effortCosts.size() ? effortCosts.get(index) : "—";
    }
}
