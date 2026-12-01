package dev.espiral.arsenal.item;

import dev.espiral.arsenal.combat.CombatHelper;
import dev.espiral.arsenal.registry.ModItems;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.fabricmc.fabric.api.event.player.UseEntityCallback;
import net.fabricmc.fabric.api.event.player.UseItemCallback;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;

import java.util.UUID;

public final class GauntletController {
    private static final double PUNCH_RANGE = 3.25D;
    private static final UUID PAIR_SPEED_ID = UUID.fromString("13b80f5b-ea95-485f-a3fa-d4370ab07dad");
    // Better Combat 1.9 uses this MULTIPLY_BASE modifier for its dual-wield bonus.
    private static final UUID BETTER_COMBAT_SPEED_ID = UUID.fromString("6b364332-0dc4-11ed-861d-0242ac120002");
    private static final UUID PAIR_SPEED_CORRECTION_ID = UUID.fromString("bf51dabc-5838-4f0c-80de-4aa942319b0d");

    private GauntletController() {}

    public static void register() {
        UseItemCallback.EVENT.register((player, level, hand) -> isBlockedOffhand(player, hand)
                ? InteractionResultHolder.fail(player.getItemInHand(hand))
                : InteractionResultHolder.pass(player.getItemInHand(hand)));
        UseBlockCallback.EVENT.register((player, level, hand, hit) ->
                isBlockedOffhand(player, hand) ? InteractionResult.FAIL : InteractionResult.PASS);
        UseEntityCallback.EVENT.register((player, level, hand, entity, hit) ->
                isBlockedOffhand(player, hand) ? InteractionResult.FAIL : InteractionResult.PASS);
    }

    public static void punch(ServerPlayer player, boolean offhandPunch) {
        if (!player.isAlive() || player.isSpectator() || !isPairEquipped(player)) return;
        if (player.getAttackStrengthScale(0.5F) < 1.0F) return;

        InteractionHand animatedHand = offhandPunch ? InteractionHand.OFF_HAND : InteractionHand.MAIN_HAND;
        CombatHelper.AimResult result = CombatHelper.aim(player, PUNCH_RANGE);
        if (result.entity() != null) {
            ItemStack mainHand = player.getMainHandItem();
            ItemStack offHand = player.getOffhandItem();
            try {
                if (offhandPunch) {
                    player.setItemInHand(InteractionHand.MAIN_HAND, offHand);
                    player.setItemInHand(InteractionHand.OFF_HAND, mainHand);
                }
                player.attack(result.entity());
            } finally {
                if (offhandPunch) {
                    player.setItemInHand(InteractionHand.MAIN_HAND, mainHand);
                    player.setItemInHand(InteractionHand.OFF_HAND, offHand);
                }
            }
        }
        else {
            player.resetAttackStrengthTicker();
        }
        player.swing(animatedHand, true);
    }

    public static boolean isPairEquipped(LivingEntity entity) {
        return entity.getMainHandItem().is(ModItems.MANOPLAS)
                && entity.getOffhandItem().is(ModItems.MANOPLAS);
    }

    public static void updateAttackSpeed(Player player) {
        AttributeInstance speed = player.getAttribute(Attributes.ATTACK_SPEED);
        if (speed == null) return;
        boolean paired = isPairEquipped(player);
        setModifier(speed, PAIR_SPEED_ID, "Manoplas em par", paired ? 0.3D : 0.0D,
                AttributeModifier.Operation.ADDITION);
        AttributeModifier betterCombat = speed.getModifier(BETTER_COMBAT_SPEED_ID);
        double correction = paired && betterCombat != null
                && betterCombat.getOperation() == AttributeModifier.Operation.MULTIPLY_BASE
                ? -betterCombat.getAmount() : 0.0D;
        setModifier(speed, PAIR_SPEED_CORRECTION_ID, "Manoplas sem aceleracao de empunhadura dupla",
                correction, AttributeModifier.Operation.MULTIPLY_BASE);
    }

    private static void setModifier(AttributeInstance attribute, UUID id, String name,
                                    double amount, AttributeModifier.Operation operation) {
        AttributeModifier current = attribute.getModifier(id);
        if (current != null && current.getAmount() == amount && current.getOperation() == operation) return;
        if (current != null) attribute.removeModifier(id);
        if (Math.abs(amount) > 0.000001D) {
            attribute.addTransientModifier(new AttributeModifier(id, name, amount, operation));
        }
    }

    private static boolean isBlockedOffhand(Player player, InteractionHand hand) {
        return hand == InteractionHand.OFF_HAND && isPairEquipped(player);
    }
}
