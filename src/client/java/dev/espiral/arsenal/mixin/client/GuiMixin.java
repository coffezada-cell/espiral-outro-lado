package dev.espiral.arsenal.mixin.client;

import dev.espiral.arsenal.client.EspiralArsenalClient;
import dev.espiral.arsenal.client.ClientNexHud;
import dev.espiral.arsenal.client.firearm.FirearmAnimations;
import dev.espiral.arsenal.item.FirearmController;
import dev.espiral.arsenal.client.ClientAffinityHearts;
import dev.espiral.arsenal.client.NexClassSelectionScreen;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.GuiGraphics;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Gui.class)
public abstract class GuiMixin {
    @Inject(method = "render", at = @At("HEAD"), cancellable = true)
    private void espiral$classSelectionKeepsHudClear(GuiGraphics graphics, float partialTick,
                                                      CallbackInfo callback) {
        if (Minecraft.getInstance().screen instanceof NexClassSelectionScreen) callback.cancel();
    }

    @Inject(method = "renderHeart", at = @At("HEAD"), cancellable = true)
    private void espiral$affinityHeart(GuiGraphics graphics, @Coerce Object heartType,
                                       int x, int y, int textureY, boolean highlight, boolean half,
                                       CallbackInfo callback) {
        // HeartType is package-private in 1.20.1. Coercion avoids widening Minecraft's API.
        // Preserve vanilla containers, absorption and status-effect hearts.
        if (!(heartType instanceof Enum<?> type) || !type.name().equals("NORMAL")) return;
        var texture = ClientAffinityHearts.texture(half);
        if (texture == null) return;
        graphics.blit(texture, x, y, 0, 0, 9, 9, 9, 9);
        callback.cancel();
    }

    @Inject(method = "renderExperienceBar", at = @At("HEAD"), cancellable = true)
    private void espiral$temporarilyReplaceXpWithNex(GuiGraphics graphics, int x, CallbackInfo callback) {
        if (ClientNexHud.isVisible(Minecraft.getInstance())) callback.cancel();
    }

    @Inject(method = "renderCrosshair", at = @At("HEAD"), cancellable = true)
    private void espiral$hideCrosshairWhileScoping(GuiGraphics graphics, CallbackInfo callback) {
        Minecraft client = Minecraft.getInstance();
        if (client.player != null && (FirearmController.isAiming(client.player)
                || FirearmAnimations.aimProgress(client.player, client.getFrameTime()) > 0.01F)) {
            callback.cancel();
        }
    }

    @Inject(method = "renderHotbar", at = @At("HEAD"))
    private void espiral$renderOverlaysBelowHotbar(float partialTick, GuiGraphics graphics,
                                                   CallbackInfo callback) {
        Minecraft minecraft = Minecraft.getInstance();
        EspiralArsenalClient.renderHelmetOverlay(graphics, minecraft);
        EspiralArsenalClient.renderSniperScope(graphics, minecraft);
    }
}
