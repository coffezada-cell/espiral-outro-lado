package dev.espiral.arsenal.worldgen;

import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.grower.AbstractTreeGrower;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.feature.ConfiguredFeature;

/** Uses the swamp trees where space permits, with the existing compact tree for smaller planting sites. */
public final class VigiliaTreeGrower extends AbstractTreeGrower {
    private static final AbstractTreeGrower COMPACT = new AbstractTreeGrower() {
        @Override protected ResourceKey<ConfiguredFeature<?, ?>> getConfiguredFeature(RandomSource random, boolean flowers) {
            return VigiliaSwamp.COMPACT_TREE;
        }
    };

    @Override protected ResourceKey<ConfiguredFeature<?, ?>> getConfiguredFeature(RandomSource random, boolean flowers) {
        return random.nextFloat() < 0.85F ? VigiliaSwamp.TALL_TREE : VigiliaSwamp.TREE;
    }

    @Override public boolean growTree(ServerLevel level, ChunkGenerator generator, BlockPos pos,
                                      BlockState sapling, RandomSource random) {
        return super.growTree(level, generator, pos, sapling, random)
                || COMPACT.growTree(level, generator, pos, sapling, random);
    }
}
