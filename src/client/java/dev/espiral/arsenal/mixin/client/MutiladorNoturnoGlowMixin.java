package dev.espiral.arsenal.mixin.client;

import dev.espiral.arsenal.registry.ModItems;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Entity.class)
public abstract class MutiladorNoturnoGlowMixin {
    @Inject(method = "isCurrentlyGlowing", at = @At("HEAD"), cancellable = true)
    private void espiral$mutiladorGlow(CallbackInfoReturnable<Boolean> callback) {
        var player = Minecraft.getInstance().player;
        Entity entity = (Entity) (Object) this;
        if (player != null && entity != player && entity.level() == player.level()
                && entity.distanceToSqr(player) <= 256.0D
                && player.getItemBySlot(EquipmentSlot.HEAD).is(ModItems.MUTILADOR_NOTURNO)) {
            callback.setReturnValue(true);
        }
    }
}
