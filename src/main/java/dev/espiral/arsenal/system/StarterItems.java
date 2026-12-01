package dev.espiral.arsenal.system;

import dev.espiral.arsenal.data.ModAttachments;
import dev.espiral.arsenal.item.OrdoCompassItem;
import dev.espiral.arsenal.registry.ModItems;
import net.fabricmc.fabric.api.attachment.v1.AttachmentTarget;
import net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/** Supplies the first spawn and death respawns, without duplicating items kept by keepInventory. */
public final class StarterItems {
    private StarterItems() {}

    public static void register() {
        ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> {
            if (((AttachmentTarget) handler.player).getAttachedOrCreate(ModAttachments.STARTER_ITEMS_RECEIVED) == 0)
                grant(handler.player);
        });
        ServerPlayerEvents.AFTER_RESPAWN.register((oldPlayer, newPlayer, alive) -> {
            if (!alive) grant(newPlayer);
        });
    }

    private static void grant(ServerPlayer player) {
        giveIfMissing(player, ModItems.SELO_COMUNIDADE);
        giveIfMissing(player, ModItems.BUSSOLA_DA_ORDEM);
        ((AttachmentTarget) player).setAttached(ModAttachments.STARTER_ITEMS_RECEIVED, 1);
    }

    private static void giveIfMissing(ServerPlayer player, Item item) {
        // Compare item identity, not NBT: the compass carries target coordinates,
        // and either item may have a custom name supplied by the player.
        for (int slot = 0; slot < player.getInventory().getContainerSize(); slot++) {
            ItemStack existing = player.getInventory().getItem(slot);
            if (!existing.is(item)) continue;
            if (item == ModItems.BUSSOLA_DA_ORDEM)
                OrdoCompassItem.updateTarget(existing, player.serverLevel(), player);
            return;
        }
        ItemStack stack = item.getDefaultInstance();
        if (item == ModItems.BUSSOLA_DA_ORDEM)
            OrdoCompassItem.updateTarget(stack, player.serverLevel(), player);
        if (!player.getInventory().add(stack)) player.drop(stack, false);
    }
}
