package dev.espiral.arsenal.item;

import dev.espiral.arsenal.registry.ModEffects;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Tier;
import net.minecraft.world.level.Level;

public final class FearBladeItem extends BaseWeaponItem {
    private static final String EXPIRES_AT_TAG = "EspiralFearBladeExpiresAt";
    public static final int DURATION_TICKS = 400;

    public FearBladeItem(Tier tier, int tierDamage, float attackSpeedModifier, Properties properties) {
        super(tier, tierDamage, attackSpeedModifier, properties,
                "tooltip.espiral_arsenal.lamina_do_medo");
    }

    public static void setExpiration(ItemStack stack, long gameTime) {
        stack.getOrCreateTag().putLong(EXPIRES_AT_TAG, gameTime + DURATION_TICKS);
    }

    @Override
    public void inventoryTick(ItemStack stack, Level level, Entity entity, int slot, boolean selected) {
        if (!level.isClientSide) {
            if (stack.getTag() == null || !stack.getTag().contains(EXPIRES_AT_TAG)) {
                setExpiration(stack, level.getGameTime());
            } else if (level.getGameTime() >= stack.getTag().getLong(EXPIRES_AT_TAG)) {
                stack.shrink(1);
            }
        }
        super.inventoryTick(stack, level, entity, slot, selected);
    }

    @Override
    public boolean hurtEnemy(ItemStack stack, LivingEntity target, LivingEntity attacker) {
        target.addEffect(new MobEffectInstance(ModEffects.DEBILITATED, Integer.MAX_VALUE, 0,
                false, true, true));
        return super.hurtEnemy(stack, target, attacker);
    }
}
