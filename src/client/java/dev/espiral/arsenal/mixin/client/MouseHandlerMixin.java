package dev.espiral.arsenal.mixin.client;

import dev.espiral.arsenal.client.EspiralArsenalClient;
import net.minecraft.client.MouseHandler;
import net.minecraft.client.Minecraft;
import dev.espiral.arsenal.registry.ModItems;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArgs;
import org.spongepowered.asm.mixin.injection.invoke.arg.Args;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(MouseHandler.class)
public abstract class MouseHandlerMixin {
    @ModifyArgs(method = "turnPlayer", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/player/LocalPlayer;turn(DD)V"))
    private void espiral$steadySniperAim(Args args) {
        if (!EspiralArsenalClient.isAimingSniper(Minecraft.getInstance())) return;
        args.set(0, (double) args.get(0) * 0.20D);
        args.set(1, (double) args.get(1) * 0.20D);
    }

    @Inject(method = "onScroll", at = @At("HEAD"), cancellable = true)
    private void espiral$selectRitualWithScroll(long window, double horizontal, double vertical,
                                                CallbackInfo callback) {
        Minecraft client = Minecraft.getInstance();
        if ((client.player != null && client.player.getMainHandItem().is(ModItems.BESTIAL_DESCONTROLADA))
                || EspiralArsenalClient.handleRitualScroll(vertical)) callback.cancel();
    }
}
