package dev.espiral.arsenal.registry;

import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ArmorMaterial;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.Ingredient;

public enum ModArmorMaterials implements ArmorMaterial {
    COLOSSO("colosso", 740, 5, 3.0F, 0.1F),
    LABIRINTO("labirinto", 520, 2, 2.0F, 0.0F),
    FAIXAS_FANTASMA("faixas_fantasma", 520, 2, 0.0F, 0.0F),
    MUTILADOR_NOTURNO("mutilador_noturno", 520, 2, 4.0F, 2.0F),
    AARON_OUTFIT("traje_aaron", 520, 0, 0, 0.0F, 0.0F),
    CASACO_X("casaco_x", 520, 0, 7, 4.0F, 0.0F);

    private final String name;
    private final int durability;
    private final int helmetDefense;
    private final int chestDefense;
    private final float toughness;
    private final float knockbackResistance;

    ModArmorMaterials(String name, int durability, int helmetDefense,
                      float toughness, float knockbackResistance) {
        this(name, durability, helmetDefense, 0, toughness, knockbackResistance);
    }

    ModArmorMaterials(String name, int durability, int helmetDefense, int chestDefense,
                      float toughness, float knockbackResistance) {
        this.name = name;
        this.durability = durability;
        this.helmetDefense = helmetDefense;
        this.chestDefense = chestDefense;
        this.toughness = toughness;
        this.knockbackResistance = knockbackResistance;
    }

    @Override public int getDurabilityForType(ArmorItem.Type type) { return durability; }
    @Override public int getDefenseForType(ArmorItem.Type type) {
        return type == ArmorItem.Type.HELMET ? helmetDefense
                : type == ArmorItem.Type.CHESTPLATE ? chestDefense : 0;
    }
    @Override public int getEnchantmentValue() { return 15; }
    @Override public SoundEvent getEquipSound() { return SoundEvents.ARMOR_EQUIP_NETHERITE; }
    @Override public Ingredient getRepairIngredient() { return Ingredient.of(Items.NETHERITE_INGOT); }
    @Override public String getName() { return "espiral_arsenal:" + name; }
    @Override public float getToughness() { return toughness; }
    @Override public float getKnockbackResistance() { return knockbackResistance; }
}
