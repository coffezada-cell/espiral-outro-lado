package dev.espiral.arsenal.entity;

import dev.espiral.arsenal.EspiralArsenal;
import dev.espiral.arsenal.registry.ModEffects;
import dev.espiral.arsenal.registry.ModEntities;
import dev.espiral.arsenal.mixin.MobPersistenceAccessor;
import dev.espiral.arsenal.worldgen.VigiliaSwamp;
import net.minecraft.core.BlockPos;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.Difficulty;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.tags.TagKey;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.AvoidEntityGoal;
import net.minecraft.world.entity.ai.goal.RandomSwimmingGoal;
import net.minecraft.world.entity.ai.control.MoveControl;
import net.minecraft.world.entity.ai.navigation.PathNavigation;
import net.minecraft.world.entity.ai.navigation.WaterBoundPathNavigation;
import net.minecraft.world.level.pathfinder.BlockPathTypes;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

/** Death-element sludge variant; shares sludge combat but dies without leaving revivable remains. */
public final class AfogadoEntity extends SludgeSkeletonEntity {
    private static final EntityDataAccessor<Integer> TEXTURE =
            SynchedEntityData.defineId(AfogadoEntity.class, EntityDataSerializers.INT);
    public static final TagKey<Item> PROTECTIVE_TORCHES =
            TagKey.create(Registries.ITEM, EspiralArsenal.id("tochas_de_protecao"));
    private static final double TORCH_RADIUS = 3.0D;

    private final PathNavigation landNavigation;
    private final PathNavigation waterNavigation;
    private final MoveControl landMovement;
    private final MoveControl waterMovement;

    public AfogadoEntity(EntityType<? extends AfogadoEntity> type, Level level) {
        super(type, level);
        landNavigation = navigation;
        landMovement = moveControl;
        waterNavigation = new WaterBoundPathNavigation(this, level);
        waterMovement = new SwimMoveControl();
        setPathfindingMalus(BlockPathTypes.WATER, 0);
        if (!level.isClientSide) setTextureVariant(random.nextInt(2));
    }

    @Override protected void defineSynchedData() {
        super.defineSynchedData();
        entityData.define(TEXTURE, 0);
    }

    public static AttributeSupplier.Builder createAttributes(boolean crawling) {
        return createSludgeAttributes()
                .add(Attributes.MAX_HEALTH, crawling ? 50.0D : 40.0D)
                .add(Attributes.ARMOR, crawling ? 14.0D : 8.0D);
    }

    public boolean isCrawling() { return getType() == ModEntities.CRAWLING_AFOGADO; }
    @Override public boolean canBreatheUnderwater() { return true; }
    @Override public boolean isInvulnerableTo(DamageSource source) {
        return source.is(DamageTypes.DROWN) || super.isInvulnerableTo(source);
    }

    /** The biome spawn table controls rarity; valid Vigilia water needs no extra random veto. */
    public static boolean checkWaterSpawnRules(EntityType<AfogadoEntity> type, ServerLevelAccessor level,
                                               MobSpawnType reason, BlockPos pos, RandomSource random) {
        return level.getDifficulty() != Difficulty.PEACEFUL
                && level.getBiome(pos).is(VigiliaSwamp.BIOME)
                && level.getFluidState(pos).is(FluidTags.WATER)
                && level.getFluidState(pos.below()).is(FluidTags.WATER);
    }

    @Override public boolean checkSpawnRules(net.minecraft.world.level.LevelAccessor level, MobSpawnType reason) {
        if (reason != MobSpawnType.NATURAL) return super.checkSpawnRules(level, reason);
        // Natural underwater spawning is valid during both day and night.
        return level.getDifficulty() != Difficulty.PEACEFUL && level.getBiome(blockPosition()).is(VigiliaSwamp.BIOME)
                && level.getFluidState(blockPosition()).is(FluidTags.WATER);
    }

    @Override public boolean checkSpawnObstruction(LevelReader level) {
        // Terrestrial Mob's default check rejects liquids, including valid underwater positions.
        return level.isUnobstructed(this);
    }

    @Override @Nullable public SpawnGroupData finalizeSpawn(ServerLevelAccessor level, DifficultyInstance difficulty,
                                                           MobSpawnType reason, @Nullable SpawnGroupData group,
                                                           @Nullable CompoundTag tag) {
        SpawnGroupData result = super.finalizeSpawn(level, difficulty, reason, group, tag);
        if (reason == MobSpawnType.NATURAL || reason == MobSpawnType.CHUNK_GENERATION)
            ((MobPersistenceAccessor) (Object) this).espiral$setPersistenceRequired(false);
        return result;
    }

    @Override public boolean removeWhenFarAway(double distance) { return !isPersistenceRequired(); }

