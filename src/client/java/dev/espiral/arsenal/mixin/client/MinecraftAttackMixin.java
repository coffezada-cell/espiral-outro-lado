package dev.espiral.arsenal.mixin.client;

import dev.espiral.arsenal.item.FirearmController;
import dev.espiral.arsenal.client.GauntletClientController;
import dev.espiral.arsenal.client.EspiralArsenalClient;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Minecraft.class)
public abstract class MinecraftAttackMixin {
    @Inject(method = "startAttack", at = @At("HEAD"), cancellable = true)
    private void espiral$fireInsteadOfAttack(CallbackInfoReturnable<Boolean> callback) {
        Minecraft client = Minecraft.getInstance();
        if (EspiralArsenalClient.isBestialTransforming()) {
            callback.setReturnValue(false);
            return;
        }
        if (GauntletClientController.isEquipped(client) && !GauntletClientController.usesBetterCombat()) {
            callback.setReturnValue(false);
            return;
        }
        if (client.player == null || !FirearmController.isFirearm(client.player.getMainHandItem())) return;
        callback.setReturnValue(false);
    }

    @Inject(method = "continueAttack", at = @At("HEAD"), cancellable = true)
    private void espiral$keepGunStillWhileHoldingAttack(boolean attacking, CallbackInfo callback) {
        Minecraft client = Minecraft.getInstance();
        if (EspiralArsenalClient.isBestialTransforming()) {
            callback.cancel();
            return;
        }
        if (GauntletClientController.isEquipped(client) && !GauntletClientController.usesBetterCombat()) {
            callback.cancel();
            return;
        }
        if (client.player != null && FirearmController.isFirearm(client.player.getMainHandItem())) {
            callback.cancel();
        }
    }

    @Inject(method = "startUseItem", at = @At("HEAD"), cancellable = true)
    private void espiral$punchWithOffhandGauntlet(CallbackInfo callback) {
        if (EspiralArsenalClient.isBestialTransforming()) {
            callback.cancel();
            return;
        }
        if (GauntletClientController.isEquipped(Minecraft.getInstance())
                && !GauntletClientController.usesBetterCombat()) callback.cancel();
    }
}
