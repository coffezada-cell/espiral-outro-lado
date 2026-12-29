package dev.espiral.arsenal.system;

import dev.espiral.arsenal.registry.ModItems;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;

/** Converts one held drink after the mining or attack transaction has finished. */
public final class ImprovisedBottle {
    private ImprovisedBottle() {}

    public static void breakHeldBottle(ServerPlayer player, ItemStack used) {
        if (used.isEmpty() || !used.is(ModItems.DESERTICA) || player.getMainHandItem() != used) return;
        ItemStack remaining = used.copyWithCount(used.getCount() - 1);
        if (player.isUsingItem() && player.getUseItem() == used) player.stopUsingItem();
        used.setCount(0);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModItems.BROKEN_BOTTLE));
        if (!remaining.isEmpty() && !player.getInventory().add(remaining)) player.drop(remaining, false);
        player.getInventory().setChanged();
        player.containerMenu.broadcastChanges();
        player.level().playSound(null, player.blockPosition(), SoundEvents.GLASS_BREAK,
                SoundSource.PLAYERS, 0.8F, 1.2F);
    }
}
