package dev.espiral.arsenal.mixin;

import dev.espiral.arsenal.registry.ModItems;
import dev.espiral.arsenal.system.EffortManager;
import dev.espiral.arsenal.data.ModAttachments;
import net.fabricmc.fabric.api.attachment.v1.AttachmentTarget;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.server.level.ServerPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(ServerPlayer.class)
public abstract class ServerPlayerMixin {
    @org.spongepowered.asm.mixin.injection.ModifyVariable(
            method = "giveExperiencePoints", at = @At("HEAD"), argsOnly = true)
    private int espiral$intellectualExperience(int amount) {
        return dev.espiral.arsenal.system.ArmorCurseSystem.experienceGain((ServerPlayer) (Object) this, amount);
    }

    @Inject(method = "drop(Z)Z", at = @At("HEAD"), cancellable = true)
    private void espiral$keepBestialInHand(boolean dropAll,
                                           CallbackInfoReturnable<Boolean> callback) {
        ServerPlayer self = (ServerPlayer) (Object) this;
        if (!self.getMainHandItem().is(ModItems.BESTIAL_DESCONTROLADA)) return;
        self.displayClientMessage(Component.translatable(
                "message.espiral_arsenal.bestial_bound"), true);
        callback.setReturnValue(false);
    }

    @Inject(method = "drop(Lnet/minecraft/world/item/ItemStack;ZZ)Lnet/minecraft/world/entity/item/ItemEntity;",
            at = @At("HEAD"), cancellable = true)
    private void espiral$discardDroppedSeal(ItemStack dropped, boolean scatter, boolean trace,
                                            CallbackInfoReturnable<ItemEntity> callback) {
        if (dropped.is(ModItems.SELO_COMUNIDADE)) callback.setReturnValue(null);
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
