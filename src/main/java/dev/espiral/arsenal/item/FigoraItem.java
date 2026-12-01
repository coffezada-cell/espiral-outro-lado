package dev.espiral.arsenal.item;

import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Tier;

public final class FigoraItem extends BaseWeaponItem {
    public FigoraItem(Tier tier, int tierDamage, float attackSpeedModifier, Properties properties) {
        super(tier, tierDamage, attackSpeedModifier, properties, "tooltip.espiral_arsenal.figora");
    }

    @Override
    public boolean hurtEnemy(ItemStack stack, LivingEntity target, LivingEntity attacker) {
        if (attacker instanceof Player player) {
            boolean critical = player.fallDistance > 0.0F && !player.onGround() && !player.onClimbable()
                    && !player.isInWater() && !player.hasEffect(MobEffects.BLINDNESS) && !player.isPassenger();
            player.heal(critical ? 4.0F : 2.0F);
        }
        return super.hurtEnemy(stack, target, attacker);
    }
}
