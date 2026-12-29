package dev.espiral.arsenal.entity;

import dev.espiral.arsenal.system.EffortManager;
import dev.espiral.arsenal.system.ElementType;
import dev.espiral.arsenal.registry.ModEffects;
import dev.espiral.arsenal.mixin.MobPersistenceAccessor;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import dev.espiral.arsenal.system.NaturalCrawlerSlots;
import net.minecraft.world.level.LevelAccessor;
import java.util.UUID;
import java.util.List;
import java.util.EnumSet;

/** One creature with a synchronized disguise and a permanent revealed form. */
public final class ShadowCrawlerEntity extends ElementalMonsterEntity {
    // Mob movement also scales forward input by speed; sqrt(0.1) matches a
    // player's normal walking acceleration at navigation speed 1.0.
    private static final double DISGUISED_MOVEMENT_SPEED = Math.sqrt(0.10D);
    private static final double REVEALED_MOVEMENT_SPEED = 0.30D;
    private static final float[][] SPINY_DAMAGE = {
            {10.5F, 17.0F, 23.5F},
            {11.5F, 17.0F, 22.5F},
            {14.0F, 22.5F, 30.0F}
    };
    private static final EntityDataAccessor<Boolean> REVEALED =
            SynchedEntityData.defineId(ShadowCrawlerEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<String> DISGUISE_UUID =
            SynchedEntityData.defineId(ShadowCrawlerEntity.class, EntityDataSerializers.STRING);
    private static final EntityDataAccessor<String> DISGUISE_NAME =
            SynchedEntityData.defineId(ShadowCrawlerEntity.class, EntityDataSerializers.STRING);
    private static final EntityDataAccessor<Integer> SOLO_DISGUISE =
            SynchedEntityData.defineId(ShadowCrawlerEntity.class, EntityDataSerializers.INT);
    private float disguiseDamage;
    private int nextTeleportTick;
    private BlockPos fearedFlame;
    private int fleeUntil;
    private int nextEscapeSearch;
    private static final float[] ESCAPE_ANGLES = {0, 0.79F, -0.79F, 1.57F, -1.57F};
    private static final int[] ESCAPE_HEIGHTS = {0, 1, -1, 2, -2};
    private int attackAnimationTicks;
    private int attackVariant;
    private boolean naturallySpawned;
    @Nullable private UUID spawnPlayer;

    @Override public boolean checkSpawnRules(LevelAccessor world, MobSpawnType reason) {
        if (!super.checkSpawnRules(world, reason)) return false;
        if (reason != MobSpawnType.NATURAL || !(world instanceof ServerLevel server)) return true;
        spawnPlayer = NaturalCrawlerSlots.get(server).availablePlayer(server, this);
        return spawnPlayer != null;
    }

    public void registerNaturalSpawn(ServerLevel level) {
        if (!naturallySpawned) return;
        var slots = NaturalCrawlerSlots.get(level);
        if (spawnPlayer == null) spawnPlayer = slots.availablePlayer(level, this);
        if (spawnPlayer != null && !slots.claim(spawnPlayer, getUUID())) spawnPlayer = null;
    }

    @Override public void remove(RemovalReason reason) {
        if (spawnPlayer != null && reason.shouldDestroy() && level() instanceof ServerLevel server) {
            NaturalCrawlerSlots.get(server).release(spawnPlayer, getUUID());
        }
        super.remove(reason);
    }


    public ShadowCrawlerEntity(EntityType<? extends ShadowCrawlerEntity> type, Level level) {
        super(type, level);
        setPersistenceRequired();
    }

    @Override protected void defineSynchedData() {
        super.defineSynchedData();
        entityData.define(REVEALED, false);
        entityData.define(DISGUISE_UUID, "");
        entityData.define(DISGUISE_NAME, "");
        entityData.define(SOLO_DISGUISE, 0);
    }

    public boolean isRevealed() { return entityData.get(REVEALED); }
    public String disguiseUuid() { return entityData.get(DISGUISE_UUID); }
    public String disguiseName() { return entityData.get(DISGUISE_NAME); }
    /** 0: Herobrine; 1: GOD; 2: Paçoqueiro. Chosen once on the server and saved. */
    public int soloDisguise() { return entityData.get(SOLO_DISGUISE); }
    public int attackAnimationTicks() { return attackAnimationTicks; }
    public int attackVariant() { return attackVariant; }
    @Override public ElementType element() { return ElementType.DEATH; }
    @Override public boolean removeWhenFarAway(double distanceToClosestPlayer) { return naturallySpawned; }

    public static AttributeSupplier.Builder createAttributes() {
        return createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 200.0D)
                .add(Attributes.ARMOR, 20.0D)
                .add(Attributes.MOVEMENT_SPEED, DISGUISED_MOVEMENT_SPEED)
                .add(Attributes.ATTACK_DAMAGE, 17.0D)
                .add(Attributes.FOLLOW_RANGE, 32.0D);
    }

