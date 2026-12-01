package dev.espiral.arsenal.mixin;

import dev.espiral.arsenal.registry.ModItems;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ClickType;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(AbstractContainerMenu.class)
public abstract class ContainerClickMixin {
    @Inject(method = "clicked", at = @At("HEAD"), cancellable = true)
    private void espiral$lockBestialSlot(int slotId, int button, ClickType clickType,
                                        Player player, CallbackInfo callback) {
        if (!player.getMainHandItem().is(ModItems.BESTIAL_DESCONTROLADA)) return;
        AbstractContainerMenu self = (AbstractContainerMenu) (Object) this;
        boolean clickedBestial = slotId >= 0 && slotId < self.slots.size()
                && self.getSlot(slotId).getItem().is(ModItems.BESTIAL_DESCONTROLADA);
        boolean carryingBestial = self.getCarried().is(ModItems.BESTIAL_DESCONTROLADA);
        boolean swapsSelectedHotbar = clickType == ClickType.SWAP
                && button == player.getInventory().selected;
        if (!clickedBestial && !carryingBestial && !swapsSelectedHotbar) return;

        if (!player.level().isClientSide) {
            player.displayClientMessage(Component.translatable(
                    "message.espiral_arsenal.bestial_bound"), true);
        }
        callback.cancel();
    }
}
