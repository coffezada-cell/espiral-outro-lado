import dev.espiral.arsenal.system.ArmorQuestRequirements;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantments;
import java.util.EnumMap;

public final class ArmorQuestRegression {
    public static void main(String[] args) {
        net.minecraft.SharedConstants.tryDetectVersion();
        net.minecraft.server.Bootstrap.bootStrap();
        var worn = new EnumMap<EquipmentSlot, ItemStack>(EquipmentSlot.class);
        check(false, worn);
        worn.put(EquipmentSlot.HEAD, enchanted(Items.IRON_HELMET, 4, 3));
        worn.put(EquipmentSlot.CHEST, enchanted(Items.DIAMOND_CHESTPLATE, 4, 3));
        worn.put(EquipmentSlot.LEGS, enchanted(Items.NETHERITE_LEGGINGS, 4, 3));
        worn.put(EquipmentSlot.FEET, enchanted(Items.LEATHER_BOOTS, 4, 3));
        check(true, worn);
        worn.put(EquipmentSlot.FEET, ItemStack.EMPTY); check(false, worn);
        worn.put(EquipmentSlot.FEET, enchanted(Items.LEATHER_BOOTS, 3, 3)); check(false, worn);
        worn.put(EquipmentSlot.FEET, enchanted(Items.LEATHER_BOOTS, 4, 2)); check(false, worn);
        worn.put(EquipmentSlot.FEET, enchanted(Items.IRON_HELMET, 4, 3)); check(false, worn);
        worn.put(EquipmentSlot.FEET, enchanted(Items.IRON_SWORD, 4, 3)); check(false, worn);
        worn.put(EquipmentSlot.FEET, enchanted(Items.IRON_BOOTS, 5, 4)); check(true, worn);
        System.out.println("PASS: complete armor, missing piece, both enchantment limits, wrong slots and non-armor rejected");
    }
    private static ItemStack enchanted(Item item, int protection, int unbreaking) {
        ItemStack result = new ItemStack(item);
        result.enchant(Enchantments.ALL_DAMAGE_PROTECTION, protection);
        result.enchant(Enchantments.UNBREAKING, unbreaking);
        return result;
    }
    private static void check(boolean expected, EnumMap<EquipmentSlot, ItemStack> worn) {
        if (ArmorQuestRequirements.fullyEnchanted(worn::get) != expected)
            throw new AssertionError("Armor requirement should be " + expected);
    }
}
