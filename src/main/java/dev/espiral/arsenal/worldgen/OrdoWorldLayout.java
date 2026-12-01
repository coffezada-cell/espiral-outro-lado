package dev.espiral.arsenal.worldgen;

import dev.espiral.arsenal.EspiralArsenal;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.StructureSet;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import net.minecraft.world.phys.Vec3;

/** Up to four immutable, seed-dependent dry sites around the original world spawn. */
public final class OrdoWorldLayout extends SavedData {
    public static final ResourceKey<StructureSet> STRUCTURE_SET = ResourceKey.create(
            Registries.STRUCTURE_SET, EspiralArsenal.id("ordo_realitas"));
    private static final String SAVE_ID = "espiral_ordo_layout";
    private final BlockPos spawn;
    private final List<ChunkPos> positions;

    private OrdoWorldLayout(BlockPos spawn, List<ChunkPos> positions) {
        this.spawn = spawn.immutable();
        this.positions = List.copyOf(positions);
    }

    public static void install(ServerLevel level) {
        OrdoWorldLayout layout = level.getDataStorage().computeIfAbsent(OrdoWorldLayout::load,
                () -> create(level), SAVE_ID);
        ((OrdoPlacementState) level.getChunkSource().getGeneratorState()).espiral$setOrdoPositions(layout.positions);
    }

    /** Reuses the installed world layout; never searches terrain or loads/generates chunks. */
    public static Optional<BlockPos> nearestSite(ServerLevel level, Vec3 position) {
        OrdoWorldLayout layout = level.getDataStorage().get(OrdoWorldLayout::load, SAVE_ID);
        if (layout == null) return Optional.empty();
        return layout.nearestSite(position);
    }

    private Optional<BlockPos> nearestSite(Vec3 position) {
        return positions.stream().min(Comparator.comparingDouble(chunk -> {
            double dx = chunk.getMiddleBlockX() - position.x;
            double dz = chunk.getMiddleBlockZ() - position.z;
            return dx * dx + dz * dz;
        })).map(chunk -> new BlockPos(chunk.getMiddleBlockX(), 64, chunk.getMiddleBlockZ()));
    }

    private static OrdoWorldLayout create(ServerLevel level) {
        BlockPos spawn = level.getSharedSpawnPos();
        RandomSource random = RandomSource.create(level.getSeed() ^ 0x4553504952414cL);
        double angle = random.nextDouble() * Math.PI * 2;
        List<ChunkPos> sites = new ArrayList<>(4);
        for (int index = 0; index < 4; index++) {
            ChunkPos best = null;
            for (int batch = 0; batch < 4 && best == null; batch++) {
                List<SiteCandidate> candidates = new ArrayList<>();
                for (int attempt = 0; attempt < 24; attempt++) {
                    double direction = angle + index * Math.PI / 2 + (random.nextDouble() - 0.5) * 0.5;
                    double radius = 550 + random.nextDouble() * 280;
                    ChunkPos candidate = new ChunkPos(new BlockPos(
                            spawn.getX() + (int) Math.round(Math.cos(direction) * radius), 0,
                            spawn.getZ() + (int) Math.round(Math.sin(direction) * radius)));
                    if (!sites.contains(candidate)) candidates.add(new SiteCandidate(candidate, terrainScore(level, candidate)));
                }
                best = chooseDrySite(level, candidates, sites);
            }
            // A coast or ocean can occupy an entire quadrant. Search the whole spawn radius
            // instead of settling for a submerged base in that quadrant.
            for (int batch = 0; batch < 8 && best == null; batch++) {
                List<SiteCandidate> candidates = new ArrayList<>();
                for (int attempt = 0; attempt < 32; attempt++) {
                    double direction = random.nextDouble() * Math.PI * 2;
                    double radius = 100 + random.nextDouble() * 830;
                    ChunkPos candidate = new ChunkPos(new BlockPos(
                            spawn.getX() + (int) Math.round(Math.cos(direction) * radius), 0,
                            spawn.getZ() + (int) Math.round(Math.sin(direction) * radius)));
                    if (!sites.contains(candidate)) candidates.add(new SiteCandidate(candidate, terrainScore(level, candidate)));
                }
                best = chooseDrySite(level, candidates, sites);
            }
            if (best == null) {
                EspiralArsenal.LOGGER.warn("No dry Ordo Realitas site found for slot {} within 1,000 blocks of spawn", index + 1);
                continue;
            }
            // The farthest fallback center is 930 blocks away; the footprint remains inside 1,000.
            sites.add(best);
        }
        OrdoWorldLayout result = new OrdoWorldLayout(spawn, sites);
        result.setDirty();
        return result;
    }

