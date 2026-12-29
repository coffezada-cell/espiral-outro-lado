package dev.espiral.arsenal.mixin.client;

import dev.espiral.arsenal.client.ClientNpcShopCycle;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.MerchantScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.MerchantMenu;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(MerchantScreen.class)
abstract class MerchantScreenCycleMixin extends AbstractContainerScreen<MerchantMenu> {
    private MerchantScreenCycleMixin(MerchantMenu menu, Inventory inventory, Component title) { super(menu, inventory, title); }
    @Inject(method = "render", at = @At("RETURN"))
    private void espiral$showShopClock(GuiGraphics graphics, int mouseX, int mouseY, float partialTick, CallbackInfo ci) {
        ClientNpcShopCycle.render(graphics, menu.containerId, leftPos, topPos, imageWidth, mouseX, mouseY);
    }
}
