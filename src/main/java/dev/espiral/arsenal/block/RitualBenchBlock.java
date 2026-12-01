package dev.espiral.arsenal.block;

import dev.espiral.arsenal.menu.PlayerLinkedContainer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LecternBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.joml.Vector3f;

public final class RitualBenchBlock extends PlayerLinkedBenchBlock {
    public static final BooleanProperty CIRCLE = BooleanProperty.create("circle");

    public RitualBenchBlock(Properties properties) {
        super(PlayerLinkedContainer.Type.RITUALS, properties);
        registerDefaultState(defaultBlockState().setValue(CIRCLE, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(CIRCLE);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return super.getStateForPlacement(context);
    }

    @Override
    public VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos,
                                        CollisionContext context) {
        return lecternState(state).getCollisionShape(level, pos, context);
    }

    @Override
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos,
                               CollisionContext context) {
        return lecternState(state).getShape(level, pos, context);
    }

    private static BlockState lecternState(BlockState state) {
        return Blocks.LECTERN.defaultBlockState().setValue(LecternBlock.FACING, state.getValue(FACING));
    }

    public static void deactivateCircle(ServerLevel level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        if (!(state.getBlock() instanceof RitualBenchBlock) || !state.getValue(CIRCLE)) return;
        level.setBlock(pos, state.setValue(CIRCLE, false), Block.UPDATE_ALL);

        DustParticleOptions redDust = new DustParticleOptions(new Vector3f(0.85F, 0.02F, 0.06F), 1.2F);
        double centerX = pos.getX() + 0.5D;
        double centerZ = pos.getZ() + 0.5D;
        for (int ring = 0; ring < 3; ring++) {
            double radius = 1.35D - ring * 0.38D;
            for (int point = 0; point < 32; point++) {
                double angle = point * Math.PI * 2.0D / 32.0D + ring * 0.25D;
                double x = centerX + Math.cos(angle) * radius;
                double z = centerZ + Math.sin(angle) * radius;
                double inwardX = (centerX - x) * 0.12D;
                double inwardZ = (centerZ - z) * 0.12D;
                level.sendParticles(redDust, x, pos.getY() + 0.12D + ring * 0.07D, z,
                        1, inwardX, 0.08D + ring * 0.04D, inwardZ, 0.02D);
            }
        }
        level.sendParticles(ParticleTypes.SMOKE, centerX, pos.getY() + 0.4D, centerZ,
                18, 0.22D, 0.15D, 0.22D, 0.02D);
        level.sendParticles(ParticleTypes.POOF, centerX, pos.getY() + 0.16D, centerZ,
                12, 0.28D, 0.04D, 0.28D, 0.01D);
        level.playSound(null, pos, SoundEvents.FIRE_EXTINGUISH, SoundSource.BLOCKS, 0.9F, 1.2F);
    }

    @Override
    public void onPlace(BlockState state, Level level, BlockPos pos, BlockState previous, boolean moving) {
        super.onPlace(state, level, pos, previous, moving);
        if (!level.isClientSide && !previous.is(this) && !state.getValue(CIRCLE)) {
            level.scheduleTick(pos, this, 1);
        }
    }

    public static void redstonePlaced(Level level, BlockPos redstonePos) {
        if (level.isClientSide) return;
        for (int x = -1; x <= 1; x++) {
            for (int z = -1; z <= 1; z++) {
                if (x == 0 && z == 0) continue;
                BlockPos pos = redstonePos.offset(x, 0, z);
                if (!level.hasChunkAt(pos)) continue;
                BlockState state = level.getBlockState(pos);
                if (state.getBlock() instanceof RitualBenchBlock bench && !state.getValue(CIRCLE)) {
                    level.scheduleTick(pos, bench, 1);
                }
            }
        }
    }

    @Override
    public void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        if (state.getValue(CIRCLE)) return;
        for (int x = -1; x <= 1; x++) {
            for (int z = -1; z <= 1; z++) {
                if (x == 0 && z == 0) continue;
                BlockPos dustPos = pos.offset(x, 0, z);
                if (!level.hasChunkAt(dustPos) || !level.getBlockState(dustPos).is(Blocks.REDSTONE_WIRE)) return;
            }
        }
        level.setBlock(pos, state.setValue(CIRCLE, true), Block.UPDATE_ALL);
        for (int x = -1; x <= 1; x++) {
            for (int z = -1; z <= 1; z++) {
                if (x != 0 || z != 0) level.removeBlock(pos.offset(x, 0, z), false);
            }
        }
        DustParticleOptions dust = new DustParticleOptions(new Vector3f(0.85F, 0.02F, 0.06F), 1.5F);
        for (int point = 0; point < 48; point++) {
            double angle = point * Math.PI * 2.0D / 48.0D;
            double x = pos.getX() + 0.5D + Math.cos(angle) * 1.35D;
            double z = pos.getZ() + 0.5D + Math.sin(angle) * 1.35D;
            level.sendParticles(dust, x, pos.getY() + 0.12D, z, 3, 0.04D, 0.16D, 0.04D, 0.0D);
            level.sendParticles(ParticleTypes.ENCHANT, x, pos.getY() + 0.3D, z, 2, 0.12D, 0.4D, 0.12D, 0.2D);
        }
        level.sendParticles(ParticleTypes.SOUL, pos.getX() + 0.5D, pos.getY() + 0.8D,
                pos.getZ() + 0.5D, 24, 0.6D, 0.5D, 0.6D, 0.03D);
        level.playSound(null, pos, SoundEvents.EVOKER_PREPARE_SUMMON, SoundSource.BLOCKS, 0.8F, 0.8F);
    }
}