    private static BoundingBox reservedBounds(ServerLevel level, ChunkPos chunk) {
        int x = chunk.getMiddleBlockX();
        int z = chunk.getMiddleBlockZ();
        int surface = level.getChunkSource().getGenerator().getFirstOccupiedHeight(x, z,
                Heightmap.Types.WORLD_SURFACE_WG, level, level.getChunkSource().randomState());
        // Include the subterranean rooms and roof, with a small vertical allowance for slopes.
        return new BoundingBox(x - 13, surface - 18, z - 13,
                x + 13, surface + 14, z + 13);
    }

    private record SiteCandidate(ChunkPos chunk, long score) {}

    private static ChunkPos chooseDrySite(ServerLevel level, List<SiteCandidate> candidates,
                                          List<ChunkPos> existingSites) {
        candidates.sort(Comparator.comparingLong(SiteCandidate::score));
        var generator = level.getChunkSource().getGenerator();
        var randomState = level.getChunkSource().randomState();
        return candidates.stream()
                .filter(candidate -> candidate.score() != Long.MAX_VALUE)
                .map(SiteCandidate::chunk)
                .filter(chunk -> existingSites.stream().noneMatch(existing -> {
                    long dx = chunk.getMiddleBlockX() - existing.getMiddleBlockX();
                    long dz = chunk.getMiddleBlockZ() - existing.getMiddleBlockZ();
                    return dx * dx + dz * dz < 64L * 64L;
                }))
                .filter(chunk -> OrdoTerrain.isDry(generator, randomState, level,
                        chunk.getMiddleBlockX(), chunk.getMiddleBlockZ()))
                .filter(chunk -> !VanillaStructureOverlap.intersects(level, reservedBounds(level, chunk)))
                .findFirst().orElse(null);
    }

    private static long terrainScore(ServerLevel level, ChunkPos chunk) {
        var generator = level.getChunkSource().getGenerator();
        var randomState = level.getChunkSource().randomState();
        int min = Integer.MAX_VALUE;
        int max = Integer.MIN_VALUE;
        for (int dx : new int[] {-13, 0, 13}) {
            for (int dz : new int[] {-13, 0, 13}) {
                int x = chunk.getMiddleBlockX() + dx;
                int z = chunk.getMiddleBlockZ() + dz;
                int surface = generator.getFirstOccupiedHeight(x, z, Heightmap.Types.WORLD_SURFACE_WG, level, randomState);
                int floor = generator.getFirstOccupiedHeight(x, z, Heightmap.Types.OCEAN_FLOOR_WG, level, randomState);
                if (surface != floor) return Long.MAX_VALUE;
                min = Math.min(min, surface);
                max = Math.max(max, surface);
            }
        }
        return (max - min) * 100L;
    }

    private static OrdoWorldLayout load(CompoundTag tag) {
        List<ChunkPos> positions = Arrays.stream(tag.getLongArray("Sites")).mapToObj(ChunkPos::new).toList();
        if (positions.size() > 4 || positions.stream().distinct().count() != positions.size()) {
            throw new IllegalStateException("Invalid saved Ordo Realitas layout: expected at most four distinct sites");
        }
        return new OrdoWorldLayout(BlockPos.of(tag.getLong("OriginalSpawn")), positions);
    }

    @Override
    public CompoundTag save(CompoundTag tag) {
        tag.putLong("OriginalSpawn", spawn.asLong());
        tag.putLongArray("Sites", positions.stream().mapToLong(ChunkPos::toLong).toArray());
        return tag;
    }
}
