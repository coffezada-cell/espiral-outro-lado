package dev.espiral.arsenal.mixin.client;

import dev.espiral.arsenal.client.ClientMembraneState;
import dev.espiral.arsenal.registry.ModEffects;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.FogRenderer;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.level.material.FogType;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(FogRenderer.class)
public abstract class FogRendererMixin {
    @ModifyVariable(method = "setupFog", at = @At("HEAD"), argsOnly = true, ordinal = 0)
    private static float espiral$cinerariaFogDistance(float viewDistance) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.player == null) return viewDistance;
        float distance = viewDistance;
        if (minecraft.player.hasEffect(ModEffects.CINERARIA)) distance = Math.min(distance, 14.0F);
        return distance;
    }

    @Inject(method = "setupFog", at = @At("TAIL"))
    private static void espiral$softenMembraneFog(Camera camera, FogRenderer.FogMode mode,
                                                 float viewDistance, boolean thickFog,
                                                 float partialTick, CallbackInfo callback) {
        Minecraft minecraft = Minecraft.getInstance();
        if (mode != FogRenderer.FogMode.FOG_TERRAIN || minecraft.player == null
                || camera.getFluidInCamera() != FogType.NONE
                || minecraft.player.hasEffect(MobEffects.BLINDNESS)
                || minecraft.player.hasEffect(MobEffects.DARKNESS)) return;
        float membraneDistance = ClientMembraneState.fogDistance(viewDistance);
        if (membraneDistance >= viewDistance - 0.1F) return;
        // A broad fade makes nearby wisps blend into the distance instead of forming a wall.
        float end = Math.min(RenderSystem.getShaderFogEnd(), membraneDistance);
        RenderSystem.setShaderFogStart(Math.min(RenderSystem.getShaderFogStart(), end * 0.30F));
        RenderSystem.setShaderFogEnd(end);
    }
}
