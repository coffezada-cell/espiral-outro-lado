package dev.espiral.arsenal.block;

import dev.espiral.arsenal.item.MissionDocumentItem;
import dev.espiral.arsenal.system.MissionProgress;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

import java.util.List;

/** A mission clue consumed in the world by either reading or mining it. */
public final class MissionDocumentBlock extends Block {
    public static final IntegerProperty INDEX = IntegerProperty.create("index", 0, 4);
    public static final BooleanProperty PLAYER_PLACED = BooleanProperty.create("player_placed");
    private static final VoxelShape SHAPE = Block.box(4, 0, 3, 12, 2, 13);

    public MissionDocumentBlock(Properties properties) {
        super(properties.pushReaction(PushReaction.BLOCK));
        registerDefaultState(stateDefinition.any().setValue(INDEX, 0).setValue(PLAYER_PLACED, false));
    }

    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(INDEX, PLAYER_PLACED);
    }

    @Override public BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState().setValue(INDEX, MissionDocumentItem.index(context.getItemInHand()))
                .setValue(PLAYER_PLACED, true);
    }

    @Override public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos,
                                         CollisionContext context) {
        return SHAPE;
    }

    @Override public List<ItemStack> getDrops(BlockState state, LootParams.Builder params) {
        return List.of();
    }

    @Override public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player,
                                            InteractionHand hand, BlockHitResult hit) {
        if (level.isClientSide) return InteractionResult.SUCCESS;
        if (!(player instanceof ServerPlayer serverPlayer)) return InteractionResult.PASS;
        if (level.getBlockState(pos) == state && level.removeBlock(pos, false))
            MissionProgress.recordDocumentFromWorld(serverPlayer, pos, state);
        return InteractionResult.CONSUME;
    }
}
