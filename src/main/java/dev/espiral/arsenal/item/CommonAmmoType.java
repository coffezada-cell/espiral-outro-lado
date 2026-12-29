package dev.espiral.arsenal.item;

import dev.espiral.arsenal.registry.ModItems;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.ItemStack;

public enum CommonAmmoType {
    SHORT("curta"),
    LONG("longa"),
    SHELL("cartucho"),
    POWDER("polvora"),
    FLARE("sinalizador");

    private final String id;

    CommonAmmoType(String id) {
        this.id = id;
    }

    public String id() {
        return id;
    }

    public String translationKey() {
        return "ammo.espiral_arsenal." + id;
    }

    public boolean matches(ItemStack stack) {
        return stack.is(item()) && (this != FLARE || AmmoModification.get(stack) == AmmoModification.SIGNAL);
    }

    public Item item() {
        return switch (this) {
            case SHORT -> ModItems.SHORT_AMMO;
            case LONG -> ModItems.LONG_AMMO;
            case SHELL -> ModItems.SHELL;
            case POWDER -> Items.GUNPOWDER;
            case FLARE -> ModItems.SHELL;
        };
    }
}
