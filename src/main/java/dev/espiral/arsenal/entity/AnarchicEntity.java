package dev.espiral.arsenal.entity;

import dev.espiral.arsenal.network.ModNetworking;
import dev.espiral.arsenal.registry.ModEntities;
import dev.espiral.arsenal.registry.ModItems;
import dev.espiral.arsenal.registry.ModParticles;
import dev.espiral.arsenal.registry.ModSounds;
import dev.espiral.arsenal.system.ElementType;
import dev.espiral.arsenal.system.DamageSystem;
import dev.espiral.arsenal.system.RitualDefinition;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.Difficulty;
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
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

public class AnarchicEntity extends ElementalMonsterEntity {
    private static final EntityDataAccessor<Boolean> RUNNING =
            SynchedEntityData.defineId(AnarchicEntity.class, EntityDataSerializers.BOOLEAN);
    private static final float[][] STANDARD_MELEE = {{7.5F, 13.0F, 18.5F}, {8.0F, 13.0F, 18.0F}};
    private static final float[][] UNCONTROLLED_MELEE = {{8.5F, 14.0F, 19.5F}, {10.0F, 15.0F, 20.0F}};
    private static final float STANDARD_DAMAGE_MULTIPLIER = 0.56F;
    private static final float UNCONTROLLED_DAMAGE_MULTIPLIER = 0.68F;
    private static final int[][] STANDARD_DEFLAGRATION = {{3, 20}, {7, 28}, {12, 35}};
    private static final int[][] UNCONTROLLED_DEFLAGRATION = {{7, 28}, {12, 35}, {28, 42}};
    private static final int[][] STANDARD_SHOCKWAVE = {{10, 26}, {16, 28}, {24, 46}};
    private static final int[][] UNCONTROLLED_SHOCKWAVE = {{16, 28}, {24, 46}, {32, 54}};
    private static final int RITUAL_WINDUP_TICKS = 20;
    private static final double DEFLAGRATION_SIZE = 3.0D;
    private static final double SPELL_RANGE = 12.0D;
    private static final double SHOCKWAVE_RADIUS = 3.5D;
    private static final double AGGRO_RADIUS = 10.0D;
    private static final int AGGRO_SCAN_TICKS = 5;
    private static final int PLAYER_AGGRO_ROLL_TICKS = 5 * 20;

    private int actionVariant;
    private int actionAnimationTicks;
    private int runStateTicks;
    private int nextRitualTick = -1;
    private int ritualWindupTicks;
    private RitualDefinition pendingRitual;
    private Vec3 ritualTargetPosition;
    private boolean deathExplosionTriggered;
    private final Set<UUID> nearbyPotentialTargets = new HashSet<>();
    private final Set<UUID> hostilePotentialTargets = new HashSet<>();

    public AnarchicEntity(EntityType<? extends AnarchicEntity> type, Level level) {
        super(type, level);
        setPersistenceRequired();
        addTag("espiral_vulneravel_conhecimento");
    }

    @Override protected void defineSynchedData() {
        super.defineSynchedData();
        entityData.define(RUNNING, false);
    }

    @Override public boolean removeWhenFarAway(double distanceToClosestPlayer) { return false; }

    public boolean isUncontrolled() { return getType() == ModEntities.UNCONTROLLED_ANARCHIC; }
    @Override public ElementType element() { return ElementType.ENERGY; }
    public boolean isRunning() { return entityData.get(RUNNING); }
    public int actionVariant() { return actionVariant; }
    public int actionAnimationTicks() { return actionAnimationTicks; }
    public int actionAnimationDuration() { return actionVariant >= 2 ? 38 : 25; }

