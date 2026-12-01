package dev.espiral.arsenal.entity;

import dev.espiral.arsenal.registry.ModEntities;
import dev.espiral.arsenal.system.ElementType;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;

/** A saved game-time clock survives unloading/restarts and is never advanced by the client. */
public final class VillagerCorruptionProgress {
    public static final long MATURE_TICKS = 10L * 60 * 20;
    public static final String ORIGIN_TAG = "EspiralCorruptedVillagerOrigin";
    private long startedAt = -1;

    public void tick(Mob mob) {
        if (!(mob.level() instanceof ServerLevel level) || !mob.isAlive() || mob.isRemoved()) return;
        if (startedAt < 0) startedAt = level.getGameTime();
        long age = Math.max(0, level.getGameTime() - startedAt);
        var variant = (CorruptedVillager) mob;
        ElementType element = ((ElementalCreature) mob).element();
        int stage = element == ElementType.ENERGY ? (age >= 6000 ? 1 : 0)
                : element == ElementType.KNOWLEDGE ? 0 : age >= 9600 ? 2 : age >= 4800 ? 1 : 0;
        variant.setTransformationStage(stage);
        if (age < MATURE_TICKS) return;
        float fraction = mob.getHealth() / mob.getMaxHealth();
        var effects = mob.getActiveEffects().stream().map(MobEffectInstance::new).toList();
        var tags = java.util.Set.copyOf(mob.getTags());
        var target = mob.getTarget();
        Mob mature = mob.convertTo(matureType(element), true);
        if (mature == null) return;
        mature.yBodyRot = mob.yBodyRot;
        mature.yBodyRotO = mob.yBodyRotO;
        mature.yHeadRot = mob.yHeadRot;
        mature.yHeadRotO = mob.yHeadRotO;
        mature.setDeltaMovement(mob.getDeltaMovement());
        mature.setNoGravity(mob.isNoGravity());
        mature.setSilent(mob.isSilent());
        mature.setRemainingFireTicks(mob.getRemainingFireTicks());
        tags.forEach(mature::addTag);
        mature.addTag(ORIGIN_TAG);
        mature.setHealth(mature.getMaxHealth() * fraction);
        effects.forEach(mature::addEffect);
        mature.setTarget(target);
    }

    public static EntityType<? extends Mob> matureType(ElementType element) {
        return switch (element) {
            case BLOOD -> ModEntities.BLOOD_ZOMBIE;
            case DEATH -> ModEntities.SLUDGE_SKELETON;
            case ENERGY -> ModEntities.ANARCHIC;
            case KNOWLEDGE -> ModEntities.EXISTIDO;
            case FEAR -> throw new IllegalArgumentException("No fear villager variant");
        };
    }

    public void save(CompoundTag tag) { tag.putLong("EspiralCorruptionStartedAt", startedAt); }
    public void load(CompoundTag tag) {
        startedAt = tag.contains("EspiralCorruptionStartedAt") ? tag.getLong("EspiralCorruptionStartedAt") : -1;
    }

    public static void copyOrigin(Mob from, Mob to) {
        if (from.getTags().contains(ORIGIN_TAG)) to.addTag(ORIGIN_TAG);
    }
}
