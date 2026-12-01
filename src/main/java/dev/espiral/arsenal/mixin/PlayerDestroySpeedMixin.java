package dev.espiral.arsenal.mixin;

import dev.espiral.arsenal.system.ModificationType;
import dev.espiral.arsenal.system.WeaponData;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Player.class)
public abstract class PlayerDestroySpeedMixin {
    @Inject(method = "getDestroySpeed", at = @At("RETURN"), cancellable = true)
    private void espiral$lapidary(BlockState state, CallbackInfoReturnable<Float> callback) {
        Player player = (Player) (Object) this;
        if (WeaponData.has(player.getMainHandItem(), ModificationType.LAPIDARY)) {
            callback.setReturnValue(callback.getReturnValue() * 1.25F);
        }
    }
}
