package dev.espiral.arsenal.block;

import dev.espiral.arsenal.registry.ModItems;
import dev.espiral.arsenal.registry.ModBlockEntities;
import dev.espiral.arsenal.system.ElementType;
import dev.espiral.arsenal.system.RewardChestEffects;
import dev.espiral.arsenal.system.RewardChestLoot;
import dev.espiral.arsenal.system.SamuelQuests;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.Containers;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

public final class RewardChestBlock extends HorizontalDirectionalBlock implements EntityBlock {
    public static final BooleanProperty OPEN = BlockStateProperties.OPEN;
    private static final VoxelShape CLOSED_SHAPE = Block.box(1, 0, 1, 15, 14, 15);
    private static final VoxelShape OPEN_SHAPE = Block.box(1, 0, 1, 15, 16, 15);
    private final ElementType element;

    public RewardChestBlock(ElementType element, Properties properties) {
        super(properties);
        this.element = element;
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(OPEN, false));
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        Direction playerDirection = context.getHorizontalDirection();
        Direction chestDirection = playerDirection.getAxis() == Direction.Axis.X
                ? playerDirection : playerDirection.getOpposite();
        return defaultBlockState().setValue(FACING, chestDirection);
    }

    @Override
    public BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
    }

    @Override
    public BlockState mirror(BlockState state, Mirror mirror) {
        return state.rotate(mirror.getRotation(state.getValue(FACING)));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, OPEN);
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new RewardChestBlockEntity(pos, state);
    }

    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state,
                                                                  BlockEntityType<T> type) {
        if (level.isClientSide || type != ModBlockEntities.REWARD_CHEST) return null;
        return (tickLevel, pos, tickState, blockEntity) -> {
            if (blockEntity instanceof RewardChestBlockEntity chest && tickState.getValue(OPEN)
                    && tickLevel instanceof ServerLevel serverLevel) {
                tickOpen(serverLevel, pos, tickState, chest);
            }
        };
    }

    @Override
    @SuppressWarnings("deprecation")
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return state.getValue(OPEN) ? OPEN_SHAPE : CLOSED_SHAPE;
    }

    @Override
    @SuppressWarnings("deprecation")
    public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player,
                                 InteractionHand hand, BlockHitResult hit) {
        ItemStack held = player.getItemInHand(hand);
        if (state.getValue(OPEN)) return InteractionResult.sidedSuccess(level.isClientSide);
        if (!held.is(requiredKey())) {
            if (hand == InteractionHand.MAIN_HAND && player.getOffhandItem().is(requiredKey())) {
                return InteractionResult.PASS;
            }
            if (!level.isClientSide && hand == InteractionHand.MAIN_HAND) {
                player.displayClientMessage(Component.translatable(
                        "message.espiral_arsenal.reward_chest_key_required"), true);
            }
            return InteractionResult.sidedSuccess(level.isClientSide);
        }
        if (!level.isClientSide && level instanceof ServerLevel serverLevel
                && level.getBlockEntity(pos) instanceof RewardChestBlockEntity chest) {
            int nex = player instanceof net.minecraft.server.level.ServerPlayer serverPlayer
                    ? dev.espiral.arsenal.system.NexSystem.nex(serverPlayer) : 0;
            chest.beginOpening(RewardChestLoot.roll(serverLevel.random, element, nex), level.getGameTime());
            if (!player.getAbilities().instabuild) held.shrink(1);
            level.setBlock(pos, state.setValue(OPEN, true), Block.UPDATE_CLIENTS);
            level.playSound(null, pos, SoundEvents.CHEST_OPEN, SoundSource.BLOCKS, 0.8F, 1.0F);
            RewardChestEffects.opening(serverLevel, pos, element);
            if (player instanceof net.minecraft.server.level.ServerPlayer serverPlayer) {
                dev.espiral.arsenal.system.DailyQuests.chest(serverPlayer, element);
                SamuelQuests.recordChestOpened(serverPlayer);
            }
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    private void tickOpen(ServerLevel level, BlockPos pos, BlockState state, RewardChestBlockEntity chest) {
        long elapsed = level.getGameTime() - chest.openedAt();
        if (elapsed < RewardChestBlockEntity.OPEN_DURATION_TICKS && chest.hasRewards()) {
            int displayedIndex = chest.displayedRewardIndex(level.getGameTime());
            if (elapsed > 0 && displayedIndex > chest.displayedRewardIndex(level.getGameTime() - 1)) {
                RewardChestEffects.cycling(level, pos, element, displayedIndex);
            }
            if (elapsed % 4 == 0) RewardChestEffects.ambient(level, pos, element, elapsed);
            return;
        }
        for (ItemStack reward : chest.takeRewards()) {
            ItemEntity item = new ItemEntity(level, pos.getX() + 0.5D, pos.getY() + 1.05D,
                    pos.getZ() + 0.5D, reward);
            item.setDeltaMovement((level.random.nextDouble() - 0.5D) * 0.18D,
                    0.32D + level.random.nextDouble() * 0.12D,
                    (level.random.nextDouble() - 0.5D) * 0.18D);
            item.setNoPickUpDelay();
            level.addFreshEntity(item);
        }
        level.setBlock(pos, state.setValue(OPEN, false), Block.UPDATE_CLIENTS);
        level.playSound(null, pos, SoundEvents.CHEST_CLOSE, SoundSource.BLOCKS, 0.8F, 1.0F);
        RewardChestEffects.closing(level, pos, element);
    }

    @Override
    @SuppressWarnings("deprecation")
    public void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean moving) {
        if (!state.is(newState.getBlock()) && !level.isClientSide
                && level.getBlockEntity(pos) instanceof RewardChestBlockEntity chest) {
            for (ItemStack reward : chest.takeRewards()) {
                Containers.dropItemStack(level, pos.getX() + 0.5D, pos.getY() + 0.5D,
                        pos.getZ() + 0.5D, reward);
            }
        }
        super.onRemove(state, level, pos, newState, moving);
    }

    private Item requiredKey() {
        return switch (element) {
            case BLOOD -> ModItems.CHAVE_SANGUE;
            case DEATH -> ModItems.CHAVE_MORTE;
            case ENERGY -> ModItems.CHAVE_ENERGIA;
            case KNOWLEDGE -> ModItems.CHAVE_CONHECIMENTO;
            case FEAR -> throw new IllegalStateException("Não existe baú elemental de Medo");
        };
    }
}
