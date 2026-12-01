package dev.espiral.arsenal.item;

import dev.espiral.arsenal.registry.ModItems;
import net.minecraft.world.item.Item;

public enum CommonAmmoType {
    SHORT("curta"),
    LONG("longa"),
    SHELL("cartucho");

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

    public Item item() {
        return switch (this) {
            case SHORT -> ModItems.SHORT_AMMO;
            case LONG -> ModItems.LONG_AMMO;
            case SHELL -> ModItems.SHELL;
        };
    }
}
