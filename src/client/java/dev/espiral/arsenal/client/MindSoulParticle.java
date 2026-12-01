package dev.espiral.arsenal.client;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.ParticleProvider;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.client.particle.TextureSheetParticle;
import net.minecraft.core.particles.SimpleParticleType;

public final class MindSoulParticle extends TextureSheetParticle {
    private final SpriteSet sprites;

    private MindSoulParticle(ClientLevel level, double x, double y, double z,
                             double dx, double dy, double dz, SpriteSet sprites) {
        super(level, x, y, z, dx, dy, dz);
        this.sprites = sprites;
        lifetime = 22;
        quadSize = 0.23F + random.nextFloat() * 0.06F;
        gravity = -0.004F;
        hasPhysics = false;
        if (dx == 0.0D && dy == 0.0D && dz == 0.0D) {
            xd = 0.0D;
            yd = 0.0D;
            zd = 0.0D;
            gravity = 0.0F;
        }
        setSpriteFromAge(sprites);
    }

    @Override public void tick() {
        super.tick();
        if (!removed) {
            alpha = Math.min(1.0F, (lifetime - age) / 6.0F);
            setSpriteFromAge(sprites);
        }
    }

    @Override public ParticleRenderType getRenderType() {
        return ParticleRenderType.PARTICLE_SHEET_TRANSLUCENT;
    }

    public static ParticleProvider<SimpleParticleType> provider(SpriteSet sprites) {
        return (type, level, x, y, z, dx, dy, dz) ->
                new MindSoulParticle(level, x, y, z, dx, dy, dz, sprites);
    }
}
