package dev.espiral.arsenal.entity;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.Level;

public final class AnarchicVillagerEntity extends AnarchicEntity implements CorruptedVillager {
    private static final EntityDataAccessor<Integer> STAGE = SynchedEntityData.defineId(AnarchicVillagerEntity.class, EntityDataSerializers.INT);
    private final VillagerCorruptionProgress corruption = new VillagerCorruptionProgress();

    public AnarchicVillagerEntity(EntityType<? extends AnarchicVillagerEntity> type, Level level) {
        super(type, level);
        addTag(VillagerCorruptionProgress.ORIGIN_TAG);
    }
    public static AttributeSupplier.Builder createVillagerAttributes() {
        return AnarchicEntity.createStandardAttributes().add(Attributes.MAX_HEALTH, 25).add(Attributes.ATTACK_DAMAGE, 3.64);
    }
    @Override protected void defineSynchedData() { super.defineSynchedData(); entityData.define(STAGE, 0); }
    @Override public int transformationStage() { return entityData.get(STAGE); }
    @Override public void setTransformationStage(int stage) { if (transformationStage() != stage) entityData.set(STAGE, stage); }
    @Override public VillagerCorruptionProgress corruption() { return corruption; }
    @Override public void tick() { super.tick(); corruption.tick(this); }
    @Override public void addAdditionalSaveData(CompoundTag tag) { super.addAdditionalSaveData(tag); corruption.save(tag); }
    @Override public void readAdditionalSaveData(CompoundTag tag) { super.readAdditionalSaveData(tag); corruption.load(tag); }
}
