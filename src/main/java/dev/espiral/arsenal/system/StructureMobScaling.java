package dev.espiral.arsenal.system;

import dev.espiral.arsenal.entity.OrderNpcEntity;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;

import java.util.function.BooleanSupplier;

/** Persistent health/damage scaling shared by dungeon waves and mission-key encounters. */
public final class StructureMobScaling {
    private static final String BONUS_TAG = "EspiralStructureBonus:";
    private static final String LEGACY_TAG = "EspiralRevisitNex:";
    private static final ThreadLocal<Integer> MISSION_NEX = new ThreadLocal<>();

    private StructureMobScaling() {}

    public static void applyDungeonRespawn(Mob mob, int nex) {
        apply(mob, clampNex(nex) * 0.5D);
    }

    public static void applyMission(Mob mob, int nex) {
        apply(mob, clampNex(nex));
    }

    public static double damageMultiplier(Mob mob) {
        for (String tag : mob.getTags()) {
            if (!tag.startsWith(BONUS_TAG)) continue;
            return multiplierFromTag(tag, BONUS_TAG);
        }
        // Existing creatures keep the bonus with which they were spawned before this update.
        for (String tag : mob.getTags()) {
            if (tag.startsWith(LEGACY_TAG)) return multiplierFromTag(tag, LEGACY_TAG);
        }
        return 1.0D;
    }

    private static double multiplierFromTag(String tag, String prefix) {
        try {
            double percent = Double.parseDouble(tag.substring(prefix.length()));
            return Double.isFinite(percent) ? 1.0D + Math.max(0.0D, Math.min(99.0D, percent)) / 100.0D : 1.0D;
        } catch (NumberFormatException ignored) {
            return 1.0D;
        }
    }

    private static int clampNex(int nex) {
        return Math.max(0, Math.min(99, nex));
    }

    private static void apply(Mob mob, double percent) {
        if (mob instanceof OrderNpcEntity) return;
        double previous = damageMultiplier(mob);
        var health = mob.getAttribute(Attributes.MAX_HEALTH);
        if (health != null) {
            // Reapplying a placement context must not multiply the same bonus twice.
            health.setBaseValue(health.getBaseValue() / previous * (1.0D + percent / 100.0D));
            mob.setHealth(mob.getMaxHealth());
        }
        mob.getTags().removeIf(tag -> tag.startsWith(BONUS_TAG) || tag.startsWith(LEGACY_TAG));
        if (percent > 0.0D) mob.addTag(BONUS_TAG + percent);
    }

    /** Structure placement is synchronous; always clear the scope, including failed restorations. */
    public static boolean duringMission(int nex, BooleanSupplier placement) {
        Integer previous = MISSION_NEX.get();
        MISSION_NEX.set(clampNex(nex));
        try {
            return placement.getAsBoolean();
        } finally {
            if (previous == null) MISSION_NEX.remove();
            else MISSION_NEX.set(previous);
        }
    }

    public static void applyMissionTemplateEntity(Entity entity) {
        Integer nex = MISSION_NEX.get();
        if (nex != null && entity instanceof Mob mob) applyMission(mob, nex);
    }
}
