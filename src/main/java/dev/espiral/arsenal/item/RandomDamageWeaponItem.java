package dev.espiral.arsenal.item;

import dev.espiral.arsenal.system.DamageSystem;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Tier;

public final class RandomDamageWeaponItem extends BaseWeaponItem {
    private final int bonusRange;

    public RandomDamageWeaponItem(Tier tier, int tierDamage, float attackSpeedModifier, Properties properties,
                                  String tooltipKey, int bonusRange) {
        super(tier, tierDamage, attackSpeedModifier, properties, tooltipKey);
        this.bonusRange = bonusRange;
    }

    @Override
    public boolean hurtEnemy(ItemStack stack, LivingEntity target, LivingEntity attacker) {
        if (!attacker.level().isClientSide && attacker instanceof Player player && target.isAlive()) {
            int bonus = player.getRandom().nextInt(bonusRange + 1);
            if (bonus > 0) {
                target.invulnerableTime = 0;
                DamageSystem.withoutAdjustments(
                        () -> target.hurt(player.damageSources().playerAttack(player), bonus));
            }
        }
        return super.hurtEnemy(stack, target, attacker);
    }
}
