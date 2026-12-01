package dev.espiral.arsenal.block;

import dev.espiral.arsenal.system.ConsumingFlames;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/** Timers use persisted world data and vanilla scheduled ticks, never client ticks. */
public final class ConsumingFlameBlock extends Block {
    private static final VoxelShape BASE = Block.box(3, 0, 3, 13, 3, 13);

    public ConsumingFlameBlock(Properties properties) { super(properties); }

    @Override public void onPlace(BlockState state, Level level, BlockPos pos,
                                  BlockState previous, boolean moving) {
        super.onPlace(state, level, pos, previous, moving);
        if (!previous.is(this) && level instanceof ServerLevel server) {
            ConsumingFlames.update(server, pos);
            server.scheduleTick(pos, this, 20);
        }
    }

    @Override public void onRemove(BlockState state, Level level, BlockPos pos,
                                   BlockState next, boolean moving) {
        if (!next.is(this) && level instanceof ServerLevel server) ConsumingFlames.remove(server, pos);
        super.onRemove(state, level, pos, next, moving);
    }

    @Override public void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        ConsumingFlames.update(level, pos);
        level.scheduleTick(pos, this, 20);
    }

    @Override public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        if (random.nextInt(3) == 0)
            level.addParticle(ParticleTypes.SMOKE, pos.getX() + 0.3 + random.nextDouble() * 0.4,
                    pos.getY() + 0.7, pos.getZ() + 0.3 + random.nextDouble() * 0.4, 0, 0.025, 0);
    }

    @Override public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos,
                                         CollisionContext context) { return BASE; }
}
