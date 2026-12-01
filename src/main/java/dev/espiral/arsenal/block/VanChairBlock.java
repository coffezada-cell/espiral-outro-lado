package dev.espiral.arsenal.block;

import dev.espiral.arsenal.entity.VanChairSeatEntity;
import dev.espiral.arsenal.registry.ModEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.minecraft.world.Containers;

public final class VanChairBlock extends BaseEntityBlock {
    private static final VoxelShape SEAT_SHAPE = box(0, 0, 0, 16, 8, 16);

    public VanChairBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(HorizontalDirectionalBlock.FACING, Direction.NORTH));
    }

    @Override protected void createBlockStateDefinition(StateDefinition.Builder<net.minecraft.world.level.block.Block, BlockState> builder) {
        builder.add(HorizontalDirectionalBlock.FACING);
    }

    @Override public BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState().setValue(HorizontalDirectionalBlock.FACING,
                context.getHorizontalDirection().getOpposite());
    }

    @Override public BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(HorizontalDirectionalBlock.FACING,
                rotation.rotate(state.getValue(HorizontalDirectionalBlock.FACING)));
    }

    @Override public BlockState mirror(BlockState state, Mirror mirror) {
        return rotate(state, mirror.getRotation(state.getValue(HorizontalDirectionalBlock.FACING)));
    }

    @Override public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos,
                                         CollisionContext context) {
        return SEAT_SHAPE;
    }

    @Override public RenderShape getRenderShape(BlockState state) { return RenderShape.MODEL; }

    @Override public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new VanChairBlockEntity(pos, state);
    }

    @Override public InteractionResult use(BlockState state, Level level, BlockPos pos,
                                           Player player, InteractionHand hand, BlockHitResult hit) {
        if (level.isClientSide) return InteractionResult.SUCCESS;
        if (player.isShiftKeyDown()) {
            if (level.getBlockEntity(pos) instanceof VanChairBlockEntity chair) player.openMenu(chair);
            return InteractionResult.CONSUME;
        }
        VanChairSeatEntity seat = level.getEntitiesOfClass(VanChairSeatEntity.class,
                new net.minecraft.world.phys.AABB(pos).inflate(0.5D)).stream()
                .filter(existing -> existing.blockPosition().equals(pos)).findFirst().orElse(null);
        if (seat == null) {
            seat = ModEntities.VAN_CHAIR_SEAT.create(level);
            if (seat == null) return InteractionResult.FAIL;
            Direction front = state.getValue(HorizontalDirectionalBlock.FACING);
            seat.setPos(pos.getX() + 0.5D + front.getStepX() * 0.23D,
                    pos.getY() + 0.4D,
                    pos.getZ() + 0.5D + front.getStepZ() * 0.23D);
            level.addFreshEntity(seat);
        }
        if (!seat.isVehicle()) player.startRiding(seat);
        return InteractionResult.CONSUME;
    }

    @Override public void onRemove(BlockState state, Level level, BlockPos pos,
                                   BlockState replacement, boolean moving) {
        if (!state.is(replacement.getBlock())) {
            if (level.getBlockEntity(pos) instanceof VanChairBlockEntity chair) {
                Containers.dropContents(level, pos, chair);
                level.updateNeighbourForOutputSignal(pos, this);
            }
        }
        super.onRemove(state, level, pos, replacement, moving);
    }

    @Override public boolean hasAnalogOutputSignal(BlockState state) { return true; }

    @Override public int getAnalogOutputSignal(BlockState state, Level level, BlockPos pos) {
        return level.getBlockEntity(pos) instanceof VanChairBlockEntity chair
                ? net.minecraft.world.inventory.AbstractContainerMenu.getRedstoneSignalFromContainer(chair) : 0;
    }
}
