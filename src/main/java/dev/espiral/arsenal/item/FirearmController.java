package dev.espiral.arsenal.item;

/*
 * Regras de uso das armas de fogo, incluindo mira e mão secundária.
 * Dano, carregamento e disparos também passam por CommonFirearmItem.
 */

import dev.espiral.arsenal.data.ModAttachments;
import dev.espiral.arsenal.registry.ModItems;
import dev.espiral.arsenal.system.EffortManager;
import net.fabricmc.fabric.api.attachment.v1.AttachmentTarget;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

public final class FirearmController {
    private FirearmController() {}

    static void maybeConsumeShotEffort(ServerPlayer player) {
        if (player.getRandom().nextFloat() < 0.24F && EffortManager.getCurrent(player) > 0) {
            EffortManager.set(player, EffortManager.getCurrent(player) - 1, EffortManager.getMax(player));
        }
    }

    public static boolean isFirearm(ItemStack stack) {
        return stack.getItem() instanceof AimableFirearmItem;
    }

    public static boolean isAiming(Player player) {
        return player.isUsingItem() && player.getUsedItemHand() == InteractionHand.MAIN_HAND
                && isFirearm(player.getUseItem()) && !hidesOffhand(player);
    }

    public static boolean hidesOffhand(Player player) {
        ItemStack gun = player.getMainHandItem();
        return !player.getOffhandItem().isEmpty() && isFirearm(gun)
                && !gun.is(ModItems.PISTOL) && !gun.is(ModItems.PISTOL_1911) && !gun.is(ModItems.REVOLVER) && !gun.is(ModItems.PISTOLA_DARA);
    }

    public static void fireMainHand(ServerPlayer player) {
        ItemStack stack = player.getMainHandItem();
        if (!player.isAlive() || player.isSpectator() || !isFirearm(stack)) return;
        if (GunUseGuard.isBlocked(player)) return;
        AttachmentTarget data = (AttachmentTarget) player;
        long gameTick = player.level().getGameTime();
        if (data.getAttachedOrCreate(ModAttachments.LAST_GUN_REQUEST_TICK) == gameTick) return;
        data.setAttached(ModAttachments.LAST_GUN_REQUEST_TICK, gameTick);

        if (player.getCooldowns().isOnCooldown(stack.getItem())) return;

        if (stack.is(ModItems.ARCABUZ)) ArcabuzItem.fire(player, InteractionHand.MAIN_HAND);
        else if (stack.is(ModItems.DOZE_ALHEIA)) DozeAlheiaItem.fire(player, InteractionHand.MAIN_HAND);
        else if (stack.is(ModItems.DOZE_BORIS)) DozeBorisItem.fire(player, InteractionHand.MAIN_HAND);
        else if (stack.is(ModItems.DOZE_SANGUE)) DozeSangueItem.fire(player, InteractionHand.MAIN_HAND);
        else if (stack.getItem() instanceof CommonFirearmItem firearm) {
            firearm.fire(player, InteractionHand.MAIN_HAND, stack);
        }
    }

    public static void reloadMainHand(ServerPlayer player) {
        ItemStack stack = player.getMainHandItem();
        if (stack.getItem() instanceof CommonFirearmItem firearm) {
            firearm.beginReload(player, stack);
        }
    }
}
