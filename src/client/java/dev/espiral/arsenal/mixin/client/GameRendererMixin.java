package dev.espiral.arsenal.mixin.client;

import dev.espiral.arsenal.client.EspiralArsenalClient;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GameRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(GameRenderer.class)
public abstract class GameRendererMixin {
    @Inject(method = "getFov", at = @At("RETURN"), cancellable = true)
    private void espiral$sniperScopeZoom(Camera camera, float partialTick, boolean useFovSetting,
                                         CallbackInfoReturnable<Double> callback) {
        Minecraft minecraft = Minecraft.getInstance();
        float aim = EspiralArsenalClient.sniperAimProgress(minecraft, partialTick);
        if (useFovSetting && aim > 0) {
            callback.setReturnValue(Math.max(1.0D, callback.getReturnValue() * (1.0D - 0.92D * aim)));
        }
    }
}
