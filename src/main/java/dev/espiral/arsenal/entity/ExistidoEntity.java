package dev.espiral.arsenal.entity;

import net.minecraft.nbt.CompoundTag;
import dev.espiral.arsenal.registry.ModEntities;
import dev.espiral.arsenal.registry.ModItems;
import dev.espiral.arsenal.registry.ModParticles;
import dev.espiral.arsenal.registry.ModSounds;
import dev.espiral.arsenal.system.EffortManager;
import dev.espiral.arsenal.system.ElementType;
import dev.espiral.arsenal.system.DamageSystem;
import dev.espiral.arsenal.system.RitualDefinition;
import net.minecraft.core.BlockPos;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.Arrays;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.jetbrains.annotations.Nullable;

/** Neutral observer and its permanently hostile Lembrado variant. */
public class ExistidoEntity extends ElementalMonsterEntity {
    private static final EntityDataAccessor<Boolean> RUNNING =
            SynchedEntityData.defineId(ExistidoEntity.class, EntityDataSerializers.BOOLEAN);
    private static final int RITUAL_COOLDOWN_TICKS = 160;
    private static final float DAMAGE_MULTIPLIER = 0.60F;
    private static final int STARE_DELAY_TICKS = 5 * 20;
    private static final float[][][] MELEE_DAMAGE = {
            {{7.5F, 13.0F, 18.5F}, {8.0F, 13.0F, 18.0F}},
            {{8.5F, 14.0F, 19.5F}, {9.0F, 14.0F, 19.0F}}
    };
    private static final float[][] RITUAL_DAMAGE = {
            {14.0F, 20.0F, 26.0F},
            {20.0F, 26.0F, 32.0F}
    };

    private int actionVariant;
    private int actionAnimationTicks;
    private long nextRitualTick;
    private boolean inCombat;
    private final Map<UUID, Integer> stareTicks = new HashMap<>();
    private int effortDrained;

    public ExistidoEntity(EntityType<? extends ExistidoEntity> type, Level level) {
        super(type, level);
        setPersistenceRequired();
        addTag("espiral_vulneravel_sangue");
    }

    @Override protected void defineSynchedData() {
        super.defineSynchedData();
        entityData.define(RUNNING, false);
    }

    public boolean isRemembered() { return getType() == ModEntities.LEMBRADO; }

    @Override public boolean canBeLeashed(Player player) { return !isRemembered(); }
    @Override public ElementType element() { return ElementType.KNOWLEDGE; }
    public boolean isRunning() { return entityData.get(RUNNING); }
    public int actionVariant() { return actionVariant; }
    public int actionAnimationTicks() { return actionAnimationTicks; }

    @Override public boolean removeWhenFarAway(double distanceToClosestPlayer) { return false; }
    @Override protected boolean shouldDespawnInPeaceful() { return isRemembered(); }
    @Override public boolean isPreventingPlayerRest(Player player) { return isRemembered() || isRunning(); }

    @Override public void setTarget(@Nullable LivingEntity target) {
        super.setTarget(target instanceof Player player && (player.isCreative() || player.isSpectator())
                ? null : target);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return createAttributes(0.15D);
    }

    public static AttributeSupplier.Builder createRememberedAttributes() {
        return createAttributes(0.17D);
    }

