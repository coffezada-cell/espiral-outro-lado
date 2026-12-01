package dev.espiral.arsenal.item;

import dev.espiral.arsenal.combat.CombatHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Tier;
import net.minecraft.world.item.UseAnim;
import net.minecraft.world.level.Level;

public final class AdemarItem extends BaseWeaponItem {
    public AdemarItem(Tier tier, int tierDamage, float speed, Properties properties) {
        super(tier, tierDamage, speed, properties, "tooltip.espiral_arsenal.ademar");
    }

    @Override
    public boolean hurtEnemy(ItemStack stack, LivingEntity target, LivingEntity attacker) {
        attacker.heal(2.0F);
        return super.hurtEnemy(stack, target, attacker);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, net.minecraft.world.entity.player.Player player,
                                                    InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (player.getCooldowns().isOnCooldown(this)) {
            return InteractionResultHolder.fail(stack);
        }
        player.startUsingItem(hand);
        return InteractionResultHolder.consume(stack);
    }

    @Override
    public int getUseDuration(ItemStack stack) {
        return 72000;
    }

    @Override
    public UseAnim getUseAnimation(ItemStack stack) {
        return UseAnim.NONE;
    }

    @Override
    public void releaseUsing(ItemStack stack, Level level, LivingEntity living, int timeLeft) {
        if (!(level instanceof ServerLevel serverLevel) || !(living instanceof ServerPlayer player)) {
            return;
        }

        int chargedTicks = Math.min(60, getUseDuration(stack) - timeLeft);
        float charge = chargedTicks / 60.0F;
        float bonusDamage = 16.0F * charge;
        float damage = 9.0F + bonusDamage;
        CombatHelper.chargedSweep(player, 6.5D, damage, stack);

        int cooldown = 15 + Math.round(charge * 24.0F);
        player.getCooldowns().addCooldown(this, cooldown);
        serverLevel.playSound(null, player.blockPosition(), SoundEvents.PLAYER_ATTACK_STRONG,
                SoundSource.PLAYERS, 1.0F, 0.7F + serverLevel.random.nextFloat() * 0.2F);
        player.swing(player.getUsedItemHand(), true);
    }
}
