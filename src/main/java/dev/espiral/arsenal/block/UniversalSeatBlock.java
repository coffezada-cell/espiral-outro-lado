package dev.espiral.arsenal.block;

import dev.espiral.arsenal.entity.VanChairSeatEntity;
import dev.espiral.arsenal.registry.ModEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

public final class UniversalSeatBlock extends Block {
    private static final VoxelShape SHAPE = box(0, 0, 0, 16, 8, 16);

    public UniversalSeatBlock(Properties properties) { super(properties); }

    @Override public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
        return SHAPE;
    }

    @Override public InteractionResult use(BlockState state, Level world, BlockPos pos,
            Player player, InteractionHand hand, BlockHitResult hit) {
        if (player.isShiftKeyDown() || player.isPassenger()) return InteractionResult.PASS;
        if (world.isClientSide) return InteractionResult.SUCCESS;
        if (!world.getEntitiesOfClass(VanChairSeatEntity.class, new AABB(pos),
                e -> e.blockPosition().equals(pos) && e.isVehicle()).isEmpty()) return InteractionResult.FAIL;
        var seat = ModEntities.VAN_CHAIR_SEAT.create(world);
        if (seat == null) return InteractionResult.FAIL;
        seat.setPos(pos.getX() + .5, pos.getY() + .4, pos.getZ() + .5);
        if (!world.addFreshEntity(seat) || !player.startRiding(seat)) {
            seat.discard();
            return InteractionResult.FAIL;
        }
        return InteractionResult.CONSUME;
    }
}
