package dev.espiral.arsenal.block;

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

public final class MudWebBlock extends Block {
    public MudWebBlock(Properties properties) { super(properties); }

    @Override public void entityInside(BlockState state, Level level, BlockPos pos, Entity entity) {
        if (entity instanceof ServerPlayer player
                && ParanormalPowers.has(player, ParanormalPower.DEATH_WRAPPED)) return;
        entity.makeStuckInBlock(state, new Vec3(.25, .05, .25));
        if (!level.isClientSide && entity instanceof LivingEntity living && level.getGameTime() % 20 == 0)
            living.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, 40), entity);
    }

    @Override public void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        if (level.getBlockState(pos).is(this)) level.removeBlock(pos, false);
    }
}
