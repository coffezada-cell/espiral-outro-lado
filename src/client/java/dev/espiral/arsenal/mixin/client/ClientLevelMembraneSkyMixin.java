package dev.espiral.arsenal.mixin.client;

import dev.espiral.arsenal.client.ClientMembraneState;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(ClientLevel.class)
public abstract class ClientLevelMembraneSkyMixin {
    @Inject(method = "getSkyDarken", at = @At("RETURN"), cancellable = true)
    private void espiral$darkenMembraneSky(float partialTick, CallbackInfoReturnable<Float> callback) {
        float blend = ClientMembraneState.skyBlend();
        if (blend <= 0.0F) return;
        float normal = callback.getReturnValue();
        callback.setReturnValue(Mth.lerp(blend, normal, Math.min(normal, 0.12F)));
    }

    @Inject(method = "getSkyColor", at = @At("RETURN"), cancellable = true)
    private void espiral$tintMembraneSky(Vec3 cameraPosition, float partialTick,
                                        CallbackInfoReturnable<Vec3> callback) {
        float blend = ClientMembraneState.skyBlend();
        if (blend <= 0.0F) return;
        Vec3 normal = callback.getReturnValue();
        Vec3 darkSky = normal.scale(0.10D).add(0.008D, 0.012D, 0.025D);
        callback.setReturnValue(normal.scale(1.0D - blend).add(darkSky.scale(blend)));
    }
}
