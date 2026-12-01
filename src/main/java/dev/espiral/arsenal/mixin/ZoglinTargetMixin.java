package dev.espiral.arsenal.mixin;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.monster.Zoglin;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Zoglin.class)
public abstract class ZoglinTargetMixin {
    @Inject(method = "isTargetable", at = @At("HEAD"), cancellable = true)
    private void espiral$ignoreOtherZoglins(LivingEntity target, CallbackInfoReturnable<Boolean> callback) {
        if (target instanceof Zoglin) callback.setReturnValue(false);
    }

    @Inject(method = "setAttackTarget", at = @At("HEAD"), cancellable = true)
    private void espiral$doNotRetaliateAgainstZoglins(LivingEntity target, CallbackInfo callback) {
        if (target instanceof Zoglin) callback.cancel();
    }

    @Inject(method = "customServerAiStep", at = @At("HEAD"))
    private void espiral$forgetOldZoglinTargets(CallbackInfo callback) {
        Zoglin self = (Zoglin) (Object) this;
        self.getBrain().getMemory(MemoryModuleType.ATTACK_TARGET).ifPresent(target -> {
            if (target instanceof Zoglin) self.getBrain().eraseMemory(MemoryModuleType.ATTACK_TARGET);
        });
    }
}
