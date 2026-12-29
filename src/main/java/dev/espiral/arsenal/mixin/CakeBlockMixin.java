package dev.espiral.arsenal.mixin;

import dev.espiral.arsenal.system.EffortManager;
import dev.espiral.arsenal.system.SkillManager;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.CakeBlock;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(CakeBlock.class)
public abstract class CakeBlockMixin {
    @Inject(method = "eat", at = @At("RETURN"))
    private static void espiral$restoreEffortFromCake(LevelAccessor level, BlockPos pos,
                                                       BlockState state, Player player,
                                                       CallbackInfoReturnable<InteractionResult> callback) {
        if (player instanceof ServerPlayer serverPlayer && callback.getReturnValue().consumesAction()) {
            EffortManager.restore(serverPlayer, 2
                    + dev.espiral.arsenal.system.FoodEffectManager.nexRecoveryBonus(serverPlayer));
            SkillManager.onFoodEaten(serverPlayer);
        }
    }
}
