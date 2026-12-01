package dev.espiral.arsenal.entity;

import dev.espiral.arsenal.registry.ModItems;
import dev.espiral.arsenal.item.RitualComponentItem;
import dev.espiral.arsenal.system.ElementType;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Spider;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/** Cave-spider behavior, with Decomposição in place of poison. */
public final class DesovadaSpiderEntity extends Spider implements ElementalCreature {
    public static final String ARACNASITA_BROOD_TAG = "espiral_aracnasita_brood";

    public DesovadaSpiderEntity(EntityType<? extends DesovadaSpiderEntity> type, Level level) {
        super(type, level);
        AggressiveBreakDoorGoal.install(this, goalSelector);
        setPersistenceRequired();
        addTag("espiral_vulneravel_energia");
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Spider.createAttributes()
                .add(Attributes.MAX_HEALTH, 25.0D)
                .add(Attributes.ARMOR, 10.0D);
    }

    @Override public ElementType element() { return ElementType.DEATH; }

    @Override public boolean canBeAffected(MobEffectInstance effect) {
        return effect.getEffect() != MobEffects.WITHER && effect.getEffect() != MobEffects.POISON
                && super.canBeAffected(effect);
    }

    @Override protected void registerGoals() {
        super.registerGoals();
        goalSelector.removeAllGoals(goal -> goal instanceof net.minecraft.world.entity.ai.goal.MeleeAttackGoal);
        goalSelector.addGoal(4, new net.minecraft.world.entity.ai.goal.MeleeAttackGoal(this, 1.0D, true));
        targetSelector.removeAllGoals(goal -> goal instanceof net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal<?>);
        targetSelector.addGoal(2, new net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal<>(
                this, net.minecraft.world.entity.player.Player.class, true));
        targetSelector.addGoal(0, ElementalRelations.enemyGoal(this));
    }

    @Override public void setTarget(@Nullable LivingEntity target) {
        if (target != null && !ElementalRelations.mayAttack(this, target)) return;
        super.setTarget(target);
    }

    @Override public boolean canAttack(LivingEntity target) {
        return ElementalRelations.mayAttack(this, target) && super.canAttack(target);
    }

    @Override public boolean hurt(DamageSource source, float amount) {
        return !ElementalRelations.isFriendlyDamage(this, source.getEntity()) && super.hurt(source, amount);
    }

    @Override public boolean removeWhenFarAway(double distanceToClosestPlayer) {
        return false;
    }

    @Override public boolean doHurtTarget(Entity victim) {
        if (victim instanceof LivingEntity living && !ElementalRelations.mayAttack(this, living)) return false;
        if (!super.doHurtTarget(victim)) return false;
        if (victim instanceof LivingEntity living) {
            int durationSeconds = switch (level().getDifficulty()) {
                case NORMAL -> 7;
                case HARD -> 15;
                default -> 0;
            };
            if (durationSeconds > 0) {
                living.addEffect(new MobEffectInstance(MobEffects.WITHER, durationSeconds * 20, 0), this);
            }
        }
        return true;
    }

    @Override protected void dropCustomDeathLoot(DamageSource source, int looting, boolean killedByPlayer) {
        super.dropCustomDeathLoot(source, looting, killedByPlayer);
        if (random.nextFloat() < 0.50F) {
            List<RitualComponentItem> components = ModItems.RITUAL_COMPONENTS.stream()
                    .filter(item -> item.element() == ElementType.DEATH).toList();
            spawnAtLocation(components.get(random.nextInt(components.size())));
        }
    }

    @Override public SpawnGroupData finalizeSpawn(ServerLevelAccessor level, DifficultyInstance difficulty,
                                                   MobSpawnType reason, @Nullable SpawnGroupData groupData,
                                                   @Nullable CompoundTag tag) {
        return groupData;
    }

    @Override protected float getStandingEyeHeight(Pose pose, EntityDimensions dimensions) {
        return 0.45F;
    }
}
