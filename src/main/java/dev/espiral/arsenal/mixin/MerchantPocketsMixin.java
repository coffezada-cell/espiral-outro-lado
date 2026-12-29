package dev.espiral.arsenal.mixin;

import dev.espiral.arsenal.menu.BackpackMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.trading.MerchantOffer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(MerchantOffer.class)
public abstract class MerchantPocketsMixin {
    // Do not let a trade consume armor along with the items carried in it.
    @Inject(method = "satisfiedBy", at = @At("HEAD"), cancellable = true)
    private void espiral$requireEmptyPockets(ItemStack first, ItemStack second,
            CallbackInfoReturnable<Boolean> result) {
        if (first.getTagElement(BackpackMenu.KEY) != null || second.getTagElement(BackpackMenu.KEY) != null)
            result.setReturnValue(false);
    }
}
