package dev.espiral.arsenal.item;

import dev.espiral.arsenal.registry.ModEffects;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Tier;

public final class EreshkigalItem extends BaseWeaponItem {
    private static final int EFFECT_DURATION = 100;

    public EreshkigalItem(Tier tier, int tierDamage, float attackSpeedModifier,
                          Properties properties) {
        super(tier, tierDamage, attackSpeedModifier, properties,
                "tooltip.espiral_arsenal.ereshkigal");
    }

    @Override
    public boolean hurtEnemy(ItemStack stack, LivingEntity target, LivingEntity attacker) {
        if (!attacker.level().isClientSide) {
            target.addEffect(new MobEffectInstance(ModEffects.DESOLATED,
                    EFFECT_DURATION, 0, false, true, true));
            if (attacker.getRandom().nextFloat() < 0.01F) {
                target.addEffect(new MobEffectInstance(ModEffects.DEBILITATED,
                        EFFECT_DURATION, 0, false, true, true));
            }
            if (attacker.getRandom().nextFloat() < 0.10F) {
                target.addEffect(new MobEffectInstance(ModEffects.BLEEDING,
                        EFFECT_DURATION, 0, false, true, true));
            }
            if (attacker.getRandom().nextFloat() < 0.05F) {
                target.addEffect(new MobEffectInstance(ModEffects.FRIGHTENED,
                        EFFECT_DURATION, 0, false, true, true));
            }
        }
        return super.hurtEnemy(stack, target, attacker);
    }
}
