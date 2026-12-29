package dev.espiral.arsenal.mixin;

import dev.espiral.arsenal.registry.ModItems;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.Enchantments;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Enchantment.class)
public abstract class EnchantmentMixin {
    @Inject(method = "canEnchant", at = @At("HEAD"), cancellable = true)
    private void espiral$allowAxeEnchantmentsOnAguiar(ItemStack stack, CallbackInfoReturnable<Boolean> result) {
        if (((Object) this == Enchantments.LOYALTY || (Object) this == Enchantments.BLOCK_EFFICIENCY)
                && (stack.is(ModItems.AGUIAR) || stack.is(ModItems.AGUIAR_COM_CORDA))) {
            result.setReturnValue(true);
        }
    }
}
