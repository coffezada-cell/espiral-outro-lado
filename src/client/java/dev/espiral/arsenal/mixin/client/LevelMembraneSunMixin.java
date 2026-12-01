package dev.espiral.arsenal.mixin.client;

import dev.espiral.arsenal.client.ClientMembraneState;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Level.class)
public abstract class LevelMembraneSunMixin {
    @Inject(method = "getSunAngle", at = @At("RETURN"), cancellable = true)
    private void espiral$membraneDusk(float partialTick, CallbackInfoReturnable<Float> callback) {
        if (!((Object) this instanceof ClientLevel)) return;
        float blend = ClientMembraneState.skyBlend();
        if (blend > 0.0F) {
            callback.setReturnValue(Mth.lerp(blend, callback.getReturnValue(), Mth.PI));
        }
    }
}
