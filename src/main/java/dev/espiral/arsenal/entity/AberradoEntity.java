package dev.espiral.arsenal.entity;

import dev.espiral.arsenal.registry.ModItems;
import dev.espiral.arsenal.system.DamageSystem;
import dev.espiral.arsenal.system.ElementType;
import dev.espiral.arsenal.system.RitualDefinition;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/** Hostile energy creature with a timed, forward-facing shockwave. */
public final class AberradoEntity extends ElementalMonsterEntity {
    private static final EntityDataAccessor<Boolean> RUNNING =
            SynchedEntityData.defineId(AberradoEntity.class, EntityDataSerializers.BOOLEAN);
    private static final float[][] MELEE_DAMAGE = {
            {10.5F, 16.0F, 21.5F},
            {11.0F, 16.0F, 21.0F}
    };
    private static final int[][] SHOCKWAVE_DAMAGE = {
            {16, 26}, {24, 32}, {30, 46}
    };
    private static final int RITUAL_COOLDOWN_TICKS = 14 * 20;
    private static final int RITUAL_WINDUP_TICKS = 24;
    private static final int ACTION_ANIMATION_TICKS = 25;
    private static final double RITUAL_LENGTH = 5.0D;
    private static final double RITUAL_HALF_WIDTH = 0.5D;
    private static final double WALK_SPEED = 0.15D;
    private static final double RUN_SPEED = 0.30D;
    private int actionVariant;
    private int actionAnimationTicks;
    private int ritualWindupTicks;
    private int nextRitualTick = -1;
    private Vec3 ritualDirection = Vec3.ZERO;

    public AberradoEntity(EntityType<? extends AberradoEntity> type, Level level) {
        super(type, level);
        setPersistenceRequired();
        addTag("espiral_vulneravel_conhecimento");
    }

    @Override protected void defineSynchedData() {
        super.defineSynchedData();
        entityData.define(RUNNING, false);
    }

    public boolean isRunning() { return entityData.get(RUNNING); }
    @Override public ElementType element() { return ElementType.ENERGY; }
    public int actionVariant() { return actionVariant; }
    public int actionAnimationTicks() { return actionAnimationTicks; }

    @Override public boolean removeWhenFarAway(double distanceToClosestPlayer) { return false; }

