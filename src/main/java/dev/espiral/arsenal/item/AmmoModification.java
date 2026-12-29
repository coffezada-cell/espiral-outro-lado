package dev.espiral.arsenal.item;

import dev.espiral.arsenal.registry.ModItems;
import dev.espiral.arsenal.system.ModificationType;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.item.ItemStack;

/** Modifiers belong to individual ammunition stacks and are copied into the loaded magazine. */
public enum AmmoModification {
    EXPLOSIVE, INCENDIARY, SLUG, RUBBER, SIGNAL, PIERCING, HOLLOW_POINT, BLANK, BIRDSHOT, BLOOD;

    public static final String TAG = "EspiralAmmoModification";

    public ModificationType type() { return ModificationType.valueOf("AMMO_" + name()); }

    public static AmmoModification from(ModificationType type) {
        for (var value : values()) if (value.type() == type) return value;
        return null;
    }

    public static AmmoModification get(ItemStack stack) {
        if (!stack.hasTag()) return null;
        return named(stack.getTag().getString(TAG));
    }

    public static AmmoModification named(String id) {
        for (var value : values()) if (value.name().equals(id)) return value;
        return null;
    }

    public void apply(ItemStack stack) { stack.getOrCreateTag().putString(TAG, name()); }

    public static boolean isAmmo(ItemStack stack) {
        return stack.is(ModItems.SHORT_AMMO) || stack.is(ModItems.LONG_AMMO) || stack.is(ModItems.SHELL);
    }

    public boolean supports(ItemStack stack) {
        if (!isAmmo(stack)) return false;
        boolean shell = stack.is(ModItems.SHELL);
        return switch (this) {
            case EXPLOSIVE, PIERCING, BLOOD -> !shell;
            case SLUG, SIGNAL, BIRDSHOT -> shell;
            default -> true;
        };
    }

    public static boolean modify(ServerPlayer player, Container inputs, int slot, ModificationType type) {
        var modifier = from(type);
        var ammo = inputs.getItem(slot);
        int scrapSlot = -1;
        for (int i = 0; i < inputs.getContainerSize(); i++)
            if (i != slot && inputs.getItem(i).is(ModItems.METAL_PLATE)) { scrapSlot = i; break; }
        if (modifier == null || !modifier.supports(ammo) || get(ammo) != null
                || ammo.getCount() < 4 || scrapSlot < 0) {
            player.displayClientMessage(Component.translatable("message.espiral_arsenal.ammo_cost"), true);
            return false;
        }
        int batches = Math.min(ammo.getCount() / 4, inputs.getItem(scrapSlot).getCount());
        ItemStack modified = ammo.copy();
        modified.setCount(batches * 4);
        modifier.apply(modified);
        ItemStack remainder = ammo.copy();
        remainder.shrink(batches * 4);
        inputs.getItem(scrapSlot).shrink(batches);
        inputs.setItem(slot, modified);
        if (!remainder.isEmpty()) player.getInventory().placeItemBackInInventory(remainder);
        inputs.setChanged();
        return true;
    }

}
