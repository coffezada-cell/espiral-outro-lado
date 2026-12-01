package dev.espiral.arsenal.item;

import dev.espiral.arsenal.combat.CombatHelper;
import dev.espiral.arsenal.registry.ModItems;
import dev.espiral.arsenal.system.EffortManager;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Tier;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

public final class AlabardaAndreItem extends BaseWeaponItem implements SkillItem {
    public static final String RETURN_AT_TAG = "EspiralReturnAt";
    public static final String NEXT_DRAIN_AT_TAG = "EspiralAlabardaNextDrain";

    public AlabardaAndreItem(Tier tier, int tierDamage, float speed, Properties properties) {
        super(tier, tierDamage, speed, properties, "tooltip.espiral_arsenal.alabarda_andre");
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (!level.isClientSide && player instanceof ServerPlayer serverPlayer
                && !player.getCooldowns().isOnCooldown(this)) {
            Vec3 velocity = player.getDeltaMovement();
            float movementBonus = (float) Math.min(6.0D, velocity.horizontalDistance() * 5.0D);
            CombatHelper.hit(serverPlayer, 4.5D, 15.0F + movementBonus, stack);

            Vec3 look = player.getViewVector(1.0F);
            player.setDeltaMovement(look.x * 1.15D, Math.max(0.15D, look.y * 0.45D), look.z * 1.15D);
            player.hurtMarked = true;
            player.resetAttackStrengthTicker();
            player.getCooldowns().addCooldown(this, 20);
            level.playSound(null, player.blockPosition(), SoundEvents.TRIDENT_THROW,
                    SoundSource.PLAYERS, 1.0F, 0.9F);
        }
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide());
    }

    @Override
    public void inventoryTick(ItemStack stack, Level level, Entity entity, int slot, boolean selected) {
        super.inventoryTick(stack, level, entity, slot, selected);
        if (!level.isClientSide && entity instanceof Player player && stack.hasTag()
                && stack.getTag().contains(RETURN_AT_TAG)
                && level.getGameTime() >= stack.getTag().getLong(RETURN_AT_TAG)) {
            player.getInventory().setItem(slot, asKatana(stack));
        }
    }

    @Override
    public void activateSkill(ServerPlayer player, InteractionHand hand, ItemStack stack) {
        player.setItemInHand(hand, asKatana(stack));
        player.level().playSound(null, player.blockPosition(), SoundEvents.PLAYER_LEVELUP,
                SoundSource.PLAYERS, 0.65F, 0.82F);
        player.displayClientMessage(Component.translatable(
                "message.espiral_arsenal.alabarda_returned"), true);
    }

    public static void tickHeld(ServerPlayer player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (!stack.is(ModItems.ALABARDA_ANDRE)) return;
        if (EffortManager.getCurrent(player) <= 0) {
            returnBecauseNoEffort(player, hand, stack);
            return;
        }

        long now = player.level().getGameTime();
        long nextDrain = stack.getOrCreateTag().getLong(NEXT_DRAIN_AT_TAG);
        if (nextDrain <= 0L) {
            stack.getOrCreateTag().putLong(NEXT_DRAIN_AT_TAG, now + 40L);
            return;
        }
        if (now < nextDrain) return;

        stack.getOrCreateTag().putLong(NEXT_DRAIN_AT_TAG, now + 40L);
        EffortManager.consume(player, 1);
        if (EffortManager.getCurrent(player) <= 0) returnBecauseNoEffort(player, hand, stack);
    }

    private static void returnBecauseNoEffort(ServerPlayer player, InteractionHand hand, ItemStack stack) {
        player.setItemInHand(hand, asKatana(stack));
        player.displayClientMessage(Component.translatable(
                "message.espiral_arsenal.alabarda_no_effort"), true);
    }

    private static ItemStack asKatana(ItemStack stack) {
        ItemStack katana = CombatHelper.copyAs(stack, ModItems.KATANA_ANDRE);
        katana.getOrCreateTag().remove(RETURN_AT_TAG);
        katana.getOrCreateTag().remove(NEXT_DRAIN_AT_TAG);
        if (katana.getTag() != null && katana.getTag().isEmpty()) katana.setTag(null);
        return katana;
    }
}