    public static AttributeSupplier.Builder createStandardAttributes() {
        return createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 50.0D)
                .add(Attributes.ARMOR, 2.0D)
                .add(Attributes.MOVEMENT_SPEED, 0.26D)
                .add(Attributes.ATTACK_DAMAGE, 13.0D * STANDARD_DAMAGE_MULTIPLIER)
                .add(Attributes.FOLLOW_RANGE, 32.0D);
    }

    public static AttributeSupplier.Builder createUncontrolledAttributes() {
        return createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 50.0D)
                .add(Attributes.ARMOR, 0.0D)
                .add(Attributes.MOVEMENT_SPEED, 0.26D)
                .add(Attributes.ATTACK_DAMAGE, 14.0D * UNCONTROLLED_DAMAGE_MULTIPLIER)
                .add(Attributes.FOLLOW_RANGE, 32.0D);
    }

    @Override protected void registerGoals() {
        goalSelector.addGoal(1, new MeleeAttackGoal(this, 1.0D, true) {
            @Override public boolean canUse() { return pendingRitual == null && super.canUse(); }
            @Override public boolean canContinueToUse() {
                return pendingRitual == null && super.canContinueToUse();
            }
        });
        goalSelector.addGoal(2, new WaterAvoidingRandomStrollGoal(this, 1.0D) {
            @Override public boolean canUse() {
                return pendingRitual == null && getTarget() == null && super.canUse();
            }
        });
        goalSelector.addGoal(3, new LookAtPlayerGoal(this, Player.class, 8.0F));
        goalSelector.addGoal(4, new RandomLookAroundGoal(this));
        targetSelector.addGoal(1, new HurtByTargetGoal(this) {
            @Override public boolean canUse() {
                return (getLastHurtByMob() == null
                        || ElementalRelations.mayAttack(AnarchicEntity.this, getLastHurtByMob()))
                        && super.canUse();
            }
        });
        targetSelector.addGoal(2, ElementalRelations.enemyGoal(this));
    }

    @Override public void tick() {
        super.tick();
        if (actionAnimationTicks > 0) actionAnimationTicks--;
        if (level().isClientSide) return;
        updateRunState();
        updateAggro();
        if (pendingRitual != null) {
            getNavigation().stop();
            if (--ritualWindupTicks <= 0) finishRitual();
            return;
        }
        LivingEntity target = getTarget();
        if (target == null || !target.isAlive()) {
            nextRitualTick = -1;
            return;
        }
        if (nextRitualTick < 0) nextRitualTick = tickCount + 60 + random.nextInt(61);
        if (!getSensing().hasLineOfSight(target)
                || distanceToSqr(target) > SPELL_RANGE * SPELL_RANGE || tickCount < nextRitualTick) return;
        RitualDefinition ritual = distanceToSqr(target) <= SHOCKWAVE_RADIUS * SHOCKWAVE_RADIUS
                && random.nextBoolean() ? RitualDefinition.SHOCKWAVE : RitualDefinition.DEFLAGRATION;
        startRitual(ritual);
    }

    private void updateRunState() {
        if (--runStateTicks > 0) return;
        runStateTicks = 40 + random.nextInt(61);
        boolean running = random.nextFloat() < 0.35F;
        entityData.set(RUNNING, running);
        var speed = getAttribute(Attributes.MOVEMENT_SPEED);
        if (speed != null) speed.setBaseValue(running ? (isUncontrolled() ? 0.64D : 0.60D) : 0.26D);
    }

    private void updateAggro() {
        if (tickCount % AGGRO_SCAN_TICKS != 0) return;
        if (tickCount % PLAYER_AGGRO_ROLL_TICKS == 0) {
            Player nearestPlayer = level().getEntitiesOfClass(Player.class,
                            getBoundingBox().inflate(AGGRO_RADIUS),
                            player -> player.isAlive() && !player.isCreative() && !player.isSpectator()
                                    && distanceToSqr(player) <= AGGRO_RADIUS * AGGRO_RADIUS)
                    .stream().min((first, second) -> Double.compare(distanceToSqr(first), distanceToSqr(second)))
                    .orElse(null);
            if (nearestPlayer != null && getTarget() != nearestPlayer
                    && !ElementalRelations.isEnemy(this, getTarget()) && canAttack(nearestPlayer)
                    && random.nextFloat() < 0.40F) {
                setTarget(nearestPlayer);
            }
        }
        List<Mob> nearby = level().getEntitiesOfClass(Mob.class,
                getBoundingBox().inflate(AGGRO_RADIUS), mob -> mob != this && mob.isAlive()
                        && BuiltInRegistries.ENTITY_TYPE.getKey(mob.getType()).getNamespace().equals("minecraft")
                        && distanceToSqr(mob) <= AGGRO_RADIUS * AGGRO_RADIUS);
        Set<UUID> present = new HashSet<>();
        for (Mob mob : nearby) {
            UUID id = mob.getUUID();
            present.add(id);
            if (nearbyPotentialTargets.add(id) && random.nextBoolean()) {
                // Vanilla creatures keep one 50% roll per approach.
                hostilePotentialTargets.add(id);
            }
        }
        nearbyPotentialTargets.retainAll(present);
        hostilePotentialTargets.retainAll(present);

        LivingEntity target = getTarget();
        if (target != null && target.isAlive()) return;
        nearby.stream().filter(living -> hostilePotentialTargets.contains(living.getUUID())
                        && canAttack(living) && getSensing().hasLineOfSight(living))
                .min((first, second) -> Double.compare(distanceToSqr(first), distanceToSqr(second)))
                .ifPresent(this::setTarget);
    }

    private void startRitual(RitualDefinition ritual) {
        pendingRitual = ritual;
        ritualWindupTicks = RITUAL_WINDUP_TICKS;
        LivingEntity target = getTarget();
        ritualTargetPosition = target == null ? null
                : target.position().add(0.0D, target.getBbHeight() * 0.5D, 0.0D);
        actionVariant = ritual == RitualDefinition.DEFLAGRATION ? 2 : 3;
        actionAnimationTicks = actionAnimationDuration();
        level().broadcastEntityEvent(this, (byte) (65 + actionVariant));
        getNavigation().stop();
        playSound(SoundEvents.EVOKER_PREPARE_ATTACK, 0.8F, ritual == RitualDefinition.DEFLAGRATION ? 1.4F : 0.9F);
        if (ritual == RitualDefinition.DEFLAGRATION && ritualTargetPosition != null
                && level() instanceof ServerLevel serverLevel) {
            serverLevel.sendParticles(ModParticles.ENERGY_RAY,
                    ritualTargetPosition.x, ritualTargetPosition.y, ritualTargetPosition.z,
                    12, 0.4D, 0.2D, 0.4D, 0.01D);
            // Mark the corners and edge midpoints of the same square used at impact.
            double half = DEFLAGRATION_SIZE / 2;
            for (int x = -1; x <= 1; x++) {
                for (int z = -1; z <= 1; z++) {
                    if (x == 0 && z == 0) continue;
                    serverLevel.sendParticles(ModParticles.ENERGY_RAY, ritualTargetPosition.x + x * half,
                            target.getY() + 0.15D, ritualTargetPosition.z + z * half, 1, 0, 0, 0, 0);
                }
            }
        }
        if (ritual == RitualDefinition.SHOCKWAVE && level() instanceof ServerLevel serverLevel) {
            Vec3 center = position().add(0.0D, 0.15D, 0.0D);
            ModNetworking.sendRitualVisual(serverLevel, ritual, getEyePosition(), center, List.of());
        }
    }

    private void finishRitual() {
        RitualDefinition ritual = pendingRitual;
        pendingRitual = null;
        Vec3 impact = ritualTargetPosition;
        ritualTargetPosition = null;
        nextRitualTick = tickCount + (ritual == RitualDefinition.DEFLAGRATION ? 12 * 20 : 21 * 20);
        if (hasEffect(dev.espiral.arsenal.registry.ModEffects.BROKEN)) return;
        if (!(level() instanceof ServerLevel serverLevel)) return;
        int difficulty = difficultyIndex();
        if (difficulty < 0) return;
        if (ritual == RitualDefinition.DEFLAGRATION) {
            if (impact == null) return;
            ModNetworking.sendRitualVisual(serverLevel, ritual, getEyePosition(), impact, List.of(impact));
            int[] range = isUncontrolled() ? UNCONTROLLED_DEFLAGRATION[difficulty]
                    : STANDARD_DEFLAGRATION[difficulty];
            AABB area = AABB.ofSize(impact, DEFLAGRATION_SIZE, 3.0D, DEFLAGRATION_SIZE);
            for (LivingEntity victim : serverLevel.getEntitiesOfClass(LivingEntity.class, area,
                    living -> living != this && living.isAlive()
                            && area.contains(living.getX(), impact.y, living.getZ())
                            && ElementalRelations.mayAttack(this, living)
                            && !(living instanceof Player player && (player.isCreative() || player.isSpectator()))
                            && getSensing().hasLineOfSight(living))) {
                damageWithRitual(victim, rollDamage(range));
            }
        } else {
            Vec3 center = position().add(0.0D, 0.15D, 0.0D);
            int[] range = isUncontrolled() ? UNCONTROLLED_SHOCKWAVE[difficulty]
                    : STANDARD_SHOCKWAVE[difficulty];
            for (LivingEntity victim : serverLevel.getEntitiesOfClass(LivingEntity.class,
                    getBoundingBox().inflate(SHOCKWAVE_RADIUS),
                    living -> living != this && living.isAlive()
                            && ElementalRelations.mayAttack(this, living)
                            && !(living instanceof Player player && (player.isCreative() || player.isSpectator()))
                            && living.position().distanceToSqr(center) <= SHOCKWAVE_RADIUS * SHOCKWAVE_RADIUS)) {
                damageWithRitual(victim, rollDamage(range));
            }
        }
    }

    private float rollDamage(int[] range) {
        return range[0] + random.nextInt(range[1] - range[0] + 1);
    }

    private boolean damageWithRitual(LivingEntity target, float damage) {
        if (!ElementalRelations.mayAttack(this, target)) return false;
        boolean hit = DamageSystem.withRitual(ElementType.ENERGY,
                () -> target.hurt(damageSources().mobAttack(this), scaledCreatureDamage(adjustedDamage(damage) * 0.70F)));
        if (hit && isUncontrolled() && target instanceof Player) target.setSecondsOnFire(4);
        return hit;
    }

    @Override public boolean doHurtTarget(Entity target) {
        if (pendingRitual != null) return false;
        if (target instanceof LivingEntity living && !ElementalRelations.mayAttack(this, living)) return false;
        actionVariant = random.nextBoolean() ? 0 : 1;
        actionAnimationTicks = actionAnimationDuration();
        level().broadcastEntityEvent(this, (byte) (65 + actionVariant));
        int difficulty = difficultyIndex();
        if (difficulty < 0) return false;
        float damage = (isUncontrolled() ? UNCONTROLLED_MELEE : STANDARD_MELEE)[actionVariant][difficulty];
        boolean hit = target.hurt(damageSources().mobAttack(this),
                scaledCreatureDamage(effectAdjustedMeleeDamage(adjustedDamage(damage))));
        if (hit && isUncontrolled() && target instanceof Player player) player.setSecondsOnFire(4);
        playSound(ModSounds.ANARCHIC_ATTACK, 0.75F, 0.8F + random.nextFloat() * 0.3F);
        return hit;
    }

    private float adjustedDamage(float damage) {
        return damage * (isUncontrolled() ? UNCONTROLLED_DAMAGE_MULTIPLIER : STANDARD_DAMAGE_MULTIPLIER);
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
        if (id >= 65 && id <= 68) {
            actionVariant = id - 65;
            actionAnimationTicks = actionAnimationDuration();
            return;
        }
        super.handleEntityEvent(id);
    }

    @Override public void die(DamageSource source) {
        boolean explode = isUncontrolled() && !level().isClientSide && !deathExplosionTriggered;
        deathExplosionTriggered = true;
        if (explode) level().explode(this, getX(), getY(), getZ(), 2.4F, Level.ExplosionInteraction.MOB);
        super.die(source);
    }

    @Override protected SoundEvent getAmbientSound() { return ModSounds.ANARCHIC_AMBIENT; }
    @Override protected SoundEvent getHurtSound(DamageSource source) { return SoundEvents.ENDERMAN_HURT; }
    @Override protected SoundEvent getDeathSound() { return SoundEvents.ENDERMAN_DEATH; }

    @Override protected void dropCustomDeathLoot(DamageSource source, int looting, boolean killedByPlayer) {
        super.dropCustomDeathLoot(source, looting, killedByPlayer);
        spawnAtLocation(ModItems.CHAVE_ENERGIA);
        spawnAtLocation(ModItems.RELATORIO_DE_MISSAO);
        int level = Mth.clamp(looting, 0, 3);
        float[] componentChance = {0.80F, 0.90F, 0.95F, 1.0F};
        int[] componentMin = {1, 2, 3, 5};
        int[] componentMax = {4, 4, 5, 7};
        if (random.nextFloat() < componentChance[level]) {
            var components = ModItems.RITUAL_COMPONENTS.stream()
                    .filter(item -> item.element() == ElementType.ENERGY).toList();
            int count = componentMin[level] + random.nextInt(componentMax[level] - componentMin[level] + 1);
            spawnAtLocation(new ItemStack(components.get(random.nextInt(components.size())), count));
        }
        float[] ritualChance = isUncontrolled()
                ? new float[]{0.02F, 0.06F, 0.12F, 0.24F}
                : new float[]{0.01F, 0.04F, 0.08F, 0.16F};
        if (random.nextFloat() < ritualChance[level]) {
            List<RitualDefinition> rituals = isUncontrolled()
                    ? Arrays.stream(RitualDefinition.values())
                            .filter(ritual -> ritual.element() == ElementType.ENERGY).toList()
                    : List.of(RitualDefinition.DEFLAGRATION, RitualDefinition.SHOCKWAVE,
                            RitualDefinition.PHANTOM_LEAP);
            spawnAtLocation(new ItemStack(ModItems.ritualPaper(rituals.get(random.nextInt(rituals.size())))));
        }
        if (isUncontrolled()) {
            float[] flaskChance = {0.01F, 0.04F, 0.08F, 0.16F};
            if (random.nextFloat() < flaskChance[level]) {
                int count = level == 3 ? 1 + random.nextInt(2) : 1;
                spawnAtLocation(new ItemStack(ModItems.elementalFlask(ElementType.ENERGY), count));
            }
        }
    }
}
