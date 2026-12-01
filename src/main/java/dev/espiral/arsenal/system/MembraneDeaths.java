package dev.espiral.arsenal.system;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.ArrayList;
import java.util.List;

final class MembraneDeaths extends SavedData {
    static final long MAX_AGE = 6L * 60L * 20L;
    private static final String SAVE_ID = "espiral_membrane_deaths";
    private final List<Death> deaths = new ArrayList<>();

    static MembraneDeaths get(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(MembraneDeaths::load, MembraneDeaths::new, SAVE_ID);
    }

    private static MembraneDeaths load(CompoundTag tag) {
        MembraneDeaths result = new MembraneDeaths();
        ListTag entries = tag.getList("VillagerDeaths", Tag.TAG_COMPOUND);
        for (int index = 0; index < entries.size(); index++) {
            CompoundTag entry = entries.getCompound(index);
            result.deaths.add(new Death(BlockPos.of(entry.getLong("Position")), entry.getLong("Time")));
        }
        return result;
    }

    void record(BlockPos position, long gameTime) {
        deaths.add(new Death(position.immutable(), gameTime));
        prune(gameTime);
        setDirty();
    }

    void prune(long gameTime) {
        if (deaths.removeIf(death -> gameTime < death.time() || gameTime - death.time() >= MAX_AGE)) {
            setDirty();
        }
    }

    List<Death> nearby(BlockPos position, double radius) {
        double radiusSquared = radius * radius;
        return deaths.stream().filter(death -> death.position().distSqr(position) <= radiusSquared).toList();
    }

    @Override public CompoundTag save(CompoundTag tag) {
        ListTag entries = new ListTag();
        for (Death death : deaths) {
            CompoundTag entry = new CompoundTag();
            entry.putLong("Position", death.position().asLong());
            entry.putLong("Time", death.time());
            entries.add(entry);
        }
        tag.put("VillagerDeaths", entries);
        return tag;
    }

    record Death(BlockPos position, long time) {}
}
