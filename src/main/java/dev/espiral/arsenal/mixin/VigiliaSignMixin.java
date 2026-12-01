package dev.espiral.arsenal.mixin;

import dev.espiral.arsenal.registry.VigiliaWood;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(BlockEntityType.class)
abstract class VigiliaSignMixin {
    @Inject(method = "isValid", at = @At("RETURN"), cancellable = true)
    private void espiral$allowVigiliaSigns(BlockState state, CallbackInfoReturnable<Boolean> cir) {
        if (cir.getReturnValueZ()) return;
        if ((Object)this == BlockEntityType.SIGN && (state.is(VigiliaWood.SIGN) || state.is(VigiliaWood.WALL_SIGN))
                || (Object)this == BlockEntityType.HANGING_SIGN && (state.is(VigiliaWood.HANGING_SIGN) || state.is(VigiliaWood.WALL_HANGING_SIGN)))
            cir.setReturnValue(true);
    }
}
