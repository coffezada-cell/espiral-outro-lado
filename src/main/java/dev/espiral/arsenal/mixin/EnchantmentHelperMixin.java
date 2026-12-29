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
    private static void espiral$allowAxeEnchantmentsInEnchantingTable(int cost, ItemStack stack,
            boolean allowTreasure, CallbackInfoReturnable<List<EnchantmentInstance>> callback) {
        if (!stack.is(ModItems.AGUIAR) && !stack.is(ModItems.AGUIAR_COM_CORDA)) return;
        List<EnchantmentInstance> available = new ArrayList<>(callback.getReturnValue());
        for (Enchantment enchantment : List.of(Enchantments.LOYALTY, Enchantments.BLOCK_EFFICIENCY)) {
            if (available.stream().anyMatch(candidate -> candidate.enchantment == enchantment)) continue;
            for (int level = enchantment.getMaxLevel(); level >= enchantment.getMinLevel(); level--) {
                if (cost < enchantment.getMinCost(level) || cost > enchantment.getMaxCost(level)) continue;
                available.add(new EnchantmentInstance(enchantment, level));
                break;
            }
        }
        callback.setReturnValue(available);
    }

    // Vanilla handles retaliation by visiting the NBT list, not by asking for a single level.
    @org.spongepowered.asm.mixin.injection.Redirect(method = "runIterationOnItem", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/item/ItemStack;getEnchantmentTags()Lnet/minecraft/nbt/ListTag;"))
    private static net.minecraft.nbt.ListTag espiral$spikes(ItemStack stack) {
        var enchantments = stack.getEnchantmentTags();
        if (!(stack.getItem() instanceof net.minecraft.world.item.ArmorItem)
                || !WeaponData.has(stack, ModificationType.SPIKED)) return enchantments;
        var copy = enchantments.copy();
        for (int i = 0; i < copy.size(); i++) {
            var tag = copy.getCompound(i);
            if ("minecraft:thorns".equals(tag.getString("id"))) {
                tag.putShort("lvl", (short)(tag.getShort("lvl") + 1));
                return copy;
            }
        }
        var entry = new net.minecraft.nbt.CompoundTag();
        entry.putString("id", "minecraft:thorns");
        entry.putShort("lvl", (short)1);
        copy.add(entry);
        return copy;
    }

    @Inject(method = "getItemEnchantmentLevel", at = @At("RETURN"), cancellable = true)
    private static void espiral$stackLuckyFortune(Enchantment enchantment, ItemStack stack,
                                                  CallbackInfoReturnable<Integer> callback) {
        if (enchantment == Enchantments.DEPTH_STRIDER && WeaponData.has(stack, ModificationType.MARINE)
                || enchantment == Enchantments.THORNS && WeaponData.has(stack, ModificationType.SPIKED))
            callback.setReturnValue(callback.getReturnValue() + 1);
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
