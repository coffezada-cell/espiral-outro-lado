package dev.espiral.arsenal.entity;

import dev.espiral.arsenal.registry.ModEntities;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;

/** Pickable outer body without block collision; damage is forwarded to the moving boss. */
public final class AracnasitaHurtbox extends Entity {
    private static final EntityDataAccessor<Integer> OWNER =
            SynchedEntityData.defineId(AracnasitaHurtbox.class, EntityDataSerializers.INT);

    public AracnasitaHurtbox(EntityType<? extends AracnasitaHurtbox> type, Level level) {
        super(type, level);
        noPhysics = true;
        setNoGravity(true);
    }

    public void bind(AracnasitaEntity owner) {
        entityData.set(OWNER, owner.getId());
        setPos(owner.getX(), owner.getY(), owner.getZ());
    }

    @Override public void tick() {
        super.tick();
        Entity owner = level().getEntity(entityData.get(OWNER));
        if (!(owner instanceof AracnasitaEntity boss) || !boss.isAlive()) {
            if (!level().isClientSide) discard();
            return;
        }
        setPos(boss.getX(), boss.getY(), boss.getZ());
    }

    public AracnasitaEntity owner() {
        Entity owner = level().getEntity(entityData.get(OWNER));
        return owner instanceof AracnasitaEntity boss && boss.isAlive() ? boss : null;
    }

    @Override public boolean hurt(DamageSource source, float amount) {
        AracnasitaEntity boss = owner();
        return boss != null && boss.hurt(source, amount);
    }

    @Override public boolean isPickable() { return true; }
    @Override public boolean canBeCollidedWith() { return false; }
    @Override protected void defineSynchedData() { entityData.define(OWNER, -1); }
    @Override protected void readAdditionalSaveData(CompoundTag tag) {}
    @Override protected void addAdditionalSaveData(CompoundTag tag) {}
}
