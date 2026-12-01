package dev.espiral.arsenal.worldgen;

import net.minecraft.core.Holder;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.biome.BiomeSource;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.chunk.ChunkGeneratorStructureState;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureSet;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.level.levelgen.structure.placement.ConcentricRingsStructurePlacement;
import net.minecraft.world.level.levelgen.structure.placement.RandomSpreadStructurePlacement;
import net.minecraft.world.level.levelgen.structure.placement.StructurePlacement;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplateManager;

/** Checks prospective vanilla starts, including starts in chunks not generated yet. */
final class VanillaStructureOverlap {
    private static final int CLEARANCE_BLOCKS = 12;
    // Village roads and mineshaft pieces can extend far beyond their start chunk.
    private static final int SEARCH_CHUNKS = 32;

    private VanillaStructureOverlap() {}

    static boolean intersects(Structure.GenerationContext context, BoundingBox bounds) {
        ChunkGeneratorStructureState state = context.chunkGenerator().createState(
                context.registryAccess().lookupOrThrow(Registries.STRUCTURE_SET),
                context.randomState(), context.seed());
        return intersects(context.registryAccess(), context.chunkGenerator(), context.biomeSource(),
                context.randomState(), context.structureTemplateManager(), context.seed(),
                context.heightAccessor(), state, bounds);
    }

    static boolean intersects(ServerLevel level, BoundingBox bounds) {
        var chunkSource = level.getChunkSource();
        ChunkGenerator generator = chunkSource.getGenerator();
        return intersects(level.registryAccess(), generator, generator.getBiomeSource(),
                chunkSource.randomState(), level.getServer().getStructureManager(), level.getSeed(),
                level, chunkSource.getGeneratorState(), bounds);
    }

    private static boolean intersects(RegistryAccess registries, ChunkGenerator generator, BiomeSource biomes,
                                      RandomState randomState, StructureTemplateManager templates, long seed,
                                      LevelHeightAccessor height, ChunkGeneratorStructureState state,
                                      BoundingBox footprint) {
        BoundingBox protectedBounds = footprint.inflatedBy(CLEARANCE_BLOCKS);
        int minChunkX = Math.floorDiv(protectedBounds.minX(), 16) - SEARCH_CHUNKS;
        int maxChunkX = Math.floorDiv(protectedBounds.maxX(), 16) + SEARCH_CHUNKS;
        int minChunkZ = Math.floorDiv(protectedBounds.minZ(), 16) - SEARCH_CHUNKS;
        int maxChunkZ = Math.floorDiv(protectedBounds.maxZ(), 16) + SEARCH_CHUNKS;

        for (Holder<StructureSet> holder : state.possibleStructureSets()) {
            StructureSet set = holder.value();
            if (set.structures().stream().noneMatch(entry -> isVanilla(entry.structure()))) continue;
            StructurePlacement placement = set.placement();
            if (placement instanceof RandomSpreadStructurePlacement spread) {
                int spacing = spread.spacing();
                for (int regionX = Math.floorDiv(minChunkX, spacing);
                     regionX <= Math.floorDiv(maxChunkX, spacing); regionX++) {
                    for (int regionZ = Math.floorDiv(minChunkZ, spacing);
                         regionZ <= Math.floorDiv(maxChunkZ, spacing); regionZ++) {
                        ChunkPos candidate = spread.getPotentialStructureChunk(seed,
                                regionX * spacing, regionZ * spacing);
                        if (candidate.x < minChunkX || candidate.x > maxChunkX
                                || candidate.z < minChunkZ || candidate.z > maxChunkZ) continue;
                        if (placement.isStructureChunk(state, candidate.x, candidate.z)
                                && startIntersects(set, registries, generator, biomes, randomState,
                                templates, seed, candidate, height, protectedBounds)) return true;
                    }
                }
            } else if (placement instanceof ConcentricRingsStructurePlacement rings) {
                for (ChunkPos candidate : state.getRingPositionsFor(rings)) {
                    if (candidate.x < minChunkX || candidate.x > maxChunkX
                            || candidate.z < minChunkZ || candidate.z > maxChunkZ) continue;
                    if (placement.isStructureChunk(state, candidate.x, candidate.z)
                            && startIntersects(set, registries, generator, biomes, randomState,
                            templates, seed, candidate, height, protectedBounds)) return true;
                }
            }
        }
        return false;
    }

    private static boolean startIntersects(StructureSet set, RegistryAccess registries,
                                           ChunkGenerator generator, BiomeSource biomes,
                                           RandomState randomState, StructureTemplateManager templates,
                                           long seed, ChunkPos chunk, LevelHeightAccessor height,
                                           BoundingBox protectedBounds) {
        for (StructureSet.StructureSelectionEntry entry : set.structures()) {
            if (!isVanilla(entry.structure())) continue;
            Structure structure = entry.structure().value();
            StructureStart start = structure.generate(registries, generator, biomes, randomState,
                    templates, seed, chunk, 0, height, biome -> structure.biomes().contains(biome));
            if (start.isValid() && start.getBoundingBox().intersects(protectedBounds)) return true;
        }
        return false;
    }

    private static boolean isVanilla(Holder<Structure> structure) {
        return structure.unwrapKey().map(key -> key.location().getNamespace().equals("minecraft"))
                .orElse(false);
    }
}
