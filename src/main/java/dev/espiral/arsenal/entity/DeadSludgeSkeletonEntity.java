package dev.espiral.arsenal.entity;

import dev.espiral.arsenal.system.SludgeDeathLoot;
import dev.espiral.arsenal.registry.ModItems;
import dev.espiral.arsenal.registry.ModEntities;
import dev.espiral.arsenal.system.DamageSystem;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Items;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.level.Level;

public final class DeadSludgeSkeletonEntity extends Monster {
    private static final EntityDataAccessor<Boolean> ROOTED =
            SynchedEntityData.defineId(DeadSludgeSkeletonEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Integer> STAGE =
            SynchedEntityData.defineId(DeadSludgeSkeletonEntity.class, EntityDataSerializers.INT);
    private int lifeTicks;
    private int localStage = 1;
    private int stageAnimationTicks;
    private boolean acceleratedRevival;

    public DeadSludgeSkeletonEntity(EntityType<? extends DeadSludgeSkeletonEntity> type, Level level) {
        super(type, level);
        setPersistenceRequired();
        addTag("espiral_vulneravel_energia");
    }

    @Override protected void defineSynchedData() {
        super.defineSynchedData();
        entityData.define(ROOTED, false);
        entityData.define(STAGE, 1);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 2.0D)
                .add(Attributes.ARMOR, 0.0D)
                .add(Attributes.MOVEMENT_SPEED, 0.0D);
    }

    public boolean isRooted() { return getType() == ModEntities.DEAD_ROOTED || entityData.get(ROOTED); }
    public void setRooted(boolean rooted) { entityData.set(ROOTED, rooted); }
    public int stage() { return entityData.get(STAGE); }
    public int stageAnimationTicks() { return stageAnimationTicks; }
    /** Retroceder Espiral: advance the remains toward resurrection at twice the normal pace. */
    public void accelerateRevival() { acceleratedRevival = true; }
    @Override public boolean removeWhenFarAway(double distanceToClosestPlayer) { return false; }
    @Override public boolean isPushable() { return false; }

    @Override public void tick() {
        super.tick();
        if (level().isClientSide) {
            if (localStage != stage()) {
                localStage = stage();
                stageAnimationTicks = 0;
            } else stageAnimationTicks++;
            return;
        }
        if (!isAlive()) return;
        lifeTicks += acceleratedRevival ? 2 : 1;
        if (lifeTicks < 400) setStage(1);
        else if (lifeTicks < 900) setStage(2);
        else if (lifeTicks < 1100) setStage(3);
        else if (lifeTicks < 1107) setStage(4);
        else revive();
    }

    private void setStage(int stage) {
        if (stage() != stage) entityData.set(STAGE, stage);
    }

    private void revive() {
        if (!(level() instanceof ServerLevel serverLevel)) return;
        EntityType<? extends SludgeSkeletonEntity> type =
                isRooted() ? ModEntities.ROOTED : ModEntities.SLUDGE_SKELETON;
        SludgeSkeletonEntity skeleton = type.create(serverLevel);
        if (skeleton != null) {
            skeleton.moveTo(getX(), getY(), getZ(), getYRot(), 0.0F);
            skeleton.setHealth(skeleton.getMaxHealth() * 0.5F);
            VillagerCorruptionProgress.copyOrigin(this, skeleton);
            serverLevel.addFreshEntity(skeleton);
        }
        discard();
    }

    @Override protected InteractionResult mobInteract(Player player, InteractionHand hand) {
        var held = player.getItemInHand(hand);
        if (!held.is(Items.FLINT_AND_STEEL) || !isAlive()) return super.mobInteract(player, hand);
        if (!level().isClientSide) {
            var fire = new DamageSource(damageSources().onFire().typeHolder(), player);
            if (hurt(fire, Float.MAX_VALUE)) {
                playSound(SoundEvents.FLINTANDSTEEL_USE, 1.0F, 1.0F);
                held.hurtAndBreak(1, player, user -> user.broadcastBreakEvent(hand));
            }
        }
        return InteractionResult.sidedSuccess(level().isClientSide);
    }

    @Override public boolean hurt(DamageSource source, float amount) {
        if (!source.is(DamageTypeTags.IS_FIRE)
                && !"fireworks".equals(source.getMsgId())
                && !DamageSystem.isCurrentEnergyAttack(source)) return false;
        return super.hurt(source, amount);
    }

    @Override protected void dropCustomDeathLoot(DamageSource source, int looting, boolean killedByPlayer) {
        super.dropCustomDeathLoot(source, looting, killedByPlayer);
        spawnAtLocation(ModItems.CHAVE_MORTE);
        spawnAtLocation(ModItems.RELATORIO_DE_MISSAO);
        SludgeDeathLoot.drop(this, isRooted(), looting);
    }

    @Override public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putBoolean("Rooted", isRooted());
        tag.putInt("LifeTicks", lifeTicks);
        tag.putBoolean("AcceleratedRevival", acceleratedRevival);
    }

    @Override public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        setRooted(tag.getBoolean("Rooted"));
        lifeTicks = Math.max(0, tag.getInt("LifeTicks"));
        acceleratedRevival = tag.getBoolean("AcceleratedRevival");
        setStage(lifeTicks < 400 ? 1 : lifeTicks < 900 ? 2 : lifeTicks < 1100 ? 3 : 4);
    }
}