    public int textureVariant() { return entityData.get(TEXTURE); }
    public int attackAnimationDuration() { return meleeAnimationDuration(); }
    public void setTextureVariant(int value) { entityData.set(TEXTURE, Mth.clamp(value, 0, 1)); }
    @Override protected boolean mayRun() { return !isCrawling(); }
    @Override protected int meleeVariants() { return isCrawling() ? 2 : 3; }
    @Override protected int meleeAnimationDuration() { return isCrawling() ? 15 : 25; }

    public static boolean holdsProtectiveTorch(LivingEntity living) {
        return living instanceof Player player && player.isAlive() && !player.isSpectator()
                && (player.getMainHandItem().is(PROTECTIVE_TORCHES)
                || player.getOffhandItem().is(PROTECTIVE_TORCHES));
    }

    @Override protected void registerGoals() {
        super.registerGoals();
        goalSelector.addGoal(1, new RandomSwimmingGoal(this, 1.0, 30) {
            @Override public boolean canUse() {
                return isInWater() && getTarget() == null && super.canUse();
            }
            @Override public boolean canContinueToUse() {
                return isInWater() && getTarget() == null && super.canContinueToUse();
            }
        });
        goalSelector.addGoal(0, new AvoidEntityGoal<>(this, Player.class, (float) TORCH_RADIUS,
                1.0D, 1.0D, AfogadoEntity::holdsProtectiveTorch) {
            @Override public boolean canContinueToUse() {
                return toAvoid != null && holdsProtectiveTorch(toAvoid) && super.canContinueToUse();
            }
        });
    }

    @Override public void updateSwimming() {
        super.updateSwimming();
        if (level().isClientSide) return;
        // Use land paths when chasing a target onto the shore.
        boolean swim = isInWater() && (getTarget() == null || getTarget().isInWater());
        PathNavigation desired = swim ? waterNavigation : landNavigation;
        if (navigation != desired) {
            navigation.stop();
            navigation = desired;
            moveControl = swim ? waterMovement : landMovement;
        }
        setSwimming(swim);
    }

    private final class SwimMoveControl extends MoveControl {
        SwimMoveControl() { super(AfogadoEntity.this); }

        @Override public void tick() {
            mob.setSpeed(0.0F);
            if (operation != Operation.MOVE_TO || navigation.isDone()) return;
            Vec3 direction = new Vec3(wantedX, wantedY, wantedZ).subtract(mob.position());
            double distance = direction.length();
            if (distance < 0.05D) return;
            double speed = speedModifier * mob.getAttributeValue(Attributes.MOVEMENT_SPEED);
            Vec3 desiredVelocity = direction.scale(Math.min(speed, distance) / distance);
            mob.setDeltaMovement(mob.getDeltaMovement().lerp(desiredVelocity, 0.3D));
            if (direction.horizontalDistanceSqr() > 0.001D) {
                float yaw = (float) Math.toDegrees(Math.atan2(direction.z, direction.x)) - 90.0F;
                mob.setYRot(rotlerp(mob.getYRot(), yaw, 15.0F));
                mob.yBodyRot = mob.getYRot();
            }
        }
    }

    @Override public void travel(Vec3 input) {
        if (isEffectiveAi() && isSwimming() && isInWater()) {
            moveRelative(0.1F, input);
            move(MoverType.SELF, getDeltaMovement());
            setDeltaMovement(getDeltaMovement().scale(0.9D));
        } else super.travel(input);
    }

    @Override public void tick() {
        super.tick();
        if (level().isClientSide || !isAlive() || tickCount % 10 != 0) return;
        boolean protectedPlayerNearby = !level().getEntitiesOfClass(Player.class,
                getBoundingBox().inflate(TORCH_RADIUS), player -> holdsProtectiveTorch(player)
                        && distanceToSqr(player) <= TORCH_RADIUS * TORCH_RADIUS).isEmpty();
        if (protectedPlayerNearby) {
            addEffect(new MobEffectInstance(ModEffects.FRIGHTENED, 30, 0));
            setTarget(null);
        }
    }

    @Override public void setTarget(@Nullable LivingEntity target) {
        if (target != null && holdsProtectiveTorch(target)
                && distanceToSqr(target) <= TORCH_RADIUS * TORCH_RADIUS) target = null;
        super.setTarget(target);
    }

    @Override public boolean doHurtTarget(Entity target) {
        return !hasEffect(ModEffects.FRIGHTENED) && super.doHurtTarget(target);
    }

    @Override protected boolean leavesRemains() { return false; }

    @Override protected void dropCustomDeathLoot(net.minecraft.world.damagesource.DamageSource source,
                                                 int looting, boolean killedByPlayer) {
        super.dropCustomDeathLoot(source, looting, killedByPlayer);
        dev.espiral.arsenal.system.SludgeDeathLoot.drop(this, false, looting);
    }

    @Override public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putInt("AfogadoTexture", textureVariant());
    }

    @Override public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        if (tag.contains("AfogadoTexture")) setTextureVariant(tag.getInt("AfogadoTexture"));
    }
}
