package dev.espiral.arsenal.entity;

import dev.espiral.arsenal.registry.ModBlocks;
import dev.espiral.arsenal.registry.ModEntities;
import dev.espiral.arsenal.registry.ModSounds;
import dev.espiral.arsenal.registry.ModEffects;
import dev.espiral.arsenal.system.ElementType;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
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
import net.minecraft.world.level.Level;


public class SludgeSkeletonEntity extends ElementalMonsterEntity {
    private static final double SLUDGE_HEALTH = 55.0D;
    private static final double ROOTED_HEALTH = 90.0D;
    private static final float DAMAGE_MULTIPLIER = 0.70F;
    private static final EntityDataAccessor<Boolean> RUNNING =
            SynchedEntityData.defineId(SludgeSkeletonEntity.class, EntityDataSerializers.BOOLEAN);
    private static final float[][] MELEE_DAMAGE = {
            {7.5F, 13.0F, 18.5F},
            {8.0F, 13.0F, 18.0F},
            {8.5F, 14.5F, 19.5F}
    };
    private int attackVariant;
    private int attackAnimationTicks;
    private boolean remainsSpawned;
    private boolean provokedByPlayer;

    public SludgeSkeletonEntity(EntityType<? extends SludgeSkeletonEntity> type, Level level) {
        super(type, level);
        setPersistenceRequired();
        addTag("espiral_vulneravel_energia");
    }

    @Override protected void defineSynchedData() {
        super.defineSynchedData();
        entityData.define(RUNNING, false);
    }

    public boolean isRooted() { return getType() == ModEntities.ROOTED; }
    @Override public ElementType element() { return ElementType.DEATH; }
    @Override public boolean canBeAffected(MobEffectInstance effect) {
        return effect.getEffect() != MobEffects.WITHER && effect.getEffect() != MobEffects.POISON
                && effect.getEffect() != ModEffects.BLEEDING
                && super.canBeAffected(effect);
    }
    public boolean isRunning() { return entityData.get(RUNNING); }
    public int attackVariant() { return attackVariant; }
    public int attackAnimationTicks() { return attackAnimationTicks; }
    protected boolean mayRun() { return true; }
    protected int meleeVariants() { return MELEE_DAMAGE.length; }
    protected int meleeAnimationDuration() { return 20; }

    protected boolean leavesRemains() { return true; }

    protected EntityType<DeadSludgeSkeletonEntity> remainsType() {
        return isRooted() ? ModEntities.DEAD_ROOTED : ModEntities.DEAD_SLUDGE_SKELETON;
    }

    protected void initializeRemains(DeadSludgeSkeletonEntity remains) {
        remains.setRooted(isRooted());
        VillagerCorruptionProgress.copyOrigin(this, remains);
    }

    @Override public boolean removeWhenFarAway(double distanceToClosestPlayer) { return false; }

    public static AttributeSupplier.Builder createSludgeAttributes() {
        return createAttributes(SLUDGE_HEALTH, 8.0D);
    }

    public static AttributeSupplier.Builder createRootedAttributes() {
        return createAttributes(ROOTED_HEALTH, 12.0D);
    }

