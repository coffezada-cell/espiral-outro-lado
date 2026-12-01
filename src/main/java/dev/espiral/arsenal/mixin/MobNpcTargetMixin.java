package dev.espiral.arsenal.mixin;

import dev.espiral.arsenal.entity.OrderNpcEntity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Mob.class)
public abstract class MobNpcTargetMixin {
    // Scripted AI can assign a target directly, bypassing the normal enemy check.
    @Inject(method = "setTarget", at = @At("HEAD"), cancellable = true)
    private void espiral$protectNpc(LivingEntity target, CallbackInfo callback) {
        if (target instanceof OrderNpcEntity) {
            callback.cancel();
        }
    }
}
