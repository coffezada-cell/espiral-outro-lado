package dev.espiral.arsenal.entity;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.Level;

public final class SludgeVillagerEntity extends SludgeSkeletonEntity implements CorruptedVillager {
    private static final EntityDataAccessor<Integer> STAGE = SynchedEntityData.defineId(SludgeVillagerEntity.class, EntityDataSerializers.INT);
    private final VillagerCorruptionProgress corruption = new VillagerCorruptionProgress();

    public SludgeVillagerEntity(EntityType<? extends SludgeVillagerEntity> type, Level level) {
        super(type, level);
        addTag(VillagerCorruptionProgress.ORIGIN_TAG);
    }
    public static AttributeSupplier.Builder createVillagerAttributes() {
        return SludgeSkeletonEntity.createSludgeAttributes().add(Attributes.MAX_HEALTH, 27.5).add(Attributes.ATTACK_DAMAGE, 4.55);
    }
    @Override protected void defineSynchedData() { super.defineSynchedData(); entityData.define(STAGE, 0); }
    @Override public int transformationStage() { return entityData.get(STAGE); }
    @Override public void setTransformationStage(int stage) { if (transformationStage() != stage) entityData.set(STAGE, stage); }
    @Override public VillagerCorruptionProgress corruption() { return corruption; }
    @Override public void tick() { super.tick(); corruption.tick(this); }
    @Override public void addAdditionalSaveData(CompoundTag tag) { super.addAdditionalSaveData(tag); corruption.save(tag); }
    @Override public void readAdditionalSaveData(CompoundTag tag) { super.readAdditionalSaveData(tag); corruption.load(tag); }

    @Override protected boolean leavesRemains() { return false; }
    @Override protected int meleeAnimationDuration() { return 25; }
    @Override protected void dropCustomDeathLoot(net.minecraft.world.damagesource.DamageSource source,
                                                int looting, boolean killedByPlayer) {
        super.dropCustomDeathLoot(source, looting, killedByPlayer);
        dev.espiral.arsenal.system.SludgeDeathLoot.drop(this, false, looting);
    }
}