    @Override protected void registerGoals() {
        goalSelector.addGoal(-1, new Goal() {
            { setFlags(EnumSet.of(Flag.MOVE)); }
            @Override public boolean canUse() { return isFleeingFlame(); }
            @Override public boolean canContinueToUse() { return isFleeingFlame(); }
            @Override public void start() { runFromFlame(); }
            @Override public void tick() {
                if (getNavigation().isDone()) runFromFlame();
            }
            @Override public void stop() { getNavigation().stop(); }
        });
        goalSelector.addGoal(0, new FleeBrightLightGoal());
        goalSelector.addGoal(1, new MeleeAttackGoal(this, 1.0D, true));
        goalSelector.addGoal(2, new WaterAvoidingRandomStrollGoal(this, 1.0D));
        goalSelector.addGoal(3, new RandomLookAroundGoal(this));
        targetSelector.addGoal(1, new HurtByTargetGoal(this));
        targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true));
    }

    @Override public SpawnGroupData finalizeSpawn(ServerLevelAccessor world, net.minecraft.world.DifficultyInstance difficulty,
                                                    MobSpawnType reason, @Nullable SpawnGroupData data,
                                                    @Nullable CompoundTag tag) {
        SpawnGroupData result = super.finalizeSpawn(world, difficulty, reason, data, tag);
        if (reason == MobSpawnType.NATURAL) {
            naturallySpawned = true;
            ((MobPersistenceAccessor) (Object) this).espiral$setPersistenceRequired(false);
        }
        if (world.getLevel().getServer() != null) {
            int roll = random.nextInt(100);
            if (roll == 0) entityData.set(SOLO_DISGUISE, 1);
            else if (roll <= 10) entityData.set(SOLO_DISGUISE, 2);
            else if (!world.getLevel().getServer().isSingleplayer()) {
                List<ServerPlayer> players = world.getLevel().getServer().getPlayerList().getPlayers();
                if (players.isEmpty()) return result;
                ServerPlayer player = players.get(random.nextInt(players.size()));
                entityData.set(DISGUISE_UUID, player.getUUID().toString());
                entityData.set(DISGUISE_NAME, player.getGameProfile().getName());
            }
        }
        return result;
    }

    @Override public void aiStep() {
        super.aiStep();
        if (attackAnimationTicks > 0) attackAnimationTicks--;
        if (level().isClientSide || !(level() instanceof ServerLevel server)) return;
        // Old saves have natural crawlers without an assigned player.
        if (naturallySpawned && spawnPlayer == null && tickCount % 20 == 0) registerNaturalSpawn(server);
        if (tickCount % 10 == 0 && isInBrightLight(server)) {
            addEffect(new MobEffectInstance(ModEffects.DEBILITATED, 30, 0, true, true));
        }
        if (isFleeingFlame()) return;
        LivingEntity target = getTarget();
        if (!isRevealed() && level().getMaxLocalRawBrightness(blockPosition()) < 8
                && (target == null || distanceToSqr(target) > 36.0D)) {
            getNavigation().stop();
        }
        if (++nextTeleportTick >= 20 && target instanceof Player player) {
            nextTeleportTick = 0;
            if (distanceToSqr(player) > 17.0D * 17.0D) teleportNear(server, player);
        }
    }

    @Override public void setTarget(@Nullable LivingEntity target) {
        super.setTarget(isFleeingFlame() ? null : target);
    }

    public void fleeProtectiveFlame(BlockPos pos) {
        fearedFlame = pos.immutable();
        fleeUntil = tickCount + 40;
        setTarget(null);
    }

    public boolean isFleeingFlame() {
        return fearedFlame != null && tickCount < fleeUntil;
    }

    private void runFromFlame() {
        if (tickCount < nextEscapeSearch) return;
        nextEscapeSearch = tickCount + 10;
        Vec3 source = Vec3.atCenterOf(fearedFlame);
        Vec3 away = position().subtract(source).multiply(1, 0, 1);
        if (away.horizontalDistanceSqr() < 0.001D) away = Vec3.directionFromRotation(0, getYRot());
        away = away.normalize();
        for (float angle : ESCAPE_ANGLES) {
            Vec3 direction = away.yRot(angle);
            BlockPos candidate = BlockPos.containing(position().add(direction.scale(6)));
            for (int dy : ESCAPE_HEIGHTS) {
                BlockPos feet = candidate.offset(0, dy, 0);
                if (!level().hasChunkAt(feet) || !canStandAt(feet)) continue;
                var path = getNavigation().createPath(feet, 0);
                if (path != null && path.canReach() && getNavigation().moveTo(path, 1.35D)) return;
            }
        }
    }

    private boolean isInBrightLight(ServerLevel server) {
        return server.getMaxLocalRawBrightness(blockPosition()) >= 8
                || server.isDay() && server.canSeeSky(blockPosition());
    }

    private final class FleeBrightLightGoal extends Goal {
        private BlockPos escape;

        private FleeBrightLightGoal() { setFlags(EnumSet.of(Flag.MOVE)); }

        @Override public boolean canUse() {
            if (!(level() instanceof ServerLevel server) || tickCount % 10 != 0
                    || !isInBrightLight(server)) return false;
            BlockPos origin = blockPosition();
            int bestLight = lightExposure(server, origin);
            escape = null;
            for (int i = 0; i < 24; i++) {
                BlockPos candidate = origin.offset(random.nextInt(21) - 10, random.nextInt(5) - 2,
                        random.nextInt(21) - 10);
                if (!server.hasChunkAt(candidate) || !canStandAt(candidate)) continue;
                int light = lightExposure(server, candidate);
                if (light < bestLight) { escape = candidate; bestLight = light; }
            }
            return escape != null;
        }

        @Override public boolean canContinueToUse() {
            return escape != null && !getNavigation().isDone()
                    && level() instanceof ServerLevel server && isInBrightLight(server);
        }

        @Override public void start() {
            getNavigation().moveTo(escape.getX() + 0.5D, escape.getY(), escape.getZ() + 0.5D, 1.2D);
        }
    }

    private static int lightExposure(ServerLevel server, BlockPos pos) {
        return server.getMaxLocalRawBrightness(pos)
                + (server.isDay() && server.canSeeSky(pos) ? 16 : 0);
    }

    private boolean canStandAt(BlockPos pos) {
        return level().getBlockState(pos).getCollisionShape(level(), pos).isEmpty()
                && level().getBlockState(pos.above()).getCollisionShape(level(), pos.above()).isEmpty()
                && level().getBlockState(pos.below()).isSolidRender(level(), pos.below());
    }

    private void teleportNear(ServerLevel server, Player player) {
        BlockPos center = player.blockPosition();
        for (int i = 0; i < 16; i++) {
            BlockPos pos = center.offset(random.nextInt(7) - 3, random.nextInt(5) - 2,
                    random.nextInt(7) - 3);
            if (!server.hasChunkAt(pos) || !canStandAt(pos) || server.getMaxLocalRawBrightness(pos) >= 8) continue;
            Vec3 old = position();
            teleportTo(pos.getX() + 0.5D, pos.getY(), pos.getZ() + 0.5D);
            server.sendParticles(ParticleTypes.SQUID_INK, old.x, old.y + 1.0D, old.z, 24, 0.4D, 0.8D, 0.4D, 0.02D);
            playSound(SoundEvents.ENDERMAN_TELEPORT, 0.7F, 0.65F);
            return;
        }
    }

    @Override public boolean doHurtTarget(Entity target) {
        if (isFleeingFlame() || !(target instanceof LivingEntity living) || !ElementalRelations.mayAttack(this, living)) return false;
        int difficulty = switch (level().getDifficulty()) {
            case EASY -> 0;
            case NORMAL -> 1;
            case HARD -> 2;
            case PEACEFUL -> -1;
        };
        if (difficulty < 0) return false;
        attackVariant = random.nextInt(2);
        attackAnimationTicks = 15;
        level().broadcastEntityEvent(this, (byte) (70 + attackVariant));
        float damage = SPINY_DAMAGE[random.nextInt(SPINY_DAMAGE.length)][difficulty] * 1.04F;
        if (level().getMaxLocalRawBrightness(blockPosition()) >= 9) damage -= 7.0F;
        boolean hit = target.hurt(damageSources().mobAttack(this), effectAdjustedMeleeDamage(damage));
        if (hit && target instanceof ServerPlayer player) {
            EffortManager.set(player, EffortManager.getCurrent(player) - 4, EffortManager.getMax(player));
        }
        return hit;
    }

    @Override public void handleEntityEvent(byte id) {
        if (id == 70 || id == 71) {
            attackVariant = id - 70;
            attackAnimationTicks = 15;
            return;
        }
        super.handleEntityEvent(id);
    }

    @Override public boolean hurt(DamageSource source, float amount) {
        float before = getHealth();
        boolean hit = super.hurt(source, amount);
        if (hit && !level().isClientSide && !isRevealed()) {
            disguiseDamage += Math.max(0.0F, before - getHealth());
            if (disguiseDamage >= 5.0F) reveal();
        }
        return hit;
    }

    private void reveal() {
        entityData.set(REVEALED, true);
        if (getAttribute(Attributes.MOVEMENT_SPEED) != null)
            getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(REVEALED_MOVEMENT_SPEED);
        if (level() instanceof ServerLevel server) {
            server.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.NETHER_WART_BLOCK.defaultBlockState()),
                    getX(), getY() + 1.0D, getZ(), 50, 0.5D, 0.8D, 0.5D, 0.1D);
            server.sendParticles(ParticleTypes.SMOKE, getX(), getY() + 1.0D, getZ(), 20, 0.4D, 0.7D, 0.4D, 0.03D);
        }
    }

    @Override public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putBoolean("Revealed", isRevealed());
        tag.putBoolean("EspiralNaturalCrawler", naturallySpawned);
        if (spawnPlayer != null) tag.putUUID("EspiralSpawnPlayer", spawnPlayer);
        tag.putFloat("DisguiseDamage", disguiseDamage);
        tag.putString("DisguiseUuid", disguiseUuid());
        tag.putString("DisguiseName", disguiseName());
        tag.putInt("SoloDisguise", soloDisguise());
    }

    @Override public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        naturallySpawned = tag.getBoolean("EspiralNaturalCrawler");
        spawnPlayer = tag.hasUUID("EspiralSpawnPlayer") ? tag.getUUID("EspiralSpawnPlayer") : null;
        entityData.set(REVEALED, tag.getBoolean("Revealed"));
        if (getAttribute(Attributes.MOVEMENT_SPEED) != null)
            getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(
                    isRevealed() ? REVEALED_MOVEMENT_SPEED : DISGUISED_MOVEMENT_SPEED);
        disguiseDamage = tag.getFloat("DisguiseDamage");
        entityData.set(DISGUISE_UUID, tag.getString("DisguiseUuid"));
        entityData.set(DISGUISE_NAME, tag.getString("DisguiseName"));
        entityData.set(SOLO_DISGUISE, Math.max(0, Math.min(2, tag.getInt("SoloDisguise"))));
    }
}
