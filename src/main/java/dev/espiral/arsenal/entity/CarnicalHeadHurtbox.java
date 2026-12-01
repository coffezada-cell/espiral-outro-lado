package dev.espiral.arsenal.entity;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;

/** A synchronized, non-living hit target: never counts as another paranormal creature. */
public final class CarnicalHeadHurtbox extends Entity {
    private static final EntityDataAccessor<Integer> OWNER =
            SynchedEntityData.defineId(CarnicalHeadHurtbox.class, EntityDataSerializers.INT);

    public CarnicalHeadHurtbox(EntityType<? extends CarnicalHeadHurtbox> type, Level level) {
        super(type, level);
        noPhysics = true;
        setNoGravity(true);
    }
    public void bind(CarnicalEntity owner) {
        entityData.set(OWNER, owner.getId());
        follow(owner);
    }
    private void follow(CarnicalEntity owner) {
        var bounds = owner.firearmHeadBounds();
        setPos(bounds.getCenter().x, bounds.minY, bounds.getCenter().z);
        setBoundingBox(bounds);
    }
    @Override public void tick() {
        super.tick();
        Entity owner = level().getEntity(entityData.get(OWNER));
        if (owner instanceof CarnicalEntity boss && boss.isAlive()) follow(boss);
        else if (!level().isClientSide) discard();
    }
    @Override public boolean hurt(DamageSource source, float amount) {
        Entity owner = level().getEntity(entityData.get(OWNER));
        return owner instanceof CarnicalEntity boss && boss.hurtHead(source, amount);
    }
    @Override public boolean isPickable() { return true; }
    @Override public boolean canBeCollidedWith() { return false; }
    @Override protected void defineSynchedData() { entityData.define(OWNER, -1); }
    @Override protected void readAdditionalSaveData(CompoundTag tag) {}
    @Override protected void addAdditionalSaveData(CompoundTag tag) {}
}
