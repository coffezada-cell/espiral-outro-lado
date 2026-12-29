package dev.espiral.arsenal.block;

import dev.espiral.arsenal.system.MembraneBlockSources;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

import java.util.EnumMap;
import java.util.Map;

public final class MembraneThinningBlock extends HorizontalDirectionalBlock {
    private final Map<Direction, VoxelShape> shapes = new EnumMap<>(Direction.class);

    public MembraneThinningBlock(Properties properties, VoxelShape shape) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH));
        AABB bounds = shape.bounds();
        shapes.put(Direction.NORTH, shape);
        shapes.put(Direction.EAST, box((1-bounds.maxZ)*16, bounds.minY*16, bounds.minX*16,
                (1-bounds.minZ)*16, bounds.maxY*16, bounds.maxX*16));
        shapes.put(Direction.SOUTH, box((1-bounds.maxX)*16, bounds.minY*16, (1-bounds.maxZ)*16,
                (1-bounds.minX)*16, bounds.maxY*16, (1-bounds.minZ)*16));
        shapes.put(Direction.WEST, box(bounds.minZ*16, bounds.minY*16, (1-bounds.maxX)*16,
                bounds.maxZ*16, bounds.maxY*16, (1-bounds.minX)*16));
    }

    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING);
    }

    @Override public BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite());
    }

    @Override public void setPlacedBy(Level level, BlockPos pos, BlockState state,
            net.minecraft.world.entity.LivingEntity placer, net.minecraft.world.item.ItemStack stack) {
        if (level.isClientSide) return;
        var blocks = variants();
        Block selected = blocks.get(level.random.nextInt(blocks.size()));
        level.setBlock(pos, selected.defaultBlockState().setValue(FACING, state.getValue(FACING)), 3);
    }

    @Override public net.minecraft.world.item.ItemStack getCloneItemStack(BlockGetter level, BlockPos pos, BlockState state) {
        return new net.minecraft.world.item.ItemStack(variants().get(0));
    }

    private java.util.List<Block> variants() {
        var id = net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(this).getPath();
        if (id.startsWith("corpo_sangue")) return java.util.List.of(
                dev.espiral.arsenal.registry.ModBlocks.CORPO_SANGUE_1, dev.espiral.arsenal.registry.ModBlocks.CORPO_SANGUE_2);
        if (id.startsWith("corpo_morte")) return java.util.List.of(
                dev.espiral.arsenal.registry.ModBlocks.CORPO_MORTE_1, dev.espiral.arsenal.registry.ModBlocks.CORPO_MORTE_2);
        if (id.startsWith("corpo_conhecimento")) return java.util.List.of(
                dev.espiral.arsenal.registry.ModBlocks.CORPO_CONHECIMENTO_1, dev.espiral.arsenal.registry.ModBlocks.CORPO_CONHECIMENTO_2);
        return java.util.List.of(this);
    }

    @Override public BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
    }

    @Override public BlockState mirror(BlockState state, Mirror mirror) {
        return rotate(state, mirror.getRotation(state.getValue(FACING)));
    }

    @Override public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return shapes.get(state.getValue(FACING));
    }

    @Override public void onPlace(BlockState state, Level level, BlockPos pos, BlockState previous, boolean moving) {
        super.onPlace(state, level, pos, previous, moving);
        if (level instanceof ServerLevel server) MembraneBlockSources.add(server, pos);
    }

    @Override public void onRemove(BlockState state, Level level, BlockPos pos, BlockState replacement, boolean moving) {
        if (!state.is(replacement.getBlock()) && level instanceof ServerLevel server) MembraneBlockSources.remove(server, pos);
        super.onRemove(state, level, pos, replacement, moving);
    }
}
