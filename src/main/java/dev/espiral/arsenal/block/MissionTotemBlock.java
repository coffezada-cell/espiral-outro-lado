package dev.espiral.arsenal.block;

import dev.espiral.arsenal.system.MissionProgress;
import dev.espiral.arsenal.system.MissionStructureRestoration;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/** A matching mission key activates this totem only inside its verified structure. */
public final class MissionTotemBlock extends HorizontalDirectionalBlock {
    public static final BooleanProperty ACTIVE = BooleanProperty.create("active");
    private static final VoxelShape SHAPE = Block.box(3, 0, 3, 13, 16, 13);
    private static final int RESET_TICKS = 10 * 60 * 20;
    private final String mission;

    public MissionTotemBlock(String mission, Properties properties) {
        super(properties);
        this.mission = mission;
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(ACTIVE, false));
    }

    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, ACTIVE);
    }

    @Override public BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite());
    }

    @Override public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos,
                                         CollisionContext context) { return SHAPE; }

    @Override public void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        if (state.getValue(ACTIVE)) level.setBlock(pos, state.setValue(ACTIVE, false), 3);
    }

    @Override public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player,
                                            InteractionHand hand, BlockHitResult hit) {
        if (state.getValue(ACTIVE)) {
            if (!(level instanceof ServerLevel server)
                    || server.getBlockTicks().hasScheduledTick(pos, this)) {
                return InteractionResult.sidedSuccess(level.isClientSide);
            }
            // Totems activated by older versions have no timer; unlock them on first interaction.
            state = state.setValue(ACTIVE, false);
            server.setBlock(pos, state, 3);
        }
        Item key = MissionProgress.keyFor(mission);
        ItemStack held = player.getItemInHand(hand);
        if (!held.is(key)) {
            if (hand == InteractionHand.MAIN_HAND && player.getOffhandItem().is(key)) return InteractionResult.PASS;
            if (!level.isClientSide) player.displayClientMessage(Component.translatable(
                    "message.espiral_arsenal.mission_key_required", key.getDescription()), false);
            return InteractionResult.sidedSuccess(level.isClientSide);
        }
        if (level instanceof ServerLevel server && player instanceof ServerPlayer serverPlayer) {
            if (dev.espiral.arsenal.system.StructureMobScaling.duringMission(
                    dev.espiral.arsenal.system.NexSystem.nex(serverPlayer),
                    () -> MissionStructureRestoration.restore(server, pos, mission))) {
                server.setBlock(pos, state.setValue(ACTIVE, true), 3);
                server.scheduleTick(pos, this, RESET_TICKS);
                MissionProgress.markActivated(serverPlayer, mission);
                if (!player.getAbilities().instabuild) held.shrink(1);
                player.displayClientMessage(Component.translatable(
                        "message.espiral_arsenal.mission_structure_restored",
                        Component.translatable("mission.espiral_arsenal." + mission)), false);
            } else player.displayClientMessage(Component.translatable(
                    "message.espiral_arsenal.mission_structure_pending",
                    Component.translatable("mission.espiral_arsenal." + mission)), false);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }
}
