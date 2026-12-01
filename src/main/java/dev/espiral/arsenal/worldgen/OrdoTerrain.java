package dev.espiral.arsenal.worldgen;

import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.RandomState;

/** The 27x27 Ordo footprint plus a three-block dry margin around its basement. */
final class OrdoTerrain {
    static final int DRY_RADIUS = 16;

    private OrdoTerrain() {}

    static boolean isDry(ChunkGenerator generator, RandomState randomState,
                         LevelHeightAccessor height, int centerX, int centerZ) {
        // Check sparse columns first: most rejected candidates are in a river or ocean.
        for (int x = centerX - DRY_RADIUS; x <= centerX + DRY_RADIUS; x += 4) {
            for (int z = centerZ - DRY_RADIUS; z <= centerZ + DRY_RADIUS; z += 4) {
                if (hasSurfaceWater(generator, randomState, height, x, z)) return false;
            }
        }
        for (int x = centerX - DRY_RADIUS; x <= centerX + DRY_RADIUS; x++) {
            for (int z = centerZ - DRY_RADIUS; z <= centerZ + DRY_RADIUS; z++) {
                if (hasSurfaceWater(generator, randomState, height, x, z)) return false;
            }
        }
        return true;
    }

    private static boolean hasSurfaceWater(ChunkGenerator generator, RandomState randomState,
                                           LevelHeightAccessor height, int x, int z) {
        int surface = generator.getFirstOccupiedHeight(x, z, Heightmap.Types.WORLD_SURFACE_WG,
                height, randomState);
        int ground = generator.getFirstOccupiedHeight(x, z, Heightmap.Types.OCEAN_FLOOR_WG,
                height, randomState);
        return surface != ground;
    }
}
