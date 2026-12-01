package dev.espiral.arsenal.block;

import dev.espiral.arsenal.entity.DesovadaSpiderEntity;
import dev.espiral.arsenal.entity.SludgeSkeletonEntity;
import dev.espiral.arsenal.system.ParanormalPower;
import dev.espiral.arsenal.system.ParanormalPowers;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.minecraft.world.level.BlockGetter;

public final class LodoBlock extends Block {
    private static final VoxelShape SHAPE = Block.box(0.0D, 0.0D, 0.0D, 16.0D, 2.0D, 16.0D);
    private static final int LIFETIME_TICKS = 10 * 20;
    private final boolean temporary;

    public LodoBlock(Properties properties, boolean temporary) {
        super(properties);
        this.temporary = temporary;
    }

    @Override public void onPlace(BlockState state, Level level, BlockPos pos,
                                  BlockState previousState, boolean movedByPiston) {
        super.onPlace(state, level, pos, previousState, movedByPiston);
        if (temporary && !level.isClientSide && !previousState.is(this)) {
            level.scheduleTick(pos, this, LIFETIME_TICKS);
        }
    }

    @Override public void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        if (temporary) level.removeBlock(pos, false);
    }

    @Override public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos,
                                         CollisionContext context) {
        return SHAPE;
    }

    @Override public VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos,
                                                  CollisionContext context) {
        return SHAPE;
    }

    @Override public void entityInside(BlockState state, Level level, BlockPos pos, Entity entity) {
        if (entity instanceof SludgeSkeletonEntity || entity instanceof DesovadaSpiderEntity) return;
        if (entity instanceof ServerPlayer player
                && ParanormalPowers.has(player, ParanormalPower.DEATH_WRAPPED)) {
            if (ParanormalPowers.affinity(player, ParanormalPower.DEATH_WRAPPED))
                player.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 40, 1));
            return;
        }
        entity.makeStuckInBlock(state, new Vec3(0.4D, 1.0D, 0.4D));
        if (!level.isClientSide && entity instanceof LivingEntity living) {
            living.addEffect(new MobEffectInstance(MobEffects.DARKNESS, 40, 0, true, true));
            living.addEffect(new MobEffectInstance(MobEffects.HUNGER, 40, 0, true, true));
            living.addEffect(new MobEffectInstance(MobEffects.DIG_SLOWDOWN, 40, 1, true, true));
        }
    }
}
