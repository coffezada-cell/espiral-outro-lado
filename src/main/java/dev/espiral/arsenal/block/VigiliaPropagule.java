package dev.espiral.arsenal.block;

import dev.espiral.arsenal.registry.VigiliaWood;
import dev.espiral.arsenal.worldgen.VigiliaSwamp;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.MangrovePropaguleBlock;
import net.minecraft.world.level.block.grower.AbstractTreeGrower;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.feature.ConfiguredFeature;

public final class VigiliaPropagule extends MangrovePropaguleBlock {
    private static final AbstractTreeGrower GROWER = new AbstractTreeGrower() {
        @Override protected ResourceKey<ConfiguredFeature<?, ?>> getConfiguredFeature(RandomSource random, boolean flowers) {
            return random.nextFloat() < .85F ? VigiliaSwamp.TALL_TREE : VigiliaSwamp.TREE;
        }
    };
    private static final AbstractTreeGrower COMPACT_GROWER = new AbstractTreeGrower() {
        @Override protected ResourceKey<ConfiguredFeature<?, ?>> getConfiguredFeature(RandomSource random, boolean flowers) {
            return VigiliaSwamp.COMPACT_TREE;
        }
    };

    public VigiliaPropagule(Properties properties) { super(properties); }

    @Override public boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
        return state.getValue(HANGING) ? level.getBlockState(pos.above()).is(VigiliaWood.LEAVES) : super.canSurvive(state, level, pos);
    }

    @Override public void randomTick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        if (state.getValue(HANGING) || level.getMaxLocalRawBrightness(pos.above()) >= 9) {
            super.randomTick(state, level, pos, random);
        }
    }

    @Override public void advanceTree(ServerLevel level, BlockPos pos, BlockState state, RandomSource random) {
        if (state.getValue(STAGE) == 0) {
            level.setBlock(pos, state.cycle(STAGE), 4);
            return;
        }
        var generator = level.getChunkSource().getGenerator();
        if (!GROWER.growTree(level, generator, pos, state, random)) {
            COMPACT_GROWER.growTree(level, generator, pos, state, random);
        }
    }
}