    public static AttributeSupplier.Builder createAttributes() {
        return createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 110.0D)
                .add(Attributes.ARMOR, 20.0D)
                .add(Attributes.MOVEMENT_SPEED, WALK_SPEED)
                .add(Attributes.ATTACK_DAMAGE, 16.0D)
                .add(Attributes.FOLLOW_RANGE, 32.0D);
    }

    @Override protected void registerGoals() {
        goalSelector.addGoal(1, new MeleeAttackGoal(this, 1.0D, true) {
            @Override public boolean canUse() {
                return ritualWindupTicks == 0 && super.canUse();
            }

            @Override public boolean canContinueToUse() {
                return ritualWindupTicks == 0 && super.canContinueToUse();
            }
        });
        goalSelector.addGoal(2, new WaterAvoidingRandomStrollGoal(this, 1.0D) {
            @Override public boolean canUse() {
                return ritualWindupTicks == 0 && getTarget() == null && super.canUse();
            }
        });
        goalSelector.addGoal(3, new LookAtPlayerGoal(this, Player.class, 8.0F));
        goalSelector.addGoal(4, new RandomLookAroundGoal(this));
        targetSelector.addGoal(1, new HurtByTargetGoal(this) {
            @Override public boolean canUse() {
                return (getLastHurtByMob() == null
                        || ElementalRelations.mayAttack(AberradoEntity.this, getLastHurtByMob()))
                        && super.canUse();
            }
        });
        targetSelector.addGoal(2, ElementalRelations.enemyGoal(this));
        targetSelector.addGoal(3, new NearestAttackableTargetGoal<>(this, Player.class, true));
    }

    @Override public void setTarget(@Nullable LivingEntity target) {
        super.setTarget(target instanceof Player player && (player.isCreative() || player.isSpectator())
                ? null : target);
    }

    @Override public void tick() {
        super.tick();
        if (actionAnimationTicks > 0) actionAnimationTicks--;
        if (level().isClientSide) return;

        LivingEntity target = getTarget();
        boolean running = target != null && target.isAlive();
        if (entityData.get(RUNNING) != running) {
            entityData.set(RUNNING, running);
            var speed = getAttribute(Attributes.MOVEMENT_SPEED);
            if (speed != null) speed.setBaseValue(running ? RUN_SPEED : WALK_SPEED);
        }
        if (ritualWindupTicks > 0) {
            getNavigation().stop();
            if (--ritualWindupTicks == 0) finishShockwave();
            return;
        }
        if (!running) {
            nextRitualTick = -1;
            return;
        }
        if (nextRitualTick < 0) nextRitualTick = tickCount + RITUAL_COOLDOWN_TICKS;
        if (hasEffect(dev.espiral.arsenal.registry.ModEffects.BROKEN)) return;
        if (tickCount >= nextRitualTick && distanceToSqr(target) <= RITUAL_LENGTH * RITUAL_LENGTH
                && getSensing().hasLineOfSight(target)) startShockwave(target);
    }

    private void startShockwave(LivingEntity target) {
        Vec3 offset = target.position().subtract(position());
        Vec3 horizontal = new Vec3(offset.x, 0.0D, offset.z);
        if (horizontal.lengthSqr() < 1.0E-6D) return;
        ritualDirection = horizontal.normalize();
        ritualWindupTicks = RITUAL_WINDUP_TICKS;
        actionVariant = 2;
        actionAnimationTicks = ACTION_ANIMATION_TICKS;
        level().broadcastEntityEvent(this, (byte) 67);
        getNavigation().stop();
        getLookControl().setLookAt(target);
        playSound(SoundEvents.EVOKER_PREPARE_ATTACK, 0.9F, 1.25F);
    }

    private void finishShockwave() {
        nextRitualTick = tickCount + RITUAL_COOLDOWN_TICKS;
        if (hasEffect(dev.espiral.arsenal.registry.ModEffects.BROKEN)) return;
        if (!(level() instanceof ServerLevel serverLevel)) return;
        int difficulty = difficultyIndex();
        if (difficulty < 0) return;

        Vec3 direction = ritualDirection;
        Vec3 right = new Vec3(-direction.z, 0.0D, direction.x);
        Vec3 origin = position();
        Vec3 visualOrigin = getEyePosition();
        for (int step = 1; step <= 10; step++) {
            Vec3 point = visualOrigin.add(direction.scale(step * 0.5D));
            serverLevel.sendParticles(dev.espiral.arsenal.registry.ModParticles.ENERGY_RAY,
                    point.x, point.y, point.z, 1, 0.0D, 0.0D, 0.0D, 0.0D);
        }
        playSound(SoundEvents.GENERIC_EXPLODE, 0.7F, 1.35F);

        int[] damageRange = SHOCKWAVE_DAMAGE[difficulty];
        for (LivingEntity victim : serverLevel.getEntitiesOfClass(LivingEntity.class,
                getBoundingBox().inflate(RITUAL_LENGTH + 1.0D, 1.5D, RITUAL_LENGTH + 1.0D),
                living -> living != this && living.isAlive()
                        && !(living instanceof Player player && (player.isCreative() || player.isSpectator()))
                        && ElementalRelations.mayAttack(this, living))) {
            Vec3 relative = victim.position().subtract(origin);
            double forward = relative.dot(direction);
            double lateral = Math.abs(relative.dot(right));
            double halfBody = victim.getBbWidth() * 0.5D;
            if (forward < -halfBody || forward > RITUAL_LENGTH + halfBody
                    || lateral > RITUAL_HALF_WIDTH + halfBody
                    || Math.abs(relative.y) > 1.5D) continue;
            float damage = damageRange[0] + random.nextInt(damageRange[1] - damageRange[0] + 1);
            DamageSystem.withRitual(ElementType.ENERGY,
                    () -> victim.hurt(damageSources().mobAttack(this), damage));
        }
    }

    @Override public boolean doHurtTarget(Entity target) {
        if (ritualWindupTicks > 0) return false;
        if (target instanceof LivingEntity living && !ElementalRelations.mayAttack(this, living)) return false;
        actionVariant = random.nextBoolean() ? 0 : 1;
        actionAnimationTicks = ACTION_ANIMATION_TICKS;
        level().broadcastEntityEvent(this, (byte) (65 + actionVariant));
        int difficulty = difficultyIndex();
        if (difficulty < 0) return false;
        playSound(SoundEvents.ZOMBIE_ATTACK_IRON_DOOR, 0.6F, 1.0F + random.nextFloat() * 0.2F);
        return target.hurt(damageSources().mobAttack(this),
                effectAdjustedMeleeDamage(MELEE_DAMAGE[actionVariant][difficulty]));
    }

    private int difficultyIndex() {
        return switch (level().getDifficulty()) {
            case EASY -> 0;
            case NORMAL -> 1;
            case HARD -> 2;
            case PEACEFUL -> -1;
        };
    }

    @Override public void handleEntityEvent(byte id) {
        if (id >= 65 && id <= 67) {
            actionVariant = id - 65;
            actionAnimationTicks = ACTION_ANIMATION_TICKS;
            return;
        }
        super.handleEntityEvent(id);
    }

    @Override protected SoundEvent getAmbientSound() { return SoundEvents.ZOMBIE_AMBIENT; }
    @Override protected SoundEvent getHurtSound(DamageSource source) { return SoundEvents.ZOMBIE_HURT; }
    @Override protected SoundEvent getDeathSound() { return SoundEvents.ZOMBIE_DEATH; }

    @Override public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putInt("EspiralAberradoStatsVersion", 1);
    }

    @Override public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        if (tag.getInt("EspiralAberradoStatsVersion") >= 1) return;
        double multiplier = 1.0D;
        for (String entityTag : getTags()) {
            if (!entityTag.startsWith("EspiralRevisitNex:")) continue;
            try {
                multiplier += Math.min(99, Math.max(0,
                        Integer.parseInt(entityTag.substring("EspiralRevisitNex:".length())))) / 100.0D;
            } catch (NumberFormatException ignored) { /* Leave malformed legacy tags intact. */ }
            break;
        }
        var health = getAttribute(Attributes.MAX_HEALTH);
        if (health != null && Math.abs(health.getBaseValue() - 90.0D * multiplier) < 0.001D) {
            float fraction = getHealth() / getMaxHealth();
            health.setBaseValue(110.0D * multiplier);
            setHealth(getMaxHealth() * fraction);
        }
        var armor = getAttribute(Attributes.ARMOR);
        if (armor != null && Math.abs(armor.getBaseValue() - 10.0D) < 0.001D) armor.setBaseValue(20.0D);
    }

    @Override protected void dropCustomDeathLoot(DamageSource source, int looting, boolean killedByPlayer) {
        super.dropCustomDeathLoot(source, looting, killedByPlayer);
        spawnAtLocation(new ItemStack(ModItems.RELATORIO_DE_MISSAO, 3));

        int level = Mth.clamp(looting, 0, 3);
        float[] chances = {0.80F, 0.90F, 0.95F, 1.0F};
        int[] minimum = {1, 2, 3, 5};
        int[] maximum = {4, 4, 5, 7};
        if (random.nextFloat() < chances[level]) {
            var components = ModItems.RITUAL_COMPONENTS.stream()
                    .filter(item -> item.element() == ElementType.ENERGY).toList();
            int count = minimum[level] + random.nextInt(maximum[level] - minimum[level] + 1);
            spawnAtLocation(new ItemStack(components.get(random.nextInt(components.size())), count));
        }

        float[] ritualChance = {0.01F, 0.04F, 0.08F, 0.16F};
        if (random.nextFloat() < ritualChance[level]) {
            List<RitualDefinition> rituals = List.of(RitualDefinition.DEFLAGRATION,
                    RitualDefinition.SHOCKWAVE, RitualDefinition.ENERGY_BLAST);
            spawnAtLocation(ModItems.ritualPaper(rituals.get(random.nextInt(rituals.size()))));
        }

        float[] flaskChance = {0.01F, 0.04F, 0.08F, 0.16F};
        if (random.nextFloat() < flaskChance[level]) {
            int count = level >= 2 ? 1 + random.nextInt(2) : 1;
            spawnAtLocation(new ItemStack(ModItems.elementalFlask(ElementType.ENERGY), count));
        }
    }
}
