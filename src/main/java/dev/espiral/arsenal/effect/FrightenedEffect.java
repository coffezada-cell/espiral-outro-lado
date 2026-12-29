package dev.espiral.arsenal.effect;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.util.DefaultRandomPos;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

public final class FrightenedEffect extends MobEffect {
    public FrightenedEffect() {
        super(MobEffectCategory.HARMFUL, 0x512069);
    }

    @Override
    public boolean isDurationEffectTick(int duration, int amplifier) {
        return duration % 10 == 0;
    }

    @Override
    public void applyEffectTick(LivingEntity entity, int amplifier) {
        if (entity.level() instanceof ServerLevel serverLevel) {
            serverLevel.sendParticles(ParticleTypes.SCULK_SOUL,
                    entity.getX(), entity.getY() + entity.getBbHeight() * 0.5D, entity.getZ(),
                    5, entity.getBbWidth() * 0.45D + 0.1D,
                    entity.getBbHeight() * 0.4D, entity.getBbWidth() * 0.45D + 0.1D, 0.012D);
        }
        if (!(entity instanceof PathfinderMob mob) || entity.level().isClientSide) return;
        // The crawler already has a path away from the specific flame that frightened it.
        if (mob instanceof dev.espiral.arsenal.entity.ShadowCrawlerEntity crawler && crawler.isFleeingFlame()) return;
        AABB search = entity.getBoundingBox().inflate(10.0D);
        LivingEntity threat = entity.level().getEntitiesOfClass(LivingEntity.class, search,
                        candidate -> candidate != entity && candidate.isAlive()
                                && (candidate instanceof Player || candidate instanceof Enemy))
                .stream().min(java.util.Comparator.comparingDouble(entity::distanceToSqr)).orElse(null);
        if (threat == null) return;
        Vec3 escape = DefaultRandomPos.getPosAway(mob, 12, 7, threat.position());
        if (escape == null) {
            Vec3 away = entity.position().subtract(threat.position());
            if (away.lengthSqr() > 0.001D) escape = entity.position().add(away.normalize().scale(8.0D));
        }
        if (escape != null) mob.getNavigation().moveTo(escape.x, escape.y, escape.z, 1.3D);
    }
}
