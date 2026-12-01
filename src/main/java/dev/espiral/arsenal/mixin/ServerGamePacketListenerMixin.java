package dev.espiral.arsenal.mixin;

import dev.espiral.arsenal.registry.ModItems;
import net.minecraft.network.protocol.game.ServerboundSetCarriedItemPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ServerGamePacketListenerImpl.class)
public abstract class ServerGamePacketListenerMixin {
    @Shadow public ServerPlayer player;

    @Inject(method = "handleSetCarriedItem", at = @At("HEAD"), cancellable = true)
    private void espiral$lockBestialSelection(ServerboundSetCarriedItemPacket packet,
                                              CallbackInfo callback) {
        if (player.getMainHandItem().is(ModItems.BESTIAL_DESCONTROLADA)) callback.cancel();
    }
}
