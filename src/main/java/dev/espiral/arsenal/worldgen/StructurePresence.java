package dev.espiral.arsenal.worldgen;

import dev.espiral.arsenal.EspiralArsenal;
import dev.espiral.arsenal.mixin.StructureTemplatePaletteAccessor;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerChunkEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.ChunkStatus;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceSerializationContext;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.WeakHashMap;
import java.util.concurrent.CompletableFuture;

/** Confirms authored blocks without requesting chunks. All world access stays on the server thread. */
public final class StructurePresence {
    public record Sample(BlockPos position, ResourceLocation block) {}
    private record Read(ServerLevel level, ChunkPos chunk, CompletableFuture<Optional<CompoundTag>> result) {}
    private static final ArrayDeque<Read> READS = new ArrayDeque<>();
    private static final Map<StructureTemplate, List<StructureTemplate.StructureBlockInfo>> SAMPLES = new WeakHashMap<>();
    private static Read active;

    private StructurePresence() {}

    public static void register() {
        ServerChunkEvents.CHUNK_LOAD.register((level, chunk) -> {
            var registry = level.registryAccess().registryOrThrow(net.minecraft.core.registries.Registries.STRUCTURE);
            for (var entry : chunk.getAllStarts().entrySet()) {
                var id = registry.getKey(entry.getKey());
                var start = entry.getValue();
                if (id != null && id.getNamespace().equals(EspiralArsenal.MOD_ID)
                        && start.isValid() && start.getChunkPos().equals(chunk.getPos()))
                    StructureNavigationIndex.record(level, id, chunk.getPos());
            }
        });
        ServerTickEvents.END_SERVER_TICK.register(server -> {
            if (active != null || READS.isEmpty()) return;
            Read read = READS.removeFirst();
            active = read;
            try {
                read.level.getChunkSource().chunkMap.read(read.chunk).whenComplete((saved, error) -> server.execute(() -> {
                    if (active != read) return;
                    active = null;
                    if (error != null) read.result.completeExceptionally(error);
                    else read.result.complete(saved);
                }));
            } catch (RuntimeException error) {
                active = null;
                read.result.completeExceptionally(error);
            }
        });
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> {
            if (active != null) active.result.complete(Optional.empty());
            active = null;
            while (!READS.isEmpty()) READS.removeFirst().result.complete(Optional.empty());
            SAMPLES.clear();
        });
    }

    /** One shared disk read per tick at most, with a bounded queue and no generation tickets. */
    public static CompletableFuture<Optional<CompoundTag>> readChunk(ServerLevel level, ChunkPos chunk) {
        if (active != null && active.level == level && active.chunk.equals(chunk)) return active.result;
        for (Read read : READS) if (read.level == level && read.chunk.equals(chunk)) return read.result;
        if (READS.size() >= 128) return CompletableFuture.completedFuture(Optional.empty());
        var result = new CompletableFuture<Optional<CompoundTag>>();
        READS.addLast(new Read(level, chunk, result));
        return result;
    }

    public static StructureStart savedStart(ServerLevel level, CompoundTag chunk, ResourceLocation id, ChunkPos expected) {
        if (!fullChunk(chunk, expected)) return null;
        CompoundTag start = chunk.getCompound("structures").getCompound("starts").getCompound(id.toString());
        if (!id.toString().equals(start.getString("id")) || start.getInt("ChunkX") != expected.x
                || start.getInt("ChunkZ") != expected.z) return null;
        try {
            return StructureStart.loadStaticStart(StructurePieceSerializationContext.fromLevel(level), start, level.getSeed());
        } catch (RuntimeException error) {
            EspiralArsenal.LOGGER.warn("Registro de estrutura inválido em {} {}", id, expected, error);
            return null;
        }
    }

    public static CompletableFuture<Optional<BlockPos>> confirm(ServerLevel level, ResourceLocation id, ChunkPos chunk) {
        var loaded = level.getChunkSource().getChunkNow(chunk.x, chunk.z);
        if (loaded != null) {
            var structure = level.registryAccess().registryOrThrow(net.minecraft.core.registries.Registries.STRUCTURE).get(id);
            if (structure == null || !loaded.getStatus().isOrAfter(ChunkStatus.FULL))
                return CompletableFuture.completedFuture(Optional.empty());
            return verify(level, loaded.getStartForStructure(structure));
        }
        return readChunk(level, chunk).thenCompose(saved -> verify(level,
                saved.map(tag -> savedStart(level, tag, id, chunk)).orElse(null)));
    }

    public static CompletableFuture<Optional<BlockPos>> verify(ServerLevel level, StructureStart start) {
        if (start == null || !start.isValid()) return CompletableFuture.completedFuture(Optional.empty());
        var samples = new ArrayList<Sample>();
        for (var piece : start.getPieces()) {
            if (piece instanceof SurfaceTemplatePiece surface) samples.addAll(surface.navigationSamples());
        }
        if (samples.size() < 3) return CompletableFuture.completedFuture(Optional.empty());
        // Every sampled part must be generated. A FULL start chunk alone does not establish that.
        Map<ChunkPos, List<Sample>> groups = new LinkedHashMap<>();
        for (Sample sample : samples)
            groups.computeIfAbsent(new ChunkPos(sample.position), ignored -> new ArrayList<>()).add(sample);
        List<CompletableFuture<Integer>> checks = new ArrayList<>();
        for (var group : groups.entrySet()) {
            ChunkPos pos = group.getKey();
            var loaded = level.getChunkSource().getChunkNow(pos.x, pos.z);
            if (loaded != null) {
                if (!loaded.getStatus().isOrAfter(ChunkStatus.FULL)) return CompletableFuture.completedFuture(Optional.empty());
                int matches = 0;
                for (Sample sample : group.getValue())
                    if (BuiltInRegistries.BLOCK.getKey(loaded.getBlockState(sample.position).getBlock()).equals(sample.block)) matches++;
                checks.add(CompletableFuture.completedFuture(matches));
            } else {
                checks.add(readChunk(level, pos).thenApply(saved -> {
                    if (saved.isEmpty() || !fullChunk(saved.get(), pos)) return -1;
                    int matches = 0;
                    for (Sample sample : group.getValue())
                        if (sample.block.equals(savedBlock(saved.get(), sample.position))) matches++;
                    return matches;
                }));
            }
        }
        return CompletableFuture.allOf(checks.toArray(CompletableFuture[]::new)).thenApply(ignored -> {
            int matches = 0;
            for (var check : checks) {
                int count = check.join();
                if (count < 0) return Optional.empty();
                matches += count;
            }
            return matches >= Math.max(3, (samples.size() * 2 + 2) / 3)
                    ? Optional.of(start.getBoundingBox().getCenter()) : Optional.empty();
        });
    }

    /** Spread evidence over a 4x4 grid, using built blocks instead of natural soil/stone. */
    static List<StructureTemplate.StructureBlockInfo> samples(StructureTemplate template) {
        return SAMPLES.computeIfAbsent(template, source -> {
            var palettes = ((StructureTemplatePaletteAccessor) source).espiral$palettes();
            if (palettes.isEmpty()) return List.of();
            Map<Integer, StructureTemplate.StructureBlockInfo> cells = new HashMap<>();
            int width = Math.max(1, source.getSize().getX());
            int depth = Math.max(1, source.getSize().getZ());
            for (var block : palettes.get(0).blocks()) {
                if (!builtBlock(BuiltInRegistries.BLOCK.getKey(block.state().getBlock()))) continue;
                int cell = Math.min(3, block.pos().getX() * 4 / width) + 4 * Math.min(3, block.pos().getZ() * 4 / depth);
                cells.putIfAbsent(cell, block);
            }
            return cells.entrySet().stream().sorted(Map.Entry.comparingByKey()).map(Map.Entry::getValue).toList();
        });
    }

    private static boolean builtBlock(ResourceLocation id) {
        if (id.getNamespace().equals(EspiralArsenal.MOD_ID)) return true;
        String path = id.getPath();
        return path.contains("brick") || path.contains("planks") || path.contains("concrete")
                || path.contains("glass") || path.endsWith("_stairs") || path.endsWith("_slab")
                || path.endsWith("_wool") || path.endsWith("_carpet") || path.endsWith("_door")
                || path.contains("bookshelf") || path.equals("barrel") || path.equals("chest")
                || path.equals("iron_bars") || path.contains("lantern");
    }

    private static boolean fullChunk(CompoundTag chunk, ChunkPos expected) {
        return "minecraft:full".equals(chunk.getString("Status"))
                && chunk.getInt("xPos") == expected.x && chunk.getInt("zPos") == expected.z;
    }

    /** Decode the padded 1.20.1 block-state palette without instantiating a chunk or its entities. */
    static ResourceLocation savedBlock(CompoundTag chunk, BlockPos pos) {
        var sections = chunk.getList("sections", Tag.TAG_COMPOUND);
        for (int i = 0; i < sections.size(); i++) {
            var section = sections.getCompound(i);
            if (section.getInt("Y") != (pos.getY() >> 4)) continue;
            var states = section.getCompound("block_states");
            var palette = states.getList("palette", Tag.TAG_COMPOUND);
            if (palette.isEmpty()) return null;
            int state = 0;
            if (palette.size() > 1) {
                int bits = Math.max(4, 32 - Integer.numberOfLeadingZeros(palette.size() - 1));
                int perLong = 64 / bits;
                int index = (pos.getY() & 15) * 256 + (pos.getZ() & 15) * 16 + (pos.getX() & 15);
                long[] packed = states.getLongArray("data");
                if (index / perLong >= packed.length) return null;
                state = (int) ((packed[index / perLong] >>> ((index % perLong) * bits)) & ((1L << bits) - 1));
            }
            return state >= palette.size() ? null : ResourceLocation.tryParse(palette.getCompound(state).getString("Name"));
        }
        return null;
    }
}
