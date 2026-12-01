package dev.espiral.arsenal.client;

import dev.espiral.arsenal.entity.AnarchicEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.core.particles.ParticleTypes;

public final class AnarchicFlames {
    private AnarchicFlames() {}

    public static void tick(Minecraft client) {
        if (client.level == null || client.player == null || client.isPaused()) return;
        for (AnarchicEntity entity : client.level.getEntitiesOfClass(AnarchicEntity.class,
                client.player.getBoundingBox().inflate(32.0D),
                anarchic -> anarchic.isUncontrolled() && anarchic.isAlive())) {
            for (int index = 0; index < 2; index++) {
                double x = entity.getX() + (entity.getRandom().nextDouble() - 0.5D) * 0.75D;
                double y = entity.getY() + entity.getRandom().nextDouble() * entity.getBbHeight();
                double z = entity.getZ() + (entity.getRandom().nextDouble() - 0.5D) * 0.75D;
                var particle = client.particleEngine.createParticle(ParticleTypes.SOUL_FIRE_FLAME,
                        x, y, z, 0.0D, 0.025D, 0.0D);
                if (particle != null) particle.setColor(0.95F, 0.15F, 0.95F);
            }
        }
    }
}
