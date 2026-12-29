package dev.espiral.arsenal.effect;

import dev.espiral.arsenal.registry.ModEffects;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.block.Blocks;

public final class BleedingEffect extends MobEffect {
    public BleedingEffect() {
        super(MobEffectCategory.HARMFUL, 0xA20F18);
    }

    public static void showOnDamage(LivingEntity victim) {
        if (!(victim.level() instanceof ServerLevel level) || !victim.hasEffect(ModEffects.BLEEDING)) return;
        var fragments = new BlockParticleOption(ParticleTypes.BLOCK, Blocks.RED_CONCRETE.defaultBlockState());
        double spread = victim.getBbWidth() * 0.35;
        level.sendParticles(fragments, victim.getX(), victim.getY(0.5), victim.getZ(),
                10, spread, victim.getBbHeight() * 0.22, spread, 0.05);
    }

    @Override
    public boolean isDurationEffectTick(int duration, int amplifier) {
        int interval = Math.max(5, 15 >> amplifier);
        return duration % interval == 0;
    }

    @Override
    public void applyEffectTick(LivingEntity entity, int amplifier) {
        entity.hurt(entity.damageSources().magic(), 1.0F + amplifier * 0.5F);
    }
}
