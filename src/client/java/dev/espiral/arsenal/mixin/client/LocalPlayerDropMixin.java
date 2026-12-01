package dev.espiral.arsenal.mixin.client;

import dev.espiral.arsenal.registry.ModItems;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(LocalPlayer.class)
public abstract class LocalPlayerDropMixin {
    @Inject(method = "drop(Z)Z", at = @At("HEAD"), cancellable = true)
    private void espiral$keepBestialInHand(boolean dropAll,
                                           CallbackInfoReturnable<Boolean> callback) {
        LocalPlayer self = (LocalPlayer) (Object) this;
        if (!self.getMainHandItem().is(ModItems.BESTIAL_DESCONTROLADA)) return;
        self.displayClientMessage(Component.translatable(
                "message.espiral_arsenal.bestial_bound"), true);
        callback.setReturnValue(false);
    }
}
