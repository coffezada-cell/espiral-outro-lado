package dev.espiral.arsenal.mixin;

import dev.espiral.arsenal.system.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.level.block.PowderSnowBlock;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(PowderSnowBlock.class)
public abstract class EquipmentSnowMixin {
    @Inject(method="canEntityWalkOnPowderSnow",at=@At("HEAD"),cancellable=true)
    private static void espiral$firmStep(Entity entity,CallbackInfoReturnable<Boolean> result) {
        if (entity instanceof LivingEntity mob && WeaponData.has(mob.getItemBySlot(EquipmentSlot.FEET),ModificationType.FIRM_STEP))
            result.setReturnValue(true);
    }
}
