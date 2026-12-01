package dev.espiral.arsenal.entity;

/** Shared synchronized transformation state for the four elemental villager variants. */
public interface CorruptedVillager {
    VillagerCorruptionProgress corruption();
    int transformationStage();
    void setTransformationStage(int stage);
}
