package dev.espiral.arsenal.system;

import dev.espiral.arsenal.block.MembraneThinningBlock;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerChunkEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Tracks actual blocks in loaded chunks, including blocks placed by structure templates. */
public final class MembraneBlockSources {
    public static final double WEIGHT = 0.15D;
    private static final Map<ServerLevel, Map<Long, Set<BlockPos>>> SOURCES = new IdentityHashMap<>();

    private MembraneBlockSources() {}

    public static void register() {
        ServerChunkEvents.CHUNK_LOAD.register(MembraneBlockSources::loadChunk);
        ServerChunkEvents.CHUNK_UNLOAD.register(MembraneBlockSources::unloadChunk);
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> SOURCES.clear());
    }

    private static void loadChunk(ServerLevel level, LevelChunk chunk) {
        unloadChunk(level, chunk);
        LevelChunkSection[] sections = chunk.getSections();
        for (int index = 0; index < sections.length; index++) {
            LevelChunkSection section = sections[index];
            if (!section.maybeHas(state -> state.getBlock() instanceof MembraneThinningBlock)) continue;
            int bottom = chunk.getSectionYFromSectionIndex(index) << 4;
            for (int y = 0; y < 16; y++) for (int z = 0; z < 16; z++) for (int x = 0; x < 16; x++) {
                if (section.getBlockState(x, y, z).getBlock() instanceof MembraneThinningBlock) {
                    add(level, new BlockPos(chunk.getPos().getMinBlockX() + x, bottom + y,
                            chunk.getPos().getMinBlockZ() + z));
                }
            }
        }
    }

    private static void unloadChunk(ServerLevel level, LevelChunk chunk) {
        Map<Long, Set<BlockPos>> sections = SOURCES.get(level);
        if (sections == null) return;
        for (int y = chunk.getMinSection(); y < chunk.getMaxSection(); y++) {
            sections.remove(SectionPos.asLong(chunk.getPos().x, y, chunk.getPos().z));
        }
        if (sections.isEmpty()) SOURCES.remove(level);
    }

    public static void add(ServerLevel level, BlockPos pos) {
        SOURCES.computeIfAbsent(level, ignored -> new HashMap<>())
                .computeIfAbsent(SectionPos.asLong(pos), ignored -> new HashSet<>()).add(pos.immutable());
    }

    public static void remove(ServerLevel level, BlockPos pos) {
        Map<Long, Set<BlockPos>> sections = SOURCES.get(level);
        if (sections == null) return;
        long key = SectionPos.asLong(pos);
        Set<BlockPos> positions = sections.get(key);
        if (positions == null) return;
        positions.remove(pos);
        if (positions.isEmpty()) sections.remove(key);
        if (sections.isEmpty()) SOURCES.remove(level);
    }

    static List<BlockPos> nearby(ServerLevel level, AABB bounds) {
        Map<Long, Set<BlockPos>> sections = SOURCES.get(level);
        if (sections == null) return List.of();
        List<BlockPos> result = new ArrayList<>();
        for (int x = SectionPos.blockToSectionCoord(bounds.minX); x <= SectionPos.blockToSectionCoord(bounds.maxX); x++) {
            for (int y = SectionPos.blockToSectionCoord(bounds.minY); y <= SectionPos.blockToSectionCoord(bounds.maxY); y++) {
                for (int z = SectionPos.blockToSectionCoord(bounds.minZ); z <= SectionPos.blockToSectionCoord(bounds.maxZ); z++) {
                    Set<BlockPos> positions = sections.get(SectionPos.asLong(x, y, z));
                    if (positions != null) for (BlockPos pos : positions) {
                        if (bounds.contains(Vec3.atCenterOf(pos))) result.add(pos);
                    }
                }
            }
        }
        return result;
    }
}
