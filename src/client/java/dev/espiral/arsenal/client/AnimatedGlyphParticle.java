package dev.espiral.arsenal.client;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleProvider;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.client.particle.TextureSheetParticle;
import net.minecraft.core.particles.SimpleParticleType;

public final class AnimatedGlyphParticle extends TextureSheetParticle {
    private final SpriteSet sprites;

    private AnimatedGlyphParticle(ClientLevel level, double x, double y, double z,
                                  SpriteSet sprites, float size) {
        super(level, x, y, z);
        this.sprites = sprites;
        this.lifetime = 16;
        this.quadSize = size;
        this.gravity = 0.0F;
        this.hasPhysics = false;
        setSpriteFromAge(sprites);
    }

    @Override
    public void tick() {
        super.tick();
        if (!removed) {
            y += Math.sin(age * 0.35D) * 0.003D;
            setSpriteFromAge(sprites);
        }
    }

    @Override
    public ParticleRenderType getRenderType() {
        return ParticleRenderType.PARTICLE_SHEET_TRANSLUCENT;
    }

    public static ParticleProvider<SimpleParticleType> xMark(SpriteSet sprites) {
        return (type, level, x, y, z, dx, dy, dz) ->
                new AnimatedGlyphParticle(level, x, y, z, sprites, 0.32F);
    }

    public static ParticleProvider<SimpleParticleType> energyRay(SpriteSet sprites) {
        return (type, level, x, y, z, dx, dy, dz) ->
                new AnimatedGlyphParticle(level, x, y, z, sprites, 0.24F);
    }
}
