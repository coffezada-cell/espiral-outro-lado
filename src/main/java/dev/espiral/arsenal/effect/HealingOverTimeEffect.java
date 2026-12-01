package dev.espiral.arsenal.effect;

import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.entity.LivingEntity;

public final class HealingOverTimeEffect extends MobEffect {
    public HealingOverTimeEffect() {
        super(MobEffectCategory.BENEFICIAL, 0x6C61B8);
    }

    @Override
    public boolean isDurationEffectTick(int duration, int amplifier) {
        return duration % 20 == 1;
    }

    @Override
    public void applyEffectTick(LivingEntity entity, int amplifier) {
        entity.heal(1.0F);
    }
}
