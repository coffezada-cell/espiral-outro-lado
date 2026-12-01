package dev.espiral.arsenal.client.probe.mixin;

import dev.espiral.arsenal.client.ProjectileVideoClientProbe;
import net.minecraft.client.renderer.GameRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(GameRenderer.class)
public abstract class ProjectileVideoMixin {
    @Inject(method="render",at=@At("TAIL"))
    private void record(float partialTick,long time,boolean tick,CallbackInfo ci) {
        ProjectileVideoClientProbe.captureFrame();
    }
}
