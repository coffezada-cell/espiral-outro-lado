package dev.espiral.arsenal.mixin;

import dev.espiral.arsenal.EspiralArsenal;
import dev.espiral.arsenal.entity.OrderNpcEntity;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.vehicle.Boat;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Entity.class)
public abstract class ParanormalBoatMixin {
    @Inject(method = "startRiding(Lnet/minecraft/world/entity/Entity;Z)Z",
            at = @At("HEAD"), cancellable = true)
    private void espiral$keepParanormalCreaturesOutOfBoats(Entity vehicle, boolean force,
                                                            CallbackInfoReturnable<Boolean> callback) {
        Entity self = (Entity) (Object) this;
        if (vehicle instanceof Boat && self instanceof LivingEntity
                && !(self instanceof OrderNpcEntity)
                && EspiralArsenal.MOD_ID.equals(BuiltInRegistries.ENTITY_TYPE.getKey(self.getType()).getNamespace()))
            callback.setReturnValue(false);
    }
}
