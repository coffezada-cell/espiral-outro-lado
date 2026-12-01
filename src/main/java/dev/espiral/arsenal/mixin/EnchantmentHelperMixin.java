package dev.espiral.arsenal.mixin;

import dev.espiral.arsenal.system.ModificationType;
import dev.espiral.arsenal.system.CurseType;
import dev.espiral.arsenal.system.WeaponData;
import dev.espiral.arsenal.registry.ModItems;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.EnchantmentInstance;
import net.minecraft.world.item.enchantment.Enchantments;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.ArrayList;
import java.util.List;

@Mixin(EnchantmentHelper.class)
public abstract class EnchantmentHelperMixin {
    @Inject(method = "getAvailableEnchantmentResults", at = @At("RETURN"), cancellable = true)
    private static void espiral$allowLoyaltyInEnchantingTable(int cost, ItemStack stack,
            boolean allowTreasure, CallbackInfoReturnable<List<EnchantmentInstance>> callback) {
        if (!stack.is(ModItems.AGUIAR) && !stack.is(ModItems.AGUIAR_COM_CORDA)) return;
        for (int level = Enchantments.LOYALTY.getMaxLevel(); level >= 1; level--) {
            if (cost < Enchantments.LOYALTY.getMinCost(level)
                    || cost > Enchantments.LOYALTY.getMaxCost(level)) continue;
            List<EnchantmentInstance> available = new ArrayList<>(callback.getReturnValue());
            available.add(new EnchantmentInstance(Enchantments.LOYALTY, level));
            callback.setReturnValue(available);
            break;
        }
    }

    @Inject(method = "getItemEnchantmentLevel", at = @At("RETURN"), cancellable = true)
    private static void espiral$stackLuckyFortune(Enchantment enchantment, ItemStack stack,
                                                  CallbackInfoReturnable<Integer> callback) {
        if (enchantment == Enchantments.BLOCK_FORTUNE
                && WeaponData.has(stack, ModificationType.LUCKY)) {
            callback.setReturnValue(callback.getReturnValue() + 2);
        }
        if (enchantment == Enchantments.MOB_LOOTING
                && WeaponData.has(stack, CurseType.USURPER)) {
            callback.setReturnValue(Math.max(3, callback.getReturnValue()));
        }
    }
}
