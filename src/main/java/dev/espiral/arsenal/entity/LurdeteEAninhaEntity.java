package dev.espiral.arsenal.entity;

import dev.espiral.arsenal.registry.ModItems;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/** The supplied Blockbench model depicts Lurdete and Aninha as one paired creature. */
public final class LurdeteEAninhaEntity extends PathfinderMob {
    private final Map<UUID, Float> healingDebts = new HashMap<>();
    private final Map<UUID, Integer> contactTicks = new HashMap<>();

    public LurdeteEAninhaEntity(EntityType<? extends LurdeteEAninhaEntity> type, Level level) {
        super(type, level);
        AggressiveBreakDoorGoal.install(this, goalSelector);
        setPersistenceRequired();
    }

    public static AttributeSupplier.Builder createAttributes() {
        return createMobAttributes().add(Attributes.MAX_HEALTH, 20.0D)
                .add(Attributes.MOVEMENT_SPEED, 0.105D)
                .add(Attributes.FOLLOW_RANGE, 16.0D);
    }

    @Override protected void registerGoals() {}
    @Override public boolean canBeAffected(MobEffectInstance effect) {
        return effect.getEffect() != MobEffects.WITHER && super.canBeAffected(effect);
    }
    @Override public boolean removeWhenFarAway(double distance) { return false; }
    public boolean shaken() { return getHealth() < getMaxHealth() * 0.5F; }

    @Override public void tick() {
        super.tick();
        if (level().isClientSide || !isAlive()) return;
        if (shaken()) getNavigation().stop();
        else {
            Player nearby = level().getNearestPlayer(this, 2.0D);
            if (nearby != null && nearby.isAlive() && !nearby.isSpectator())
                getNavigation().moveTo(nearby, 1.0D);
            else getNavigation().stop();
        }

        Set<UUID> touching = new HashSet<>();
        for (Player player : level().getEntitiesOfClass(Player.class, getBoundingBox().inflate(0.08D),
                target -> target.isAlive() && !target.isSpectator() && !target.isCreative())) {
            if (!getBoundingBox().intersects(player.getBoundingBox())) continue;
            touching.add(player.getUUID());
            healingDebts.putIfAbsent(player.getUUID(), 0.0F);
            player.addEffect(new MobEffectInstance(MobEffects.DARKNESS, 40, 0, true, false));
            player.addEffect(new MobEffectInstance(MobEffects.SATURATION, 40, 0, true, false));
            int ticks = contactTicks.merge(player.getUUID(), 1, Integer::sum);
            if (ticks % 20 == 0) {
                float before = player.getHealth();
                player.heal(0.5F);
                float gained = player.getHealth() - before;
                if (gained > 0.0F) healingDebts.merge(player.getUUID(), gained, Float::sum);
            }
        }
        healingDebts.entrySet().removeIf(entry -> {
            if (touching.contains(entry.getKey())) return false;
            contactTicks.remove(entry.getKey());
            Player player = level().getPlayerByUUID(entry.getKey());
            if (player != null && player.isAlive()) {
                if (entry.getValue() > 0.0F)
                    player.hurt(damageSources().mobAttack(this), 2.0F * entry.getValue());
                player.addEffect(new MobEffectInstance(MobEffects.HUNGER, 200, 0));
            }
            return true;
        });
    }

    @Override protected void dropCustomDeathLoot(DamageSource source, int looting, boolean killedByPlayer) {
        super.dropCustomDeathLoot(source, looting, killedByPlayer);
        spawnAtLocation(ModItems.CHAVE_MORTE);
        spawnAtLocation(new ItemStack(ModItems.RELATORIO_DE_MISSAO, 3));
    }

}
