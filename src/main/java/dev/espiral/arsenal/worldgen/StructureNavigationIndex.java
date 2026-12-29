package dev.espiral.arsenal.worldgen;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.saveddata.SavedData;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Remember observed starts independently of the current spacing/salt. Presence is checked at use time. */
public final class StructureNavigationIndex extends SavedData {
    private static final String SAVE_ID = "espiral_structure_navigation";
    private final Map<ResourceLocation, Set<Long>> starts = new HashMap<>();

    private static StructureNavigationIndex data(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(StructureNavigationIndex::load,
                StructureNavigationIndex::new, SAVE_ID);
    }

    public static void record(ServerLevel level, ResourceLocation id, ChunkPos chunk) {
        var data = data(level);
        if (data.starts.computeIfAbsent(id, ignored -> new LinkedHashSet<>()).add(chunk.toLong())) data.setDirty();
    }

    public static List<ChunkPos> starts(ServerLevel level, ResourceLocation id) {
        var positions = data(level).starts.get(id);
        return positions == null ? List.of() : positions.stream().map(ChunkPos::new).toList();
    }

    private static StructureNavigationIndex load(CompoundTag tag) {
        var data = new StructureNavigationIndex();
        var entries = tag.getCompound("Starts");
        for (String key : entries.getAllKeys()) {
            var id = ResourceLocation.tryParse(key);
            if (id == null) continue;
            var positions = new LinkedHashSet<Long>();
            for (long value : entries.getLongArray(key)) positions.add(value);
            data.starts.put(id, positions);
        }
        return data;
    }

    @Override public CompoundTag save(CompoundTag tag) {
        var entries = new CompoundTag();
        starts.forEach((id, positions) -> entries.putLongArray(id.toString(), positions.stream().mapToLong(Long::longValue).toArray()));
        tag.put("Starts", entries);
        return tag;
    }
}
