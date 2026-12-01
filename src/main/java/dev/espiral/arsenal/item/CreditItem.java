package dev.espiral.arsenal.item;

import net.minecraft.world.item.Item;

/** Créditos usam o limite normal de pilha do Minecraft. */
public final class CreditItem extends Item {
    public CreditItem() {
        super(new Properties().stacksTo(64));
    }
}
