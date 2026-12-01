package dev.espiral.arsenal.block;

import dev.espiral.arsenal.registry.ModBlockEntities;
import dev.espiral.arsenal.system.ElementType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.*;
import net.minecraft.world.level.block.state.*;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.phys.shapes.*;
import org.jetbrains.annotations.Nullable;

public final class RitualCatalystBlock extends BaseEntityBlock {
    public static final DirectionProperty FACING = HorizontalDirectionalBlock.FACING;
    private static final VoxelShape FLOOR_SHAPE = box(-8, 0, -8, 24, 0.5, 24);
    private final ElementType element;
    private final boolean wall;

    public RitualCatalystBlock(ElementType element, boolean wall, Properties properties) {
        super(properties);
        this.element = element;
        this.wall = wall;
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH));
    }

    public ElementType element() { return element; }

    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING);
    }

    @Override public BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
    }

    @Override public BlockState mirror(BlockState state, Mirror mirror) {
        return rotate(state, mirror.getRotation(state.getValue(FACING)));
    }

    @Override public RenderShape getRenderShape(BlockState state) { return RenderShape.MODEL; }

    @Override public boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
        Direction support = wall ? state.getValue(FACING).getOpposite() : Direction.DOWN;
        BlockPos base = pos.relative(support);
        return level.getBlockState(base).isFaceSturdy(level, base, support.getOpposite());
    }

    @Override public BlockState updateShape(BlockState state, Direction direction, BlockState neighbor,
                                           net.minecraft.world.level.LevelAccessor level, BlockPos pos, BlockPos neighborPos) {
        return canSurvive(state, level, pos) ? state : Blocks.AIR.defaultBlockState();
    }

    @Override public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        if (!wall) return FLOOR_SHAPE;
        return switch (state.getValue(FACING)) {
            case NORTH -> box(-8, -8, 15.5, 24, 24, 16);
            case SOUTH -> box(-8, -8, 0, 24, 24, 0.5);
            case EAST -> box(0, -8, -8, 0.5, 24, 24);
            case WEST -> box(15.5, -8, -8, 16, 24, 24);
            default -> FLOOR_SHAPE;
        };
    }

    @Override public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new RitualCatalystBlockEntity(pos, state);
    }

    @Nullable @Override public <T extends BlockEntity> BlockEntityTicker<T> getTicker(
            Level level, BlockState state, BlockEntityType<T> type) {
        return level.isClientSide ? null : createTickerHelper(type, ModBlockEntities.RITUAL_CATALYST,
                RitualCatalystBlockEntity::tick);
    }
}