    private static AttributeSupplier.Builder createAttributes(double movementSpeed) {
        return createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 50.0D)
                .add(Attributes.ARMOR, 2.0D)
                .add(Attributes.MOVEMENT_SPEED, movementSpeed)
                .add(Attributes.ATTACK_DAMAGE, 13.0D * DAMAGE_MULTIPLIER)
                .add(Attributes.FOLLOW_RANGE, 32.0D);
    }

    @Override protected void registerGoals() {
        goalSelector.addGoal(1, new MeleeAttackGoal(this, 2.0D, true));
        goalSelector.addGoal(2, new ObservePlayerGoal());
        goalSelector.addGoal(3, new WaterAvoidingRandomStrollGoal(this, 1.0D));
        goalSelector.addGoal(4, new RandomLookAroundGoal(this));
        targetSelector.addGoal(1, new HurtByTargetGoal(this) {
            @Override public boolean canUse() {
                return (getLastHurtByMob() == null
                        || ElementalRelations.mayAttack(ExistidoEntity.this, getLastHurtByMob()))
                        && super.canUse();
            }
        });
        targetSelector.addGoal(2, ElementalRelations.enemyGoal(this));
        targetSelector.addGoal(3, new HuntPlayerGoal());
    }

    @Override public void tick() {
        super.tick();
        if (actionAnimationTicks > 0) actionAnimationTicks--;
        if (level().isClientSide) return;

        boolean running = getTarget() != null && getTarget().isAlive();
        if (entityData.get(RUNNING) != running) entityData.set(RUNNING, running);
        if (!isRemembered()) drainEffortForStaringPlayers();
        if (isRemoved()) return;
        if (isRemembered() && tickCount % 4 == 0 && level() instanceof ServerLevel serverLevel) {
            serverLevel.sendParticles(ModParticles.MIND_SOUL, getX(), getY() + 0.9D, getZ(),
                    2, 0.35D, 0.6D, 0.35D, 0.015D);
        }
        if (!running) {
            inCombat = false;
            nextRitualTick = 0;
            return;
        }
        long now = level().getGameTime();
        if (!inCombat) {
            inCombat = true;
            nextRitualTick = now + RITUAL_COOLDOWN_TICKS;
        }
        LivingEntity target = getTarget();
        if (now >= nextRitualTick && target != null && distanceToSqr(target) <= 144.0D
                && getSensing().hasLineOfSight(target)) {
            castUnmakeSynapse(target);
            nextRitualTick = now + RITUAL_COOLDOWN_TICKS;
        }
    }

    private void drainEffortForStaringPlayers() {
        Set<UUID> staring = new HashSet<>();

        for (Player player : level().getEntitiesOfClass(Player.class, getBoundingBox().inflate(14.0D),
                candidate -> candidate.isAlive() && !candidate.isCreative() && !candidate.isSpectator()
                        && distanceToSqr(candidate) <= 14.0D * 14.0D)) {
            Vec3 eyes = player.getEyePosition();
            Vec3 end = eyes.add(player.getLookAngle().scale(14.0D));
            var intersection = getBoundingBox().inflate(0.1D).clip(eyes, end);
            if (intersection.isEmpty() || level().clip(new ClipContext(eyes, intersection.get(),
                    ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player)).getType()
                    != HitResult.Type.MISS) continue;
            UUID id = player.getUUID();
            staring.add(id);
            int ticks = stareTicks.merge(id, 1, Integer::sum);
            if (ticks >= STARE_DELAY_TICKS && (ticks - STARE_DELAY_TICKS) % 20 == 0
                    && player instanceof ServerPlayer serverPlayer) {
                drainEffort(serverPlayer, 1);
                if (isRemoved()) return;
            }
        }
        stareTicks.keySet().retainAll(staring);
    }

    private void drainEffort(ServerPlayer player, int amount) {
        int before = EffortManager.getCurrent(player);
        if (before <= 0) return;
        EffortManager.set(player, before - amount, EffortManager.getMax(player));
        if (isRemembered() || this instanceof CorruptedVillager) return;
        effortDrained += before - EffortManager.getCurrent(player);
        if (effortDrained >= 5) becomeRemembered(player);
    }

    @Override public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putInt("EspiralEffortDrained", effortDrained);
    }

    @Override public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        effortDrained = Math.max(0, tag.getInt("EspiralEffortDrained"));
    }

    private void becomeRemembered(ServerPlayer player) {
        if (!(level() instanceof ServerLevel serverLevel)) return;
        ExistidoEntity remembered = ModEntities.LEMBRADO.create(serverLevel);
        if (remembered == null) return;
        remembered.moveTo(getX(), getY(), getZ(), getYRot(), getXRot());
        remembered.setHealth(Math.min(remembered.getMaxHealth(), getHealth()));
        if (hasCustomName()) remembered.setCustomName(getCustomName());
        remembered.setTarget(player);
        VillagerCorruptionProgress.copyOrigin(this, remembered);
        if (!serverLevel.addFreshEntity(remembered)) return;
        serverLevel.sendParticles(ModParticles.MIND_SOUL, getX(), getY() + 0.9D, getZ(),
                40, 0.5D, 0.8D, 0.5D, 0.05D);
        playSound(SoundEvents.EVOKER_CAST_SPELL, 1.0F, 0.75F);
        discard();
    }

    private void castUnmakeSynapse(LivingEntity target) {
        if (hasEffect(dev.espiral.arsenal.registry.ModEffects.BROKEN)) return;
        if (!ElementalRelations.mayAttack(this, target)) return;
        int difficulty = difficultyIndex();
        if (difficulty < 0) return;
        actionVariant = 2;
        actionAnimationTicks = 25;
        level().broadcastEntityEvent(this, (byte) 67);
        addEffect(new MobEffectInstance(MobEffects.GLOWING, 40, 0));
        if (level() instanceof ServerLevel serverLevel) {
            serverLevel.sendParticles(ModParticles.MIND_SOUL, getX(), getY() + 0.9D, getZ(),
                    32, 0.65D, 0.85D, 0.65D, 0.07D);
        }
        playSound(SoundEvents.EVOKER_CAST_SPELL, 0.9F, isRemembered() ? 1.15F : 0.85F);
        boolean hit = DamageSystem.withRitual(ElementType.KNOWLEDGE,
                () -> target.hurt(damageSources().indirectMagic(this, this),
                        scaledCreatureDamage(RITUAL_DAMAGE[isRemembered() ? 1 : 0][difficulty] * DAMAGE_MULTIPLIER)));
        if (hit && target instanceof ServerPlayer player) {
            drainEffort(player, isRemembered() ? 8 : 5);
        }
    }

    @Override public boolean doHurtTarget(Entity target) {
        if (target instanceof LivingEntity living && !ElementalRelations.mayAttack(this, living)) return false;
        int difficulty = difficultyIndex();
        if (difficulty < 0) return false;
        actionVariant = random.nextInt(2);
        actionAnimationTicks = 25;
        level().broadcastEntityEvent(this, (byte) (65 + actionVariant));
        return target.hurt(damageSources().mobAttack(this),
                scaledCreatureDamage(effectAdjustedMeleeDamage(MELEE_DAMAGE[isRemembered() ? 1 : 0]
                        [actionVariant][difficulty] * DAMAGE_MULTIPLIER)));
    }

    @Override public boolean hurt(DamageSource source, float amount) {
        boolean hit = super.hurt(source, amount);
        if (hit && !level().isClientSide && source.getEntity() instanceof LivingEntity attacker
                && attacker != this) {
            setTarget(attacker);
        }
        return hit;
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
            actionAnimationTicks = 25;
            return;
        }
        super.handleEntityEvent(id);
    }

    @Override protected SoundEvent getAmbientSound() { return ModSounds.EXISTIDO_AMBIENT; }
    @Override public int getAmbientSoundInterval() { return 400; }
    @Override protected SoundEvent getHurtSound(DamageSource source) { return SoundEvents.HUSK_HURT; }
    @Override protected SoundEvent getDeathSound() { return SoundEvents.HUSK_DEATH; }

    @Override protected void dropCustomDeathLoot(DamageSource source, int looting, boolean killedByPlayer) {
        super.dropCustomDeathLoot(source, looting, killedByPlayer);
        spawnAtLocation(ModItems.CHAVE_CONHECIMENTO);
        spawnAtLocation(ModItems.RELATORIO_DE_MISSAO);
        int level = Mth.clamp(looting, 0, 3);
        float[] componentChance = {0.80F, 0.90F, 0.95F, 1.0F};
        int[] componentMin = {1, 2, 3, 5};
        int[] componentMax = {4, 4, 5, 7};
        if (random.nextFloat() < componentChance[level]) {
            var components = ModItems.RITUAL_COMPONENTS.stream()
                    .filter(item -> item.element() == ElementType.KNOWLEDGE).toList();
            int count = componentMin[level] + random.nextInt(componentMax[level] - componentMin[level] + 1);
            spawnAtLocation(new ItemStack(components.get(random.nextInt(components.size())), count));
        }
        if (isRemembered()) {
            float[] ritualChance = {0.02F, 0.06F, 0.12F, 0.24F};
            if (random.nextFloat() < ritualChance[level]) {
                List<RitualDefinition> rituals = Arrays.stream(RitualDefinition.values())
                        .filter(ritual -> ritual.element() == ElementType.KNOWLEDGE).toList();
                spawnAtLocation(ModItems.ritualPaper(rituals.get(random.nextInt(rituals.size()))));
            }
            float[] flaskChance = {0.01F, 0.04F, 0.08F, 0.16F};
            if (random.nextFloat() < flaskChance[level]) {
                spawnAtLocation(new ItemStack(ModItems.elementalFlask(ElementType.KNOWLEDGE),
                        level == 3 ? 1 + random.nextInt(2) : 1));
            }
        } else {
            float[] ritualChance = {0.01F, 0.04F, 0.08F, 0.16F};
            if (random.nextFloat() < ritualChance[level]) {
                List<RitualDefinition> rituals = List.of(RitualDefinition.UNMAKE_SYNAPSE,
                        RitualDefinition.GUIDED_BY_WHISPERS, RitualDefinition.OCCULT_SIGHT);
                spawnAtLocation(ModItems.ritualPaper(rituals.get(random.nextInt(rituals.size()))));
            }
        }
    }

    private final class HuntPlayerGoal extends Goal {
        private Player candidate;

        private HuntPlayerGoal() { setFlags(EnumSet.of(Flag.TARGET)); }

        @Override public boolean canUse() {
            if (!isRemembered() || ElementalRelations.isEnemy(ExistidoEntity.this, getTarget())) return false;
            candidate = level().getEntitiesOfClass(Player.class, getBoundingBox().inflate(32.0D),
                            player -> player.isAlive() && !player.isSpectator() && !player.isCreative())
                    .stream().min(Comparator.comparingDouble(ExistidoEntity.this::distanceToSqr))
                    .orElse(null);
            return candidate != null;
        }

        @Override public boolean canContinueToUse() {
            return candidate != null && candidate.isAlive() && !candidate.isSpectator()
                    && !candidate.isCreative() && distanceToSqr(candidate) <= 32.0D * 32.0D
                    && !ElementalRelations.isEnemy(ExistidoEntity.this, getTarget());
        }

        @Override public void start() { setTarget(candidate); }
        @Override public void tick() { if (getTarget() != candidate) setTarget(candidate); }
        @Override public void stop() {
            if (getTarget() == candidate) setTarget(null);
            candidate = null;
        }
    }

    private final class ObservePlayerGoal extends Goal {
        private Player observed;
        private int nextAngleSearch;

        private ObservePlayerGoal() { setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK)); }

        @Override public boolean canUse() {
            if (isRemembered() || getTarget() != null) return false;
            observed = level().getEntitiesOfClass(Player.class, getBoundingBox().inflate(14.0D),
                            player -> player.isAlive() && !player.isSpectator() && !player.isCreative())
                    .stream().filter(player -> distanceToSqr(player) <= 196.0D)
                    .min(Comparator.comparingDouble(ExistidoEntity.this::distanceToSqr)).orElse(null);
            return observed != null;
        }

        @Override public boolean canContinueToUse() {
            return observed != null && observed.isAlive() && !observed.isSpectator() && !observed.isCreative()
                    && getTarget() == null && distanceToSqr(observed) <= 196.0D;
        }

        @Override public void tick() {
            getLookControl().setLookAt(observed, 30.0F, 30.0F);
            if (getSensing().hasLineOfSight(observed)) {
                getNavigation().stop();
                return;
            }
            if (--nextAngleSearch > 0) return;
            nextAngleSearch = 20;
            Vec3 toward = observed.position().subtract(position());
            if (toward.horizontalDistanceSqr() < 0.01D) return;
            Vec3 side = new Vec3(-toward.z, 0.0D, toward.x).normalize();
            Vec3 forward = new Vec3(toward.x, 0.0D, toward.z).normalize();
            for (double distance : new double[]{2.0D, -2.0D, 3.5D, -3.5D}) {
                Vec3 point = position().add(side.scale(distance)).add(forward.scale(0.6D));
                BlockPos feet = BlockPos.containing(point);
                if (!level().getBlockState(feet).getCollisionShape(level(), feet).isEmpty()) continue;
                Vec3 eye = point.add(0.0D, getEyeHeight(), 0.0D);
                HitResult hit = level().clip(new ClipContext(eye, observed.getEyePosition(),
                        ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, ExistidoEntity.this));
                if (hit.getType() == HitResult.Type.MISS
                        && getNavigation().moveTo(point.x, point.y, point.z, 0.8D)) return;
            }
            getNavigation().moveTo(observed, 0.8D);
        }

        @Override public void stop() {
            getNavigation().stop();
            observed = null;
            nextAngleSearch = 0;
        }
    }
}
