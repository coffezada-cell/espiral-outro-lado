package dev.espiral.arsenal.mixin;

import dev.espiral.arsenal.system.*;
import net.minecraft.world.entity.*;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(LivingEntity.class)
public abstract class EquipmentWalkMixin {
    @Inject(method="maxUpStep",at=@At("RETURN"),cancellable=true)
    private void espiral$step(CallbackInfoReturnable<Float> result) {
        LivingEntity mob=(LivingEntity)(Object)this;
        if (mob.isSprinting() && WeaponData.has(mob.getItemBySlot(EquipmentSlot.FEET),ModificationType.LONG_STEP))
            result.setReturnValue(Math.max(1.0F,result.getReturnValue()));
    }
    @Inject(method="canFreeze",at=@At("HEAD"),cancellable=true)
    private void espiral$warmBoots(CallbackInfoReturnable<Boolean> result) {
        if (WeaponData.has(((LivingEntity)(Object)this).getItemBySlot(EquipmentSlot.FEET),ModificationType.FIRM_STEP))
            result.setReturnValue(false);
    }
}
