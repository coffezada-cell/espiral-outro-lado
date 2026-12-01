package dev.espiral.arsenal.mixin;

import dev.espiral.arsenal.entity.ElementalRelations;
import dev.espiral.arsenal.entity.OrderNpcEntity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.sensing.VillagerHostilesSensor;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(VillagerHostilesSensor.class)
public abstract class VillagerHostilesSensorMixin {
    @Inject(method = "isMatchingEntity", at = @At("HEAD"), cancellable = true)
    private void espiral$recognizeParanormalCreature(LivingEntity villager, LivingEntity candidate,
                                                     CallbackInfoReturnable<Boolean> callback) {
        if (candidate instanceof Mob && !(candidate instanceof OrderNpcEntity)
                && ElementalRelations.isModCreature(candidate)
                && villager.distanceToSqr(candidate) <= 12.0D * 12.0D) {
            callback.setReturnValue(true);
        }
    }
}
