package dev.espiral.arsenal.mixin.client;

import dev.espiral.arsenal.client.ClientMembraneState;
import dev.espiral.arsenal.registry.ModEffects;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.FogRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Mixin(FogRenderer.class)
public abstract class FogRendererMixin {
    @ModifyVariable(method = "setupFog", at = @At("HEAD"), argsOnly = true, ordinal = 0)
    private static float espiral$cinerariaFogDistance(float viewDistance) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.player == null) return viewDistance;
        float distance = ClientMembraneState.fogDistance(viewDistance);
        if (minecraft.player.hasEffect(ModEffects.CINERARIA)) distance = Math.min(distance, 14.0F);
        return distance;
    }
}
