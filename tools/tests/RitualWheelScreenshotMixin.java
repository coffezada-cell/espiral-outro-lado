package dev.espiral.arsenal.client.probe.mixin;

import dev.espiral.arsenal.client.RitualWheelClientProbe;

import net.minecraft.client.renderer.GameRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Captures after ALL HUD callbacks, regardless of the order in which test/mod entrypoints load. */
@Mixin(GameRenderer.class)
public abstract class RitualWheelScreenshotMixin {
    @Inject(method = "render", at = @At("TAIL"))
    private void captureCompleteFrame(float partialTick, long time, boolean tick, CallbackInfo callback) {
        RitualWheelClientProbe.captureFrame();
    }
}
