package dev.espiral.arsenal.mixin;

import dev.espiral.arsenal.registry.ModItems;
import dev.espiral.arsenal.system.EffortManager;
import dev.espiral.arsenal.data.ModAttachments;
import net.fabricmc.fabric.api.attachment.v1.AttachmentTarget;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(ServerPlayer.class)
public abstract class ServerPlayerMixin {
    @Inject(method = "drop(Z)Z", at = @At("HEAD"), cancellable = true)
    private void espiral$keepBestialInHand(boolean dropAll,
                                           CallbackInfoReturnable<Boolean> callback) {
        ServerPlayer self = (ServerPlayer) (Object) this;
        if (!self.getMainHandItem().is(ModItems.BESTIAL_DESCONTROLADA)) return;
        self.displayClientMessage(Component.translatable(
                "message.espiral_arsenal.bestial_bound"), true);
        callback.setReturnValue(false);
    }

    @Inject(method = "stopSleepInBed", at = @At("HEAD"))
    private void espiral$restoreEffortFromSleep(boolean skipSleepTimer, boolean updateSleepingPlayers,
                                                CallbackInfo callback) {
        ServerPlayer self = (ServerPlayer) (Object) this;
        if (self.isSleepingLongEnough()) {
            EffortManager.restoreSleep(self);
            ((AttachmentTarget) self).setAttached(ModAttachments.BOMBORO_EFFORT, 4);
            ((AttachmentTarget) self).setAttached(ModAttachments.GANJA_USES_BEFORE_SLEEP, 0);
        }
    }
}
