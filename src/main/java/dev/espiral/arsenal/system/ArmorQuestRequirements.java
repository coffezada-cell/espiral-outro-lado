package dev.espiral.arsenal.system;

import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.Enchantments;

import java.util.function.Function;

public final class ArmorQuestRequirements {
    private ArmorQuestRequirements() {}

    public static boolean fullyEnchanted(Function<EquipmentSlot, ItemStack> equipment) {
        for (EquipmentSlot slot : new EquipmentSlot[]{EquipmentSlot.HEAD, EquipmentSlot.CHEST,
                EquipmentSlot.LEGS, EquipmentSlot.FEET}) {
            ItemStack stack = equipment.apply(slot);
            if (stack == null || stack.isEmpty() || !(stack.getItem() instanceof ArmorItem armor)
                    || armor.getEquipmentSlot() != slot
                    || EnchantmentHelper.getItemEnchantmentLevel(Enchantments.ALL_DAMAGE_PROTECTION, stack) < 4
                    || EnchantmentHelper.getItemEnchantmentLevel(Enchantments.UNBREAKING, stack) < 3) return false;
        }
        return true;
    }
}
