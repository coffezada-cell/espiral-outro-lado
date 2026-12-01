package dev.espiral.arsenal.client;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.ParticleProvider;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.client.particle.TextureSheetParticle;
import net.minecraft.core.particles.SimpleParticleType;

public final class YellowSoulParticle extends TextureSheetParticle {
    private final SpriteSet sprites;

    private YellowSoulParticle(ClientLevel level, double x, double y, double z,
                               double dx, double dy, double dz, SpriteSet sprites) {
        super(level, x, y, z, dx, dy, dz);
        this.sprites = sprites;
        this.lifetime = 20 + random.nextInt(10);
        this.quadSize = 0.18F + random.nextFloat() * 0.09F;
        this.gravity = -0.004F;
        this.hasPhysics = false;
        setColor(1.0F, 0.78F, 0.16F);
        setSpriteFromAge(sprites);
    }

    @Override public void tick() {
        super.tick();
        if (!removed) {
            alpha = Math.min(1.0F, (lifetime - age) / 8.0F);
            setSpriteFromAge(sprites);
        }
    }

    @Override public ParticleRenderType getRenderType() {
        return ParticleRenderType.PARTICLE_SHEET_TRANSLUCENT;
    }

    public static ParticleProvider<SimpleParticleType> provider(SpriteSet sprites) {
        return (type, level, x, y, z, dx, dy, dz) ->
                new YellowSoulParticle(level, x, y, z, dx, dy, dz, sprites);
    }
}
