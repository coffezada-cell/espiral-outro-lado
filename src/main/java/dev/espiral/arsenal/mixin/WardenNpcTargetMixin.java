package dev.espiral.arsenal.mixin;

import dev.espiral.arsenal.entity.OrderNpcEntity;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.monster.warden.Warden;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Warden.class)
public abstract class WardenNpcTargetMixin {
    @Inject(method = "canTargetEntity", at = @At("HEAD"), cancellable = true)
    private void espiral$ignoreOrderNpc(Entity entity, CallbackInfoReturnable<Boolean> callback) {
        if (entity instanceof OrderNpcEntity) callback.setReturnValue(false);
    }
}
