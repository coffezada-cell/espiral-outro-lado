package dev.espiral.arsenal.entity;

import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundAddEntityPacket;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;

/** Visual-only entity, synchronized even for players who arrive mid-ritual. */
public final class MudTentacleEntity extends Entity {
    private static final EntityDataAccessor<Integer> TARGET_ID =
            SynchedEntityData.defineId(MudTentacleEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Long> START_TICK =
            SynchedEntityData.defineId(MudTentacleEntity.class, EntityDataSerializers.LONG);
    private static final EntityDataAccessor<Long> RELEASE_TICK =
            SynchedEntityData.defineId(MudTentacleEntity.class, EntityDataSerializers.LONG);
    public static final int EMERGE_TICKS = 10;
    public static final int DESCEND_TICKS = 10;

    public MudTentacleEntity(EntityType<? extends MudTentacleEntity> type, Level level) {
        super(type, level);
        noPhysics = true;
    }

    @Override protected void defineSynchedData() {
        entityData.define(TARGET_ID, -1);
        entityData.define(START_TICK, 0L);
        entityData.define(RELEASE_TICK, 0L);
    }

    public void bind(LivingEntity target, int durationTicks) {
        follow(target);
        entityData.set(TARGET_ID, target.getId());
        entityData.set(START_TICK, level().getGameTime());
        entityData.set(RELEASE_TICK, level().getGameTime() + durationTicks);
    }

    public void beginRelease() {
        if (!level().isClientSide && level().getGameTime() < entityData.get(RELEASE_TICK)) {
            entityData.set(RELEASE_TICK, level().getGameTime());
        }
    }

    public float animationAge(float partialTick) {
        return Math.max(0.0F, level().getGameTime() + partialTick - entityData.get(START_TICK));
    }

    public float releaseAge(float partialTick) {
        return level().getGameTime() + partialTick - entityData.get(RELEASE_TICK);
    }

    @Override public void tick() {
        super.tick();
        if (level().isClientSide) return;
        Entity target = level().getEntity(entityData.get(TARGET_ID));
        if (!(target instanceof LivingEntity living) || !living.isAlive()) beginRelease();
        else follow(living);
        if (level().getGameTime() >= entityData.get(RELEASE_TICK) + DESCEND_TICKS) discard();
    }

    private void follow(LivingEntity target) {
        double offset = target.getBbWidth() * 0.5D + 0.14D;
        double yaw = Math.toRadians(target.getYRot());
        setPos(target.getX() + Math.cos(yaw) * offset, target.getY(),
                target.getZ() + Math.sin(yaw) * offset);
    }

    @Override protected void readAdditionalSaveData(net.minecraft.nbt.CompoundTag tag) {}
    @Override protected void addAdditionalSaveData(net.minecraft.nbt.CompoundTag tag) {}

    @Override public Packet<ClientGamePacketListener> getAddEntityPacket() {
        return new ClientboundAddEntityPacket(this);
    }
}
