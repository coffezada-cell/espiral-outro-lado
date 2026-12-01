package dev.espiral.arsenal.item;

import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;

final class GunUseGuard {
    private GunUseGuard() {}

    static boolean isBlocked(Player player) {
        if (!player.isUsingItem() || player.getUsedItemHand() != InteractionHand.OFF_HAND) return false;
        if (!player.level().isClientSide) {
            player.displayClientMessage(Component.translatable("message.espiral_arsenal.gun_offhand_busy"), true);
        }
        return true;
    }
}
