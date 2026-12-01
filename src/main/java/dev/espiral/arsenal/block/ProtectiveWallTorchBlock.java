package dev.espiral.arsenal.block;

import dev.espiral.arsenal.registry.ModParticles;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.WallTorchBlock;
import net.minecraft.world.level.block.state.BlockState;

public final class ProtectiveWallTorchBlock extends WallTorchBlock {
    public ProtectiveWallTorchBlock(Properties properties) { super(properties, ModParticles.PROTECTIVE_FLAME_SIGIL); }

    @Override public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        ProtectiveLightBehavior.animateTorch(state, level, pos, random);
    }

    @Override public void onPlace(BlockState state, Level level, BlockPos pos, BlockState previous, boolean moving) {
        super.onPlace(state, level, pos, previous, moving);
        ProtectiveLightBehavior.onPlace(state, level, pos, previous);
    }

    @Override public void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        ProtectiveLightBehavior.tick(state, level, pos);
    }

    @Override public void entityInside(BlockState state, Level level, BlockPos pos, Entity entity) {
        ProtectiveLightBehavior.burn(level, pos, entity);
        super.entityInside(state, level, pos, entity);
    }

    @Override public void stepOn(Level level, BlockPos pos, BlockState state, Entity entity) {
        ProtectiveLightBehavior.burn(level, pos, entity);
        super.stepOn(level, pos, state, entity);
    }
}
