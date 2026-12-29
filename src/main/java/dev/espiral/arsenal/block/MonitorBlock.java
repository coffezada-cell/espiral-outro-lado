package dev.espiral.arsenal.block;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.minecraft.util.Mth;

public final class MonitorBlock extends HorizontalDirectionalBlock {
    public static final IntegerProperty SCREEN = IntegerProperty.create("screen", 0, 4);
    public static final IntegerProperty TILT = IntegerProperty.create("tilt", 0, 3);
    private static final VoxelShape SIGN_COLLISION = box(6, 0, 6, 10, 16, 10);

    public MonitorBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(TILT, 0).setValue(SCREEN, 0));
    }

    @Override protected void createBlockStateDefinition(StateDefinition.Builder<net.minecraft.world.level.block.Block, BlockState> builder) {
        builder.add(FACING, TILT, SCREEN);
    }

    @Override public BlockState getStateForPlacement(BlockPlaceContext context) {
        int step = Mth.floor(Mth.positiveModulo(context.getPlayer() == null
                ? context.getRotation() : context.getPlayer().getYRot(), 360.0F) / 22.5F + 0.5F) & 15;
        Direction facing = switch (step / 4) {
            case 1 -> Direction.EAST;
            case 2 -> Direction.SOUTH;
            case 3 -> Direction.WEST;
            default -> Direction.NORTH;
        };
        return defaultBlockState().setValue(FACING, facing).setValue(TILT, step % 4);
    }

    @Override public net.minecraft.world.InteractionResult use(BlockState state, net.minecraft.world.level.Level level,
            BlockPos pos, net.minecraft.world.entity.player.Player player, net.minecraft.world.InteractionHand hand,
            net.minecraft.world.phys.BlockHitResult hit) {
        if (!player.isShiftKeyDown()) return net.minecraft.world.InteractionResult.PASS;
        if (!level.isClientSide) level.setBlock(pos, state.cycle(SCREEN), 3);
        return net.minecraft.world.InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override public BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
    }

    @Override public BlockState mirror(BlockState state, Mirror mirror) {
        return rotate(state, mirror.getRotation(state.getValue(FACING)));
    }

    @Override public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos,
                                         CollisionContext context) {
        return SIGN_COLLISION;
    }
}
