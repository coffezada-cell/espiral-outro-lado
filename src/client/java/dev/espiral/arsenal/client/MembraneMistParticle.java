package dev.espiral.arsenal.client;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.ParticleProvider;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.client.particle.TextureSheetParticle;
import net.minecraft.core.particles.SimpleParticleType;

public final class MembraneMistParticle extends TextureSheetParticle {
    private final float maximumAlpha;
    private final double windX;
    private final double windZ;
    private final boolean ritualMist;

    private MembraneMistParticle(ClientLevel level, double x, double y, double z,
                                 double dx, double dy, double dz, SpriteSet sprites) {
        super(level, x, y, z, dx, dy, dz);
        windX = dx;
        windZ = dz;
        ritualMist = dy >= 1.0D;
        lifetime = 96 + random.nextInt(32);
        quadSize = ritualMist ? 1.1F + random.nextFloat() * 0.45F : 1.7F + random.nextFloat() * 0.8F;
        maximumAlpha = ritualMist ? 0.48F + random.nextFloat() * 0.16F : 0.44F + random.nextFloat() * 0.18F;
        gravity = 0.0F;
        hasPhysics = false;
        xd = dx;
        yd = 0.0D;
        zd = dz;
        alpha = 0.0F;
        setSprite(sprites.get(random.nextInt(4), 3));
    }

    @Override public void tick() {
        super.tick();
        if (removed) return;
        xd = windX;
        zd = windZ;
        float fadeIn = Math.min(1.0F, age / 18.0F);
        float fadeOut = Math.min(1.0F, (lifetime - age) / 24.0F);
        alpha = maximumAlpha * Math.min(fadeIn, fadeOut)
                * (ritualMist ? 1.0F : ClientMembraneState.mistOpacity());
    }

    @Override public ParticleRenderType getRenderType() {
        return ParticleRenderType.PARTICLE_SHEET_TRANSLUCENT;
    }

    public static ParticleProvider<SimpleParticleType> provider(SpriteSet sprites) {
        return (type, level, x, y, z, dx, dy, dz) ->
                new MembraneMistParticle(level, x, y, z, dx, dy, dz, sprites);
    }
}
