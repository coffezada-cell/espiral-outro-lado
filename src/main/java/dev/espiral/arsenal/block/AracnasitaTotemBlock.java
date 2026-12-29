package dev.espiral.arsenal.block;

import dev.espiral.arsenal.registry.ModEntities;
import dev.espiral.arsenal.registry.ModItems;
import dev.espiral.arsenal.system.MissionProgress;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;

/** A key starts one boss encounter; the totem resets after ten minutes. */
public final class AracnasitaTotemBlock extends HorizontalDirectionalBlock {
    public static final BooleanProperty ACTIVE = BooleanProperty.create("active");
    public AracnasitaTotemBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(ACTIVE, false));
    }
    @Override public net.minecraft.world.phys.shapes.VoxelShape getShape(BlockState state,
            net.minecraft.world.level.BlockGetter level, BlockPos pos,
            net.minecraft.world.phys.shapes.CollisionContext context) {
        return Block.box(0, 0, 0, 16, 8, 16);
    }
    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, ACTIVE);
    }
    @Override public BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite());
    }
    @Override public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player,
                                           InteractionHand hand, BlockHitResult hit) {
        if (!player.getItemInHand(hand).is(ModItems.CHAVE_ARACNASITA)) return InteractionResult.PASS;
        if (!(level instanceof ServerLevel server)) return InteractionResult.SUCCESS;
        if (state.getValue(ACTIVE)) return InteractionResult.CONSUME;
        if (!server.getEntitiesOfClass(dev.espiral.arsenal.entity.AracnasitaEntity.class,
                new AABB(pos).inflate(48), entity -> entity.isAlive()).isEmpty())
            return InteractionResult.CONSUME;
        var boss = ModEntities.ARACNASITA.create(server);
        if (boss == null) return InteractionResult.CONSUME;
        boss.moveTo(pos.getX() + .5, pos.getY() + 1, pos.getZ() + .5,
                server.random.nextFloat() * 360, 0);
        if (!server.noCollision(boss)) return InteractionResult.CONSUME;
        if (player instanceof ServerPlayer serverPlayer)
            dev.espiral.arsenal.system.StructureMobScaling.applyMission(boss,
                    dev.espiral.arsenal.system.NexSystem.nex(serverPlayer));
        if (!server.addFreshEntity(boss)) return InteractionResult.CONSUME;
        if (player instanceof ServerPlayer serverPlayer)
            MissionProgress.markActivated(serverPlayer, "aracnasita");
        server.setBlock(pos, state.setValue(ACTIVE, true), 3);
        server.scheduleTick(pos, this, 20 * 60 * 10);
        if (!player.getAbilities().instabuild) player.getItemInHand(hand).shrink(1);
        return InteractionResult.CONSUME;
    }
    @Override public void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        if (state.getValue(ACTIVE)) level.setBlock(pos, state.setValue(ACTIVE, false), 3);
    }
}
