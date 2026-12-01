package dev.espiral.arsenal.effect;

import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.Vec3;

public final class ParalyzedEffect extends MobEffect {
    public ParalyzedEffect() {
        super(MobEffectCategory.HARMFUL, 0x34343B);
    }

    @Override
    public boolean isDurationEffectTick(int duration, int amplifier) {
        return true;
    }

    @Override
    public void applyEffectTick(LivingEntity entity, int amplifier) {
        Vec3 movement = entity.getDeltaMovement();
        entity.setDeltaMovement(0.0D, Math.min(0.0D, movement.y), 0.0D);
        entity.hasImpulse = true;
        if (entity instanceof Mob mob) mob.getNavigation().stop();
    }
}
