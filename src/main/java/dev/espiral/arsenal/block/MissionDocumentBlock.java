package dev.espiral.arsenal.block;

import dev.espiral.arsenal.item.MissionDocumentItem;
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
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

import java.util.List;

/** A collectible document whose index survives placement and pickup. */
public final class MissionDocumentBlock extends Block {
    public static final IntegerProperty INDEX = IntegerProperty.create("index", 0, 4);
    private static final VoxelShape SHAPE = Block.box(4, 0, 3, 12, 2, 13);

    public MissionDocumentBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(INDEX, 0));
    }

    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(INDEX);
    }

    @Override public BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState().setValue(INDEX, MissionDocumentItem.index(context.getItemInHand()));
    }

    @Override public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos,
                                         CollisionContext context) {
        return SHAPE;
    }

    @Override public List<ItemStack> getDrops(BlockState state, LootParams.Builder params) {
        return List.of(MissionDocumentItem.numbered(asItem(), state.getValue(INDEX)));
    }

    @Override public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player,
                                            InteractionHand hand, BlockHitResult hit) {
        if (level.isClientSide) return InteractionResult.SUCCESS;
        if (!(player instanceof ServerPlayer serverPlayer)) return InteractionResult.PASS;
        ItemStack document = MissionDocumentItem.numbered(asItem(), state.getValue(INDEX));
        dev.espiral.arsenal.system.MissionProgress.recordDocumentFromWorld(serverPlayer, document);
        if (!serverPlayer.getInventory().add(document)) serverPlayer.drop(document, false);
        level.removeBlock(pos, false);
        return InteractionResult.CONSUME;
    }
}