    private static AttributeSupplier.Builder createAttributes(double health, double armor) {
        return createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, health)
                .add(Attributes.ARMOR, armor)
                .add(Attributes.MOVEMENT_SPEED, 0.15D)
                .add(Attributes.ATTACK_DAMAGE, 13.0D * DAMAGE_MULTIPLIER)
                .add(Attributes.FOLLOW_RANGE, 32.0D);
    }

    @Override protected void registerGoals() {
        goalSelector.addGoal(1, new MeleeAttackGoal(this, 1.0D, true));
        goalSelector.addGoal(2, new WaterAvoidingRandomStrollGoal(this, 1.0D));
        goalSelector.addGoal(3, new LookAtPlayerGoal(this, Player.class, 8.0F));
        goalSelector.addGoal(4, new RandomLookAroundGoal(this));
        targetSelector.addGoal(1, new HurtByTargetGoal(this) {
            @Override public boolean canUse() {
                return (getLastHurtByMob() == null
                        || ElementalRelations.mayAttack(SludgeSkeletonEntity.this, getLastHurtByMob()))
                        && super.canUse();
            }
        });
        targetSelector.addGoal(2, ElementalRelations.enemyGoal(this));
        targetSelector.addGoal(3, new NearestAttackableTargetGoal<>(this, Player.class, true));
    }

    @Override public void tick() {
        super.tick();
        if (attackAnimationTicks > 0) attackAnimationTicks--;
        if (level().isClientSide) return;
        LivingEntity target = getTarget();
        boolean running = mayRun() && target != null && target.isAlive()
                && (!(target instanceof Player) || provokedByPlayer);
        double speed = running ? 0.30D : 0.15D;
        if (getAttribute(Attributes.MOVEMENT_SPEED).getBaseValue() != speed) {
            getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(speed);
        }
        if (entityData.get(RUNNING) != running) entityData.set(RUNNING, running);
    }

    @Override public boolean doHurtTarget(Entity target) {
        if (target instanceof LivingEntity living
                && !ElementalRelations.mayAttack(this, living)) return false;
        attackVariant = random.nextInt(meleeVariants());
        attackAnimationTicks = meleeAnimationDuration();
        level().broadcastEntityEvent(this, (byte) (65 + attackVariant));
        playSound(ModSounds.SLUDGE_SKELETON_ATTACK, 0.9F, 0.9F + random.nextFloat() * 0.2F);
        int difficulty = switch (level().getDifficulty()) {
            case EASY -> 0;
            case NORMAL -> 1;
            case HARD -> 2;
            case PEACEFUL -> -1;
        };
        if (difficulty < 0) return false;
        boolean hit = target.hurt(damageSources().mobAttack(this),
                scaledCreatureDamage(effectAdjustedMeleeDamage(MELEE_DAMAGE[attackVariant][difficulty] * DAMAGE_MULTIPLIER)));
        if (hit && isRooted() && target instanceof LivingEntity living) {
            living.addEffect(new MobEffectInstance(MobEffects.POISON, 60, 1));
        }
        return hit;
    }

    @Override public void handleEntityEvent(byte id) {
        if (id >= 65 && id <= 67) {
            attackVariant = id - 65;
            attackAnimationTicks = meleeAnimationDuration();
            return;
        }
        super.handleEntityEvent(id);
    }

    @Override public boolean hurt(DamageSource source, float amount) {
        boolean hit = super.hurt(source, amount);
        if (hit && !level().isClientSide && source.getEntity() instanceof Player) {
            provokedByPlayer = true;
        }
        if (hit && !level().isClientSide && getType() == ModEntities.SLUDGE_SKELETON) placeLodo();
        return hit;
    }

    private void placeLodo() {
        BlockPos pos = blockPosition();
        if (level().getBlockState(pos).canBeReplaced()
                && !level().getBlockState(pos.below()).getCollisionShape(level(), pos.below()).isEmpty()) {
            level().setBlock(pos, ModBlocks.LODO_TRAIL.defaultBlockState(), 3);
        }
    }

    @Override public void die(DamageSource source) {
        if (leavesRemains() && !remainsSpawned && !level().isClientSide && level() instanceof ServerLevel serverLevel) {
            remainsSpawned = true;
            DeadSludgeSkeletonEntity remains = remainsType().create(serverLevel);
            if (remains != null) {
                remains.moveTo(getX(), getY(), getZ(), getYRot(), 0.0F);
                initializeRemains(remains);
                serverLevel.addFreshEntity(remains);
            }
        }
        super.die(source);
    }

    @Override protected SoundEvent getAmbientSound() { return ModSounds.SLUDGE_SKELETON_AMBIENT; }
    @Override protected SoundEvent getHurtSound(DamageSource source) { return SoundEvents.SKELETON_HURT; }
    @Override protected SoundEvent getDeathSound() { return SoundEvents.SKELETON_DEATH; }

    @Override public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putInt("EspiralSludgeHealthVersion", 1);
    }

    @Override public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        if (getType() != ModEntities.SLUDGE_SKELETON && getType() != ModEntities.ROOTED) return;
        if (tag.getInt("EspiralSludgeHealthVersion") >= 1) return;
        double multiplier = 1.0D;
        for (String entityTag : getTags()) {
            if (!entityTag.startsWith("EspiralRevisitNex:")) continue;
            try { multiplier += Math.min(99, Math.max(0,
                    Integer.parseInt(entityTag.substring("EspiralRevisitNex:".length())))) / 100.0D; }
            catch (NumberFormatException ignored) { /* Preserve malformed legacy data without failing to load. */ }
            break;
        }
        var health = getAttribute(Attributes.MAX_HEALTH);
        double legacyHealth = (isRooted() ? 65.0D : 45.0D) * multiplier;
        if (health == null || Math.abs(health.getBaseValue() - legacyHealth) > 0.001D) return;
        float fraction = getHealth() / getMaxHealth();
        health.setBaseValue((isRooted() ? ROOTED_HEALTH : SLUDGE_HEALTH) * multiplier);
        setHealth(getMaxHealth() * fraction);
    }

}
